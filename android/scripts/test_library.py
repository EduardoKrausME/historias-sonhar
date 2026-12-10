import tempfile
import unittest
from pathlib import Path
from build_library import build, render

class LibraryTest(unittest.TestCase):
    def test_render(self):
        result = render('## Capítulo\n\nUma **estrela**, *azul* e <script>.\n\n— Olá.\n\n[texto](link.md)')
        self.assertIn('<h2>Capítulo</h2>', result)
        self.assertIn('<strong>estrela</strong>', result)
        self.assertIn('<em>azul</em>', result)
        self.assertIn('&lt;script&gt;', result)
        self.assertIn('<p>— Olá.</p>', result)
        self.assertIn('<p>texto</p>', result)
        self.assertNotIn('link.md', result)

    def test_catalog(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp)
            root = Path(__file__).resolve().parents[2]
            catalog = build(root, out)
            stories = [s for g in catalog['groups'] for s in g['stories']]
            self.assertGreaterEqual(len(catalog['groups']), 8)
            self.assertGreaterEqual(len(stories), 38)
            self.assertEqual(len({s['id'] for s in stories}), len(stories))
            for story in stories:
                content = (out / story['asset']).read_text(encoding='utf-8')
                self.assertTrue(story['duration'])
                self.assertIn('<p>', content)
                self.assertNotIn('Índice da coleção](README.md)', content)
                self.assertNotIn('<script>', content)

if __name__ == '__main__':
    unittest.main()
