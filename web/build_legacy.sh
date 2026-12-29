#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

OUT="${1:-build/legacy}"
SITE="${2:-../../polilexico-web}"
[ -f "$SITE/engine/manifest.json" ] && [ -d "$SITE/org" ] || { echo "$SITE no parece el repo del sitio" >&2; exit 1; }

rm -rf "$OUT"
mkdir -p "$OUT"
cp -r legacy/. "$OUT/"
rm "$OUT/traspaso/send.js" "$OUT/gate.js" "$OUT/entry.js"
python3 bundle_transfer.py "$OUT/traspaso/index.html"
cp -r "$SITE"/{app,engine,fonts,img,sounds,favicon.ico,apple-touch-icon.png} "$OUT/"
cp -r "$SITE/org/." "$OUT/org/"
cp legacy/org/index.html "$OUT/org/index.html"
python3 bundle_fallback.py "$SITE" "$OUT"
touch "$OUT/.nojekyll"
