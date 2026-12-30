#!/usr/bin/env bash
# Spec 0021: vuelca la base entera (estructura y datos), la comprime y la cifra con una clave pública
# age. Sin la clave privada el archivo no se puede leer.
#
# Uso:   scripts/db/backup.sh [DIRECTORIO_DE_SALIDA]
# Env:   DB_HOST DB_PORT DB_NAME DB_USER DB_PASSWORD [DB_SSL_MODE] BACKUP_AGE_RECIPIENT
# Sale:  imprime la ruta del archivo gymapp-AAAAMMDD-HHMMZ.sql.gz.age
set -euo pipefail

: "${BACKUP_AGE_RECIPIENT:?Falta BACKUP_AGE_RECIPIENT (la clave pública age, empieza con age1)}"
# shellcheck source=_mysql_credenciales.sh
source "$(dirname "$0")/_mysql_credenciales.sh"

destino="${1:-.}"
mkdir -p "$destino"
archivo="$destino/gymapp-$(date -u +%Y%m%d-%H%MZ).sql.gz.age"
parcial="$archivo.parcial"
trap 'rm -f "$MYSQL_CNF" "$parcial"' EXIT

# --single-transaction: copia consistente sin bloquear las tablas mientras el gimnasio opera.
mysqldump --defaults-extra-file="$MYSQL_CNF" \
    --single-transaction --routines --triggers --no-tablespaces --set-gtid-purged=OFF \
    --databases "$DB_NAME" \
  | gzip -9 \
  | age -r "$BACKUP_AGE_RECIPIENT" > "$parcial"

# Solo se renombra si toda la cadena terminó bien (pipefail): nunca queda un backup a medias con nombre final.
mv "$parcial" "$archivo"
echo "$archivo"
