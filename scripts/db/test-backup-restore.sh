#!/usr/bin/env bash
# Spec 0021: prueba backup.sh y restore.sh contra una MySQL real. La corre el job de CI
# db-backup-restore-test.yml con una MySQL 8 de servicio; en local sirve con cualquier MySQL
# descartable (por ejemplo: docker run --rm -e MYSQL_ROOT_PASSWORD=x -p 3399:3306 mysql:8.0).
#
# Env:  TEST_DB_HOST TEST_DB_PORT TEST_DB_USER TEST_DB_PASSWORD (un usuario que pueda crear bases)
# Usa:  mysql, mysqldump, age, age-keygen
# NUNCA apuntarlo a producción: crea y borra las bases gymapp_backup_origen y gymapp_backup_destino.
set -euo pipefail

aqui="$(cd "$(dirname "$0")" && pwd)"
raiz="$(cd "$aqui/../.." && pwd)"
v1="$raiz/gymapp-back/src/main/resources/db/migration/V1__esquema_inicial.sql"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

export DB_HOST="${TEST_DB_HOST:?}" DB_PORT="${TEST_DB_PORT:-3306}" DB_USER="${TEST_DB_USER:?}" \
       DB_PASSWORD="${TEST_DB_PASSWORD:?}" DB_SSL_MODE="${TEST_DB_SSL_MODE:-DISABLED}"
cnf="$tmp/root.cnf"
printf '[client]\nhost=%s\nport=%s\nuser=%s\npassword="%s"\nssl-mode=%s\n' \
    "$DB_HOST" "$DB_PORT" "$DB_USER" "$DB_PASSWORD" "$DB_SSL_MODE" > "$cnf"
sql() { mysql --defaults-extra-file="$cnf" -N -B "$@"; }
conteos() {
    local base="$1" t
    for t in $(sql -e "SELECT table_name FROM information_schema.tables WHERE table_schema='$base' ORDER BY 1"); do
        echo "$t $(sql -e "SELECT COUNT(*) FROM \`$base\`.\`$t\`")"
    done
}
falla() { echo "✗ $*" >&2; exit 1; }

origen=gymapp_backup_origen
destino=gymapp_backup_destino
sql -e "DROP DATABASE IF EXISTS $origen; DROP DATABASE IF EXISTS $destino; CREATE DATABASE $origen; CREATE DATABASE $destino;"
sql "$origen" < "$v1"
sql "$origen" <<'SQL'
INSERT INTO person (name, last_name, dni, phone, email, password) VALUES ('Ada', 'Admin', '11111111', '1100000000', 'ada@test.com', 'x');
INSERT INTO administrator (id) VALUES (LAST_INSERT_ID());
INSERT INTO person (name, last_name, dni, phone, email, password) VALUES ('Pía', 'Profe', '22222222', '1100000001', 'pia@test.com', 'x');
INSERT INTO professor (id, active) VALUES (LAST_INSERT_ID(), b'1');
INSERT INTO monthly_type (duration_days, price, type) VALUES (30, 15000, 'Plan Básico'), (30, 22000, 'Plan Full');
INSERT INTO exercise (name, muscle_group, description, exercise_type) VALUES ('Sentadilla', 'Piernas', 'Cuádriceps', 'FUERZA_PESAS');
SQL

age-keygen -o "$tmp/clave.txt" 2>/dev/null
export BACKUP_AGE_RECIPIENT="$(age-keygen -y "$tmp/clave.txt")" BACKUP_AGE_IDENTITY="$tmp/clave.txt"

echo "· AC-0021-06: el backup sale cifrado"
archivo="$(DB_NAME=$origen "$aqui/backup.sh" "$tmp/backups")"
[ -s "$archivo" ] || falla "backup.sh no generó $archivo"
if gunzip -t < "$archivo" 2>/dev/null; then falla "el backup se puede descomprimir sin descifrar"; fi
if grep -aqE 'CREATE TABLE|INSERT INTO|ada@test.com' "$archivo"; then falla "el backup tiene SQL en claro"; fi
echo "  ✓ cifrado"

echo "· AC-0021-05: backup + restore deja las mismas filas en cada tabla"
DB_NAME=$destino "$aqui/restore.sh" "$archivo" > /dev/null
conteos $origen > "$tmp/origen.txt"
conteos $destino > "$tmp/destino.txt"
[ "$(wc -l < "$tmp/origen.txt")" -gt 20 ] || falla "la base de origen no tiene el esquema de V1"
grep -q '^person 2$' "$tmp/origen.txt" || falla "faltan los datos de prueba en el origen"
diff "$tmp/origen.txt" "$tmp/destino.txt" || falla "el destino no quedó igual al origen"
echo "  ✓ $(wc -l < "$tmp/destino.txt") tablas iguales"

echo "· AC-0021-07: restore se niega sobre una base con tablas"
set +e
DB_NAME=$origen "$aqui/restore.sh" "$archivo" > /dev/null 2>"$tmp/error.txt"
codigo=$?
set -e
[ "$codigo" -ne 0 ] || falla "restore.sh pisó una base con tablas sin --force"
grep -q -- '--force' "$tmp/error.txt" || falla "el error no explica que hace falta --force"
conteos $origen | diff "$tmp/origen.txt" - || falla "la base de origen cambió"
echo "  ✓ se negó (código $codigo) y la base no cambió"

sql -e "DROP DATABASE $origen; DROP DATABASE $destino;"
echo "✓ backup y restore OK"
