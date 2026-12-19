"""Collect the license notices for a private TembrBoard build. No network access."""
from hashlib import sha256
import os
from pathlib import Path
import re
import subprocess
import sys
from zipfile import ZipFile, ZIP_DEFLATED

HERE = Path(__file__).resolve().parent

def files():
    for name in ('NOTICE.md', 'LICENSE', 'LICENSES/PixelBoard-1.4.1.txt', 'LICENSES/Silero-VAD-MIT.txt', 'LICENSES/Gson-2.14.0.txt'):
        data = (HERE / name).read_bytes()
        if 'Silero' in name and sha256(data.replace(b'\r\n', b'\n').rstrip()).hexdigest() != (
                '2e63e9a38b6e8fc0c7bc37ce174caca1862870856c6daf5697cfb785e925520b'):
            raise ValueError('Silero MIT text does not match v6.3')
        yield name, data

    rust = Path(subprocess.check_output(['rustc', '--print', 'sysroot'], text=True).strip())
    docs = rust / 'share/doc/rust'
    if not (docs / 'COPYRIGHT-library.html').is_file():
        raise FileNotFoundError('Install the Rust documentation component with rustup component add rust-docs')
    yield 'LICENSES/rust/COPYRIGHT-library.html', (docs / 'COPYRIGHT-library.html').read_bytes()
    for path in sorted((docs / 'licenses').glob('*.txt')):
        yield 'LICENSES/rust/licenses/' + path.name, path.read_bytes()
    # The Android standard library may also link backtrace dependencies listed
    # only in the full toolchain report. Keep their complete original notices.
    full = (docs / 'COPYRIGHT.html').read_text(encoding='utf-8')
    parts = re.split(r'(?=<h3>)', full)
    sections = [p for p in parts if re.match(r'<h3>[^<]*(?:addr2line|miniz_oxide|rustc-demangle|gimli)-[0-9]', p)]
    if not all(any(name in p.split('</h3>')[0] for p in sections) for name in ('addr2line','miniz_oxide','rustc-demangle','gimli')):
        yield 'LICENSES/rust/COPYRIGHT.html', full.encode('utf-8')
    else:
        html = '<!doctype html><meta charset="utf-8"><title>Rust backtrace components</title>\n'
        yield 'LICENSES/rust/backtrace.html', (html + '\n'.join(sections)).encode('utf-8')
    ndk = Path(os.environ['ANDROID_NDK_HOME'])
    for name in ('NOTICE', 'NOTICE.toolchain'):
        yield 'LICENSES/ndk/' + name, (ndk / name).read_bytes()
    yield 'TOOLCHAIN.txt', subprocess.check_output(['rustc','--version']) + (ndk / 'source.properties').read_bytes()

def include(archive, prefix=''):
    for path, data in files():
        if prefix + path in archive.namelist():
            raise ValueError('Duplicate notice ' + path)
        archive.writestr(prefix + path, data, compress_type=ZIP_DEFLATED)

if __name__ == '__main__':
    with ZipFile(sys.argv[1], 'w', compression=ZIP_DEFLATED) as archive:
        include(archive)
