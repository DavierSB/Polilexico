#!/usr/bin/env bash
set -euo pipefail

if [ $# -ne 2 ]; then
  echo "Uso: $0 <usuario> <código de país, p. ej. CU>" >&2
  exit 1
fi

server="${LEXICO_SERVER:-https://polilexico1.onrender.com}"
key="${LEXICO_ADMIN_KEY:-$(cat "$HOME/.config/polilexico/admin.key" 2>/dev/null || true)}"
if [ -z "$key" ]; then
  echo "Falta la clave de administrador en ~/.config/polilexico/admin.key" >&2
  exit 1
fi

password="$(python3 -c 'import secrets; print("".join(secrets.choice("abcdefghjkmnpqrstuvwxyz23456789") for _ in range(8)))')"
body="$(python3 -c 'import json,sys; print(json.dumps({"name": sys.argv[1], "country": sys.argv[2].upper(), "password": sys.argv[3]}))' "$1" "$2" "$password")"
answer="$(curl -sS -X POST "$server/admin/password" -H "Content-Type: application/json" -H "X-Admin-Key: $key" -d "$body")"

if [ "$answer" != '{"ok":true}' ]; then
  echo "No se cambió: $answer" >&2
  exit 1
fi
echo "Contraseña nueva de $1 ($2): $password"
