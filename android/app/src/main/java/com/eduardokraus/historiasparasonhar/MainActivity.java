package com.eduardokraus.historiasparasonhar;

import android.app.Activity;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final class Story {
        String id, title, description, duration, asset, group;
    }
    private final ArrayList<Story> stories = new ArrayList<>();
    private SharedPreferences prefs;
    private LinearLayout root;
    private WebView reader;
    private Story current;
    private TextView progress;
    private boolean dark, restoring;
    private int zoom;
    private String search = "";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("reading", MODE_PRIVATE);
        dark = prefs.getBoolean("dark", true);
        zoom = Math.max(85, Math.min(180, prefs.getInt("zoom", 100)));
        try {
            JSONArray groups = new JSONObject(asset("catalog.json")).getJSONArray("groups");
            for (int g = 0; g < groups.length(); g++) {
                JSONObject group = groups.getJSONObject(g);
                JSONArray entries = group.getJSONArray("stories");
                for (int i = 0; i < entries.length(); i++) {
                    JSONObject entry = entries.getJSONObject(i);
                    Story story = new Story();
                    story.id = entry.getString("id");
                    story.title = entry.getString("title");
                    story.description = entry.optString("description");
                    story.duration = entry.getString("duration");
                    story.asset = entry.getString("asset");
                    story.group = group.getString("title");
                    stories.add(story);
                }
            }
            Story resumed = state == null ? null : find(state.getString("story"));
            if (state != null) search = state.getString("search", "");
            if (resumed != null) showStory(resumed); else showLibrary();
        } catch (Exception e) {
            shell();
            root.addView(label("Não foi possível abrir a biblioteca.", 20, true));
        }
    }

    private String asset(String path) throws Exception {
        try (InputStream in = getAssets().open(path); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1;) out.write(buffer, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private Story find(String id) {
        if (id != null) for (Story story : stories) if (story.id.equals(id)) return story;
        return null;
    }

    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private int bg() { return Color.parseColor(dark ? "#151F1B" : "#F8F3E8"); }
    private int panel() { return Color.parseColor(dark ? "#23332B" : "#FFFFFF"); }
    private int ink() { return Color.parseColor(dark ? "#EDE9DB" : "#26382F"); }
    private int muted() { return Color.parseColor(dark ? "#BBC8BA" : "#53675B"); }
    private int accent() { return Color.parseColor(dark ? "#C7D9B8" : "#355D46"); }

    private GradientDrawable surface(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private void shell() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg());
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            getWindow().setStatusBarColor(Color.TRANSPARENT);
            getWindow().setNavigationBarColor(Color.TRANSPARENT);
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS |
                           WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(dark ? 0 : mask, mask);
            }
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets safe = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() |
                    WindowInsets.Type.ime());
                v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        } else {
            getWindow().setStatusBarColor(bg());
            getWindow().setNavigationBarColor(bg());
            int flags = dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (!dark && android.os.Build.VERSION.SDK_INT >= 26)
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
        setContentView(root);
        root.requestApplyInsets();
    }

    private TextView label(String text, int size, boolean bold) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(ink());
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }

    private Button button(String text, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(14);
        b.setTextColor(accent());
        b.setAllCaps(false);
        b.setMinWidth(dp(48));
        b.setMinHeight(dp(48));
        b.setBackgroundTintList(ColorStateList.valueOf(panel()));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private void space(LinearLayout container, int height) {
        container.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height)));
    }

    private void disposeReader() {
        if (reader != null) {
            if (reader.getParent() instanceof LinearLayout) ((LinearLayout)reader.getParent()).removeView(reader);
            reader.destroy();
            reader = null;
        }
    }

    private void showLibrary() {
        savePosition();
        disposeReader();
        current = null;
        shell();
        LinearLayout header = row();
        header.setPadding(dp(20), dp(14), dp(12), dp(10));
        TextView title = label("Histórias para sonhar", 25, true);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(button(dark ? "Claro" : "Noturno", () -> {
            dark = !dark;
            prefs.edit().putBoolean("dark", dark).apply();
            showLibrary();
        }));
        root.addView(header);

        TextView subtitle = label(stories.size() + " contos · Biblioteca offline", 14, false);
        subtitle.setTextColor(muted());
        subtitle.setPadding(dp(20), 0, dp(20), dp(12));
        root.addView(subtitle);

        EditText filter = new EditText(this);
        filter.setSingleLine(true);
        filter.setTextSize(16);
        filter.setTextColor(ink());
        filter.setHintTextColor(muted());
        filter.setHint("Buscar história ou coleção");
        filter.setContentDescription("Buscar história ou coleção");
        filter.setBackground(surface(panel(), 12));
        filter.setPadding(dp(16), dp(12), dp(16), dp(12));
        filter.setText(search);
        LinearLayout.LayoutParams filterParams = new LinearLayout.LayoutParams(-1, -2);
        filterParams.setMargins(dp(20), 0, dp(20), dp(8));
        root.addView(filter, filterParams);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(20), dp(8), dp(20), dp(24));
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        populate(list, search);
        filter.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                search = s.toString();
                populate(list, search);
            }
            public void afterTextChanged(Editable e) {}
        });
        root.setFocusableInTouchMode(true);
        root.requestFocus();
    }

    private static String normalized(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    private void populate(LinearLayout list, String query) {
        list.removeAllViews();
        String q = normalized(query.trim());
        Story last = find(prefs.getString("last", null));
        if (last != null && q.isEmpty()) {
            TextView resumeTitle = label("CONTINUAR LEITURA", 12, true);
            resumeTitle.setTextColor(muted());
            list.addView(resumeTitle);
            space(list, 6);
            storyCard(list, last);
            space(list, 20);
        }
        String group = "";
        int shown = 0;
        for (Story story : stories) {
            if (!normalized(story.title + " " + story.group + " " + story.description).contains(q)) continue;
            if (!story.group.equals(group)) {
                if (shown > 0) space(list, 20);
                group = story.group;
                TextView heading = label(group, 20, true);
                list.addView(heading);
                space(list, 9);
            }
            storyCard(list, story);
            space(list, 8);
            shown++;
        }
        if (shown == 0) list.addView(label("Nenhuma história encontrada.", 17, false));
    }

    private void storyCard(LinearLayout list, Story story) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(15), dp(16), dp(15));
        card.setBackground(surface(panel(), 14));
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription(story.title + ", " + story.duration);
        card.setOnClickListener(v -> showStory(story));
        card.addView(label(story.title, 18, true));
        space(card, 6);
        int percent = prefs.getInt("progress:" + story.id, 0);
        TextView details = label(story.duration + (percent > 0 ? "  ·  " + percent + "% lido" : ""), 13, false);
        details.setTextColor(muted());
        card.addView(details);
        if (!story.description.isEmpty()) {
            space(card, 6);
            TextView desc = label(story.description, 14, false);
            desc.setTextColor(muted());
            desc.setMaxLines(3);
            card.addView(desc);
        }
        list.addView(card, new LinearLayout.LayoutParams(-1, -2));
    }

    private final class ReadingView extends WebView {
        ReadingView() { super(MainActivity.this); }
        int scrollableHeight() { return Math.max(0, computeVerticalScrollRange() - computeVerticalScrollExtent()); }
        @Override protected void onScrollChanged(int l, int t, int oldl, int oldt) {
            super.onScrollChanged(l, t, oldl, oldt);
            if (reader == this && !restoring) savePosition();
        }
    }

    private int readingPercent() {
        if (!(reader instanceof ReadingView)) return 0;
        int max = ((ReadingView)reader).scrollableHeight();
        return max <= 0 ? 0 : Math.max(0, Math.min(100, Math.round(reader.getScrollY() * 100f / max)));
    }

    private void savePosition() {
        if (reader == null || current == null || restoring) return;
        int percent = readingPercent();
        prefs.edit().putString("last", current.id).putInt("progress:" + current.id, percent).apply();
        if (progress != null) progress.setText(current.duration + "  ·  " + percent + "%");
    }

    private void changeZoom(int delta) {
        if (reader == null) return;
        int percent = readingPercent();
        zoom = Math.max(85, Math.min(180, zoom + delta));
        prefs.edit().putInt("zoom", zoom).putInt("progress:" + current.id, percent).apply();
        showStory(current);
    }

    private String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private void showStory(Story story) {
        savePosition();
        disposeReader();
        current = story;
        prefs.edit().putString("last", story.id).apply();
        restoring = true;
        shell();
        LinearLayout toolbar = row();
        toolbar.setPadding(dp(6), dp(4), dp(6), 0);
        toolbar.addView(button("Biblioteca", this::showLibrary));
        View spacer = new View(this);
        toolbar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        Button smaller = button("A−", () -> changeZoom(-10));
        smaller.setContentDescription("Diminuir tamanho do texto");
        toolbar.addView(smaller);
        Button larger = button("A+", () -> changeZoom(10));
        larger.setContentDescription("Aumentar tamanho do texto");
        toolbar.addView(larger);
        toolbar.addView(button(dark ? "Claro" : "Noite", () -> {
            savePosition();
            dark = !dark;
            prefs.edit().putBoolean("dark", dark).apply();
            showStory(story);
        }));
        root.addView(toolbar);
        progress = label(story.duration, 13, false);
        progress.setTextColor(muted());
        progress.setPadding(dp(20), dp(3), dp(20), dp(8));
        root.addView(progress);

        ReadingView view = new ReadingView();
        reader = view;
        view.setBackgroundColor(bg());
        view.getSettings().setJavaScriptEnabled(false);
        view.getSettings().setAllowFileAccess(false);
        view.getSettings().setAllowContentAccess(false);
        view.getSettings().setBlockNetworkLoads(true);
        view.getSettings().setTextZoom(zoom);
        view.setVerticalScrollBarEnabled(true);
        view.setContentDescription("Texto da história");
        final int saved = prefs.getInt("progress:" + story.id, 0);
        view.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest req) { return true; }
            @Override public boolean shouldOverrideUrlLoading(WebView w, String url) { return true; }
            @Override public void onPageFinished(WebView w, String url) {
                w.postDelayed(() -> {
                    if (reader != w) return;
                    w.scrollTo(0, Math.round(view.scrollableHeight() * saved / 100f));
                    restoring = false;
                    savePosition();
                }, 300);
            }
        });
        root.addView(view, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout nav = row();
        nav.setPadding(dp(10), dp(4), dp(10), dp(4));
        int i = stories.indexOf(story);
        Button previous = button("Anterior", () -> { if (i > 0) showStory(stories.get(i - 1)); });
        previous.setEnabled(i > 0);
        nav.addView(previous, new LinearLayout.LayoutParams(0, -2, 1));
        Button next = button(i == stories.size() - 1 ? "Biblioteca" : "Próxima", () -> {
            if (i < stories.size() - 1) showStory(stories.get(i + 1)); else showLibrary();
        });
        nav.addView(next, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(nav);
        String background = dark ? "#151F1B" : "#F8F3E8";
        String foreground = dark ? "#EDE9DB" : "#26382F";
        String secondary = dark ? "#BBC8BA" : "#53675B";
        try {
            String html = "<!doctype html><html lang='pt-BR'><head><meta charset='utf-8'>" +
                "<meta name='viewport' content='width=device-width, initial-scale=1'>" +
                "<style>html{background:" + background + ";color:" + foreground + ";}" +
                "body{font-family:Georgia,serif;font-size:20px;line-height:1.78;margin:0;}" +
                "article{max-width:40em;margin:auto;padding:20px 22px 64px;overflow-wrap:break-word;}" +
                "h1{font-size:1.65em;line-height:1.25;margin:0 0 .65em;}h2,h3,h4,h5,h6{font-size:1.2em;line-height:1.35;margin:2em 0 .8em;}" +
                "p{margin:0 0 1.15em;} .description{font-size:.85em;color:" + secondary + ";font-style:italic;}" +
                "hr{border:0;border-top:1px solid " + secondary + ";margin:2em 0;}::selection{background:#73917B;color:#fff;}" +
                "</style></head><body><article><h1>" + escape(story.title) + "</h1>" +
                (story.description.isEmpty() ? "" : "<p class='description'>" + escape(story.description) + "</p>") +
                asset(story.asset) + "</article></body></html>";
            view.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
        } catch (Exception e) {
            view.loadDataWithBaseURL(null, "<p>Não foi possível abrir esta história.</p>", "text/html", "UTF-8", null);
        }
    }

    @Override protected void onPause() {
        savePosition();
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        savePosition();
        if (current != null) state.putString("story", current.id);
        state.putString("search", search);
        super.onSaveInstanceState(state);
    }

    @Override public void onBackPressed() {
        if (current != null) showLibrary(); else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        disposeReader();
        super.onDestroy();
    }
}
