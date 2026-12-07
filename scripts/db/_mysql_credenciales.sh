#!/usr/bin/env bash
# Spec 0021. Lo usan backup.sh y restore.sh: escribe las credenciales en un archivo temporal con
# permisos 600 para que la contraseña no aparezca en la línea de comandos ni en la lista de procesos.
# Se borra al salir del script que lo incluye.

: "${DB_HOST:?Falta DB_HOST}"
: "${DB_NAME:?Falta DB_NAME}"
: "${DB_USER:?Falta DB_USER}"
: "${DB_PASSWORD:?Falta DB_PASSWORD}"
DB_PORT="${DB_PORT:-3306}"
# TiDB Cloud y la mayoría de los proveedores exigen TLS. Una MySQL local de prueba: DB_SSL_MODE=DISABLED.
DB_SSL_MODE="${DB_SSL_MODE:-REQUIRED}"

MYSQL_CNF="$(mktemp)"
chmod 600 "$MYSQL_CNF"
trap 'rm -f "$MYSQL_CNF"' EXIT
cat > "$MYSQL_CNF" <<CNF
[client]
host=$DB_HOST
port=$DB_PORT
user=$DB_USER
password="$DB_PASSWORD"
ssl-mode=$DB_SSL_MODE
CNF
