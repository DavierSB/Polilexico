#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
KEYFILE="${LEXICON_KEY_FILE:-$ROOT/lexicon.key}"

secret() {
  [ -s "$KEYFILE" ] || (umask 077 && openssl rand -hex 32 > "$KEYFILE")
  tr -d '\n' < "$KEYFILE"
}

seal() {
  local in="$1" out="$2" s key iv
  s=$(secret)
  key=$(printf %s "$s" | sha256sum | cut -c1-64)
  iv=$({ printf %s "$s"; sha256sum < "$in"; } | sha256sum | cut -c1-32)
  { printf %s "$iv" | xxd -r -p; gzip -9 -n -c "$in" | openssl enc -aes-256-ctr -K "$key" -iv "$iv" -nosalt; } > "$out"
}

case "${1:-}" in
  secret) secret ;;
  seal) seal "$2" "$3" ;;
  *) echo "uso: lexicon_seal.sh secret | seal ENTRADA SALIDA" >&2; exit 1 ;;
esac
