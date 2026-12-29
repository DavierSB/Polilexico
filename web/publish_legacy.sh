#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

REPO="${1:?uso: publish_legacy.sh RUTA_DEL_REPO_ANTIGUO}"
BUILD=build/legacy
[ -f "$BUILD/juego.html" ] || { echo "falta build/legacy: ./build_legacy.sh" >&2; exit 1; }
[ -f "$REPO/google1cd04ed3ea55abb1.html" ] && [ -f "$REPO/version.json" ] && [ ! -e "$REPO/CNAME" ] || { echo "$REPO no parece el repo antiguo" >&2; exit 1; }

for entry in "$BUILD"/*; do rm -rf "$REPO/$(basename "$entry")"; done
cp -r "$BUILD"/. "$REPO"/
git -C "$REPO" status --short | head -20
