#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

OUT="${1:-build/legacy}"
PAGE="$OUT/traspaso"

rm -rf "$OUT"
mkdir -p "$PAGE/js/transfer" "$PAGE/css" "$PAGE/img" "$PAGE/fonts"
cp -r legacy/. "$OUT/"
cp site/js/recordsDb.js "$PAGE/js/"
cp site/js/transfer/{places,seal,storage}.js "$PAGE/js/transfer/"
cp site/css/{base,sections,desk,mobile}.css "$PAGE/css/"
cp site/img/logo.svg "$PAGE/img/"
cp site/fonts/{roboto.woff2,mulish_black.ttf} "$PAGE/fonts/"
touch "$OUT/.nojekyll"
