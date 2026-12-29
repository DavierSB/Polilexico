import re
import sys
from pathlib import Path

LEGACY = Path("legacy")
GATED = ["index.html", "404.html", "org/index.html"]
PAGES = {"index.html": ("juego.html", "/"), "org/index.html": ("org/pagina.html", "/org/")}


def main(site, out):
    for name in GATED:
        inline_gate(out / name)
    for name, (copy, address) in PAGES.items():
        (out / copy).write_text(with_entry((site / name).read_text(), address))


def inline_gate(path):
    page, found = re.subn(r'<script src="/gate.js" (data-page="[^"]*")></script>', lambda m: script("gate.js", m[1]), path.read_text())
    assert found == 1, path
    path.write_text(page)


def with_entry(page, address):
    page = re.sub(r'  <link rel="manifest".*\n', "", page)
    page, found = re.subn(r'(<meta charset="utf-8">\n)', lambda m: m[1] + script("entry.js", f'data-address="{address}"') + "\n", page, count=1)
    assert found == 1, address
    return page


def script(name, data):
    return f"<script {data}>\n{(LEGACY / name).read_text()}</script>"


main(Path(sys.argv[1]), Path(sys.argv[2]))
