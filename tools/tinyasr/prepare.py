"""Apply the keyboard's punctuation rules to an isolated TinyASR build tree."""
from pathlib import Path
import shutil
import sys

source, dest = map(Path, sys.argv[1:])
dest.mkdir(exist_ok=True, parents=True)
for name in ('Cargo.toml', 'LICENSE', 'README.md'):
    shutil.copyfile(source / name, dest / name)
shutil.copytree(source / 'src', dest / 'src', dirs_exist_ok=True)

session = dest / 'src/session.rs'
data = session.read_text(encoding='utf-8')
# Leave punctuation from the decoder alone. Do not write a pause marker over
# its live hypothesis. On manual stop, close only an eligible open ending.
for original, replacement in (
    ('self.unfinished && open_end(&w.text, lang)',
     'lang.code != "ru" && self.unfinished && open_end(&w.text, lang)'),
    ('last.w = close(&last.w, p > 0.5, &self.m.asr.langs[self.lang]);',
     'last.w = close(&last.w, lang.code == "ru" || p > 0.5, lang);'),
):
    if data.count(original) != 1:
        raise RuntimeError('Unexpected TinyASR session.rs, check the pinned upstream revision')
    data = data.replace(original, replacement)
notice = (
    '// Modified by TembrBoard on 2026-12-19 for Russian pause and stop punctuation.\n'
    '// TinyASR 27a9038d667b49350b529dfcadb45c210f98be75, GPL-3.0-or-later.\n'
)
session.write_text(notice + data, encoding='utf-8')
