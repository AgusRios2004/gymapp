#!/usr/bin/env bash
# Spec 0021: restaura un backup de backup.sh en la base DB_NAME.
# Se niega a correr si la base de destino ya tiene tablas, salvo que se pase --force.
#
# Uso:   scripts/db/restore.sh ARCHIVO.sql.gz.age [--force]
# Env:   DB_HOST DB_PORT DB_NAME DB_USER DB_PASSWORD [DB_SSL_MODE] BACKUP_AGE_IDENTITY (ruta a la clave privada)
set -euo pipefail

archivo="${1:?Uso: restore.sh ARCHIVO.sql.gz.age [--force]}"
forzar="${2:-}"
: "${BACKUP_AGE_IDENTITY:?Falta BACKUP_AGE_IDENTITY (ruta al archivo con la clave privada age)}"
[ -f "$archivo" ] || { echo "No existe el archivo $archivo" >&2; exit 2; }
# shellcheck source=_mysql_credenciales.sh
source "$(dirname "$0")/_mysql_credenciales.sh"

tablas="$(mysql --defaults-extra-file="$MYSQL_CNF" -N -B -e \
    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = '$DB_NAME'")"
if [ "$tablas" -gt 0 ] && [ "$forzar" != "--force" ]; then
    echo "La base $DB_NAME ya tiene $tablas tabla(s). No se restaura encima sin --force." >&2
    exit 3
fi

# El dump trae su propio CREATE DATABASE/USE con el nombre de origen; se reemplaza por DB_NAME para
# poder restaurar en otra base (por ejemplo, para probar el backup sin tocar producción).
age -d -i "$BACKUP_AGE_IDENTITY" "$archivo" \
  | gunzip \
  | sed -E "s/^(CREATE DATABASE \/\*!32312 IF NOT EXISTS\*\/ |USE )\`[^\`]+\`/\1\`$DB_NAME\`/" \
  | mysql --defaults-extra-file="$MYSQL_CNF"

echo "Restaurado $archivo en $DB_NAME."
