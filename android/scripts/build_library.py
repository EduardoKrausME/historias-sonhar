"""Convert the repository's story Markdown dialect to offline HTML and a catalog."""
import argparse
import html
import json
import re
from pathlib import Path

def inline(text):
    # The repository uses simple emphasis, links and paragraphs. Escape HTML first.
    text = html.escape(text, quote=False)
    text = re.sub(r'\[([^\]\n]+)\]\([^)\n]+\)', r'\1', text)
    text = re.sub(r'\*\*([^*\n]+)\*\*', r'<strong>\1</strong>', text)
    text = re.sub(r'(?<!\*)\*([^*\n]+)\*(?!\*)', r'<em>\1</em>', text)
    text = re.sub(r'(?<!\w)_([^_\n]+)_(?!\w)', r'<em>\1</em>', text)
    return text

def render(body):
    output = []
    for block in re.split(r'\n\s*\n', body.strip()):
        block = block.strip()
        heading = re.fullmatch(r'(#{1,6})\s+(.+)', block)
        if heading:
            level = min(6, max(2, len(heading[1])))
            output.append(f'<h{level}>{inline(heading[2])}</h{level}>')
        elif re.fullmatch(r'[-*_]{3,}', block):
            output.append('<hr>')
        elif all(re.match(r'[-*]\s+', line) for line in block.splitlines()):
            items = ''.join('<li>' + inline(re.sub(r'^[-*]\s+', '', line)) + '</li>'
                            for line in block.splitlines())
            output.append('<ul>' + items + '</ul>')
        else:
            output.append('<p>' + inline(block.replace('\n', ' ')) + '</p>')
    return '\n'.join(output)

def parse_story(path, root):
    raw = path.read_text(encoding='utf-8').replace('\r\n', '\n')
    sections = re.split(r'\n---\s*\n', raw, maxsplit=2)
    if len(sections) != 3:
        raise ValueError(f'Expected header, narrative, navigation in {path}')
    header, body, _navigation = sections
    title = re.search(r'^#\s+(.+)$', header, re.M)
    description = re.search(r'^\*([^*\n]+)\*$', header, re.M)
    duration = re.search(r'^Leitura estimada:\s*([^(\n]+)', header, re.M)
    if not title or not duration or not body.strip():
        raise ValueError(f'Missing title, duration or narrative in {path}')
    identifier = path.relative_to(root).with_suffix('').as_posix()
    return {
        'id': identifier,
        'title': title[1],
        'description': description[1] if description else '',
        'duration': duration[1].strip().rstrip('.'),
        'asset': 'stories/' + identifier.replace('/', '__') + '.html',
    }, render(body)

def build(root, out):
    groups = []
    stories_dir = out / 'stories'
    stories_dir.mkdir(parents=True, exist_ok=True)
    for group in sorted(root.glob('0[1-9]-*')):
        if not group.is_dir():
            continue
        index = group / 'README.md'
        if not index.is_file():
            continue
        title = index.read_text(encoding='utf-8').splitlines()[0].lstrip('# ').strip()
        title = re.sub(r'^Grupo\s+\d+\s*[—–-]\s*', '', title)
        stories = []
        for path in sorted(group.glob('[0-9][0-9]-*.md')):
            item, content = parse_story(path, root)
            (out / item['asset']).write_text(content, encoding='utf-8')
            stories.append(item)
        if stories:
            groups.append({'title': title, 'stories': stories})
    if not groups:
        raise ValueError('No stories found')
    catalog = {'groups': groups}
    (out / 'catalog.json').write_text(json.dumps(catalog, ensure_ascii=False, indent=2), encoding='utf-8')
    print(f'Converted {sum(len(g["stories"]) for g in groups)} stories in {len(groups)} collections')
    return catalog

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('root', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    build(args.root, args.output)
