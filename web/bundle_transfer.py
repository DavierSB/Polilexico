import base64
import io
import re
import sys
from pathlib import Path
from urllib.parse import quote

from fontTools.subset import Options, Subsetter
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

SITE = Path("site")
PAGE = Path("legacy/traspaso")
MODULES = [SITE / "js/area.js", SITE / "js/recordsDb.js", *(SITE / f"js/transfer/{n}.js" for n in ("places", "seal", "storage")), PAGE / "send.js"]
STYLES = [("base", None), ("sections", None), ("desk", None), ("mobile", "(max-width: 899px)")]
FONTS = [("Roboto", "400", "roboto.woff2"), ("Mulish", "900", "mulish_black.ttf")]


def main(out):
    page = (PAGE / "index.html").read_text()
    letters = "".join(sorted(set(re.sub(r"<[^>]*>", "", page.split("<body>")[1]))))
    styles = "\n".join([font_face(*f, letters) for f in FONTS] + [style(*s) for s in STYLES])
    page = re.sub(r'  <link rel="stylesheet".*\n', "", page)
    page = page.replace('  <script type="module" async src="send.js"></script>\n', f"  <style>\n{styles}\n</style>\n  <script type=\"module\">\n{script()}\n</script>\n")
    page = page.replace("img/logo.svg", logo())
    assert "src=\"send.js\"" not in page and "</style>" in page
    Path(out).write_text(page)


def script():
    code = "\n".join(m.read_text() for m in MODULES)
    return re.sub(r"^export ", "", re.sub(r"^import .*\n", "", code, flags=re.M), flags=re.M)


def style(name, media):
    text = re.sub(r"@font-face \{.*?\}\n", "", (SITE / f"css/{name}.css").read_text())
    return f"@media {media} {{\n{text}\n}}" if media else text


def font_face(family, weight, file, letters):
    data = base64.b64encode(small_font(SITE / "fonts" / file, int(weight), letters)).decode()
    return f'@font-face {{ font-family: "{family}"; font-weight: {weight}; src: url("data:font/woff2;base64,{data}") format("woff2"); }}'


def small_font(path, weight, letters):
    font = TTFont(path)
    if "fvar" in font:
        font = instantiateVariableFont(font, {a.axisTag: weight if a.axisTag == "wght" else a.defaultValue for a in font["fvar"].axes})
    options = Options(layout_features=["kern", "mark", "ccmp"], hinting=False)
    subsetter = Subsetter(options)
    subsetter.populate(text=letters)
    subsetter.subset(font)
    font.flavor = "woff2"
    out = io.BytesIO()
    font.save(out)
    return out.getvalue()


def logo():
    return "data:image/svg+xml," + quote((SITE / "img/logo.svg").read_text(), safe=" =:/,;()'-.#".replace("#", ""))


main(sys.argv[1])
