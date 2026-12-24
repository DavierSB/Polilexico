#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

OUT="${1:-build/site}"
MACONDO="$(cd ../third_party/macondo && pwd)"
LEXICA=../third_party/woogles-lexica
SEAL=../tools/lexicon_seal.sh
WORK=build/work
ENGINE="$OUT/engine"
PART_SIZE=1M

"$LEXICA"/download.sh

rm -rf "$OUT" "$WORK"
mkdir -p "$OUT" "$WORK/data/lexica/gaddag" "$WORK/data/letterdistributions" "$WORK/data/strategy/default"
cp -r site/. "$OUT/"
STAMP=$(cd site && find js css -type f | sort | xargs cat | sha256sum | cut -c1-10)
mkdir -p "$OUT/app/$STAMP"
mv "$OUT/js" "$OUT/css" "$OUT/app/$STAMP/"
sed -i 's#url("../fonts/#url("../../../fonts/#g' "$OUT/app/$STAMP/css/base.css"
sed -i "s#href=\"css/#href=\"app/$STAMP/css/#g; s#\(src\|href\)=\"js/#\1=\"app/$STAMP/js/#g" "$OUT/index.html"
PRELOADS=$(cd "$OUT" && find "app/$STAMP/js" -name '*.js' ! -name main.js ! -name boot.js | sort | sed 's#.*#  <link rel="modulepreload" href="&">#')
printf '%s\n' "$PRELOADS" | sed -i '/<script type="module"/r /dev/stdin' "$OUT/index.html"

"$SEAL" seal "$LEXICA"/FILE2017.kwg "$WORK/data/lexica/gaddag/FILE2017.kwg.sealed"
cp "$LEXICA"/FILE2017.klv2 "$WORK/data/lexica/gaddag/"
SECRET=$("$SEAL" secret)
cp "$MACONDO"/data/letterdistributions/spanish "$WORK/data/letterdistributions/"
cp "$MACONDO"/data/strategy/default/{preendgame.json,quackle_preendgame.json,winpct.csv} "$WORK/data/strategy/default/"

ASSETS=../android/game/src/main/assets
mkdir -p "$WORK/study"
for f in words senses relations demonyms; do xz -dc "$ASSETS/dictionary/$f.xz" > "$WORK/study/$f.txt"; done
cp "$ASSETS"/lexicon/{words,families,similar,default_lists}.tsv "$WORK/study/"

SLIM="$(cd wasm/slim && pwd)"
printf '{"Replace":{"%s":"%s","%s":"%s"}}\n' \
  "$MACONDO/triton/client.go" "$SLIM/triton.go.txt" \
  "$MACONDO/game/mlhelper.go" "$SLIM/mlhelper.go.txt" > "$WORK/overlay.json"
OVERLAY="$(cd "$WORK" && pwd)/overlay.json"
(cd wasm && GOWORK=off GOOS=js GOARCH=wasm go build -buildvcs=false -overlay "$OVERLAY" -trimpath -ldflags="-s -w -X lexico/engine/internal/vault.secret=$SECRET" -o "$OLDPWD/$WORK/engine.wasm" .)
cp "$(cd wasm && GOWORK=off go env GOROOT)/lib/wasm/wasm_exec.js" "$ENGINE/"

mkdir -p "$ENGINE/parts"
FILES=$(cd "$WORK" && { echo engine.wasm; find data study -type f | sort; })
ENTRIES=()
for f in $FILES; do
  name=$(echo "$f" | tr '/' '_')
  gzip -9 -n -c "$WORK/$f" | split -b "$PART_SIZE" -d -a 3 --additional-suffix=.bin - "$ENGINE/parts/$name."
  parts=$(ls "$ENGINE/parts/$name."*.bin | wc -l)
  bytes=$(cat "$ENGINE/parts/$name."*.bin | wc -c)
  hash=$(sha256sum "$WORK/$f" | cut -c1-12)
  pack=engine
  [[ "$f" == study/* ]] && pack=study
  ENTRIES+=("{\"path\":\"$f\",\"name\":\"$name\",\"pack\":\"$pack\",\"hash\":\"$hash\",\"parts\":$parts,\"bytes\":$bytes}")
done
printf '{"files":[%s]}\n' "$(IFS=,; echo "${ENTRIES[*]}")" > "$ENGINE/manifest.json"

rm -rf "$WORK"
cat "$ENGINE/manifest.json"
