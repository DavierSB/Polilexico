#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

OUT="${1:-build/legacy}"

rm -rf "$OUT"
mkdir -p "$OUT"
cp -r legacy/. "$OUT/"
rm "$OUT/traspaso/send.js"
python3 bundle_transfer.py "$OUT/traspaso/index.html"
touch "$OUT/.nojekyll"
