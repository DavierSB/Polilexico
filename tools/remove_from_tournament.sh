#!/usr/bin/env bash
set -euo pipefail

if [ $# -ne 3 ]; then
  echo "Uso: $0 <usuario> <código de país, p. ej. CU> <torneo>" >&2
  exit 1
fi

server="${LEXICO_SERVER:-https://polilexico1.onrender.com}"
key="${LEXICO_ADMIN_KEY:-$(cat "$HOME/.config/polilexico/admin.key" 2>/dev/null || true)}"
if [ -z "$key" ]; then
  echo "Falta la clave de administrador en ~/.config/polilexico/admin.key" >&2
  exit 1
fi

read -r -p "¿Seguro que quieres retirar a $1 ($2) de $3? Se borran sus partidas del torneo. [s/N] " sure
[ "$sure" = "s" ] || exit 1

body="$(python3 -c 'import json,sys; print(json.dumps({"name": sys.argv[1], "country": sys.argv[2].upper(), "tournament": sys.argv[3]}))' "$1" "$2" "$3")"
answer="$(curl -sS -X POST "$server/admin/tournament/remove" -H "Content-Type: application/json" -H "X-Admin-Key: $key" -d "$body")"

if [ "$answer" != '{"ok":true}' ]; then
  echo "No se retiró: $answer" >&2
  exit 1
fi
echo "$1 ($2) ya no está en $3."
