#!/usr/bin/env bash
set -euo pipefail

if [ $# -ne 1 ]; then
  echo "Uso: $0 <id de la partida, p. ej. tdnuydf4p4cxp-54>" >&2
  exit 1
fi

server="${LEXICO_SERVER:-https://polilexico1.onrender.com}"
key="${LEXICO_ADMIN_KEY:-$(cat "$HOME/.config/polilexico/admin.key" 2>/dev/null || true)}"
if [ -z "$key" ]; then
  echo "Falta la clave de administrador en ~/.config/polilexico/admin.key" >&2
  exit 1
fi

read -r -p "¿Seguro que quieres reabrir la partida $1? Se borra su resultado. [s/N] " sure
[ "$sure" = "s" ] || exit 1

body="$(python3 -c 'import json,sys; print(json.dumps({"game": sys.argv[1]}))' "$1")"
answer="$(curl -sS -X POST "$server/admin/tournament/reopen" -H "Content-Type: application/json" -H "X-Admin-Key: $key" -d "$body")"

if [ "$answer" != '{"ok":true}' ]; then
  echo "No se reabrió: $answer" >&2
  exit 1
fi
echo "La partida $1 vuelve a estar en juego."
