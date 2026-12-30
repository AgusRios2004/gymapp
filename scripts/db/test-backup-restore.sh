#!/usr/bin/env bash
# Spec 0021 / ADR-0015: prueba backup.sh y restore.sh contra un motor real. La corre el job de CI
# db-backup-restore-test.yml con una MySQL 8 y un TiDB de servicio; en local sirve con cualquiera de los dos,
# descartable:  docker run --rm -e MYSQL_ROOT_PASSWORD=x -p 3399:3306 mysql:8.0
#               docker run --rm -p 4000:4000 pingcap/tidb:v8.5.1   (con un usuario con contraseña, ver abajo)
#
# Env:  TEST_DB_HOST TEST_DB_PORT TEST_DB_USER TEST_DB_PASSWORD (un usuario que pueda crear bases)
# Usa:  mysql, mysqldump (MySQL), mydumper (TiDB), age, age-keygen
# NUNCA apuntarlo a producción: crea y borra las bases gymapp_backup_*. En TiDB además escribe mysql.tidb.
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
sql() { mysql --defaults-extra-file="$cnf" -N -B --binary-as-hex "$@"; }
# Todo el contenido de una base, tabla por tabla: columnas (nombre, tipo, nulos, default) y todas las filas
# ordenadas por todas las columnas. Dos bases con el mismo contenido dan el mismo texto.
contenido() {
    local base="$1" t n orden
    for t in $(sql -e "SELECT table_name FROM information_schema.tables WHERE table_schema='$base' ORDER BY 1"); do
        echo "## $t"
        sql -e "SELECT column_name, column_type, is_nullable, IFNULL(column_default, 'NULL') FROM information_schema.columns
                WHERE table_schema='$base' AND table_name='$t' ORDER BY ordinal_position"
        n="$(sql -e "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema='$base' AND table_name='$t'")"
        orden="$(seq -s, 1 "$n")"
        sql -e "SELECT * FROM \`$base\`.\`$t\` ORDER BY $orden"
    done
}
filas() { sql -e "SELECT COUNT(*) FROM \`$1\`.\`$2\`"; }
falla() { echo "✗ $*" >&2; exit 1; }

version="$(sql -e "SELECT VERSION()")"
es_tidb=false
[[ "$version" == *TiDB* ]] && es_tidb=true
echo "· Motor: $version"
if $es_tidb && [ -z "$(sql -e "SELECT 1 FROM mysql.tidb WHERE variable_name='tikv_gc_safe_point'")" ]; then
    # Solo para el TiDB de prueba (pingcap/tidb sin TiKV): no corre el GC, no hay safe point y TiDB rechaza
    # tidb_snapshot ("can not get 'tikv_gc_safe_point'"). En un cluster real o en TiDB Cloud lo escribe el GC.
    sql -e "INSERT INTO mysql.tidb VALUES ('tikv_gc_safe_point', '20000101-00:00:00.000 +0000', 'test-backup-restore.sh')"
fi

origen=gymapp_backup_origen
destino=gymapp_backup_destino
foto=gymapp_backup_foto
sql -e "DROP DATABASE IF EXISTS $origen; DROP DATABASE IF EXISTS $destino; DROP DATABASE IF EXISTS $foto;
        CREATE DATABASE $origen; CREATE DATABASE $destino; CREATE DATABASE $foto;"
sql "$origen" < "$v1"
# Datos que un volcado mal hecho rompe: acentos, comillas, saltos de línea, NULL, bits, decimales y fechas.
sql "$origen" <<'SQL'
INSERT INTO person (name, last_name, dni, phone, email, password) VALUES ('Ada', 'Admin', '11111111', '1100000000', 'ada@test.com', 'x');
INSERT INTO administrator (id) VALUES (LAST_INSERT_ID());
INSERT INTO person (name, last_name, dni, phone, email, password) VALUES ('Pía', 'O''Brien', '22222222', NULL, 'pia@test.com', 'línea 1\nlínea 2 con "comillas" y \\ barra');
INSERT INTO professor (id, active) VALUES (LAST_INSERT_ID(), b'1');
INSERT INTO person (name, last_name, dni, phone, email, password) VALUES ('Ñandú', 'Güemes', '33333333', '1100000002', 'nandu@test.com', 'x');
INSERT INTO client (id, active, height, primary_goal, target_weight) VALUES (LAST_INSERT_ID(), b'0', 1.755, 'Ganar músculo; sin dolor', NULL);
INSERT INTO monthly_type (duration_days, price, type) VALUES (30, 15000.5, 'Plan Básico'), (30, 22000, 'Plan Full');
INSERT INTO exercise (name, muscle_group, description, exercise_type) VALUES ('Sentadilla', 'Piernas', 'Cuádriceps\ty glúteos', 'FUERZA_PESAS');
INSERT INTO assistance (date, input_hour, client_id, staff_id)
  SELECT '2026-12-29', '07:30:15.123456', c.id, p.id FROM client c, professor p;
SQL

age-keygen -o "$tmp/clave.txt" 2>/dev/null
export BACKUP_AGE_RECIPIENT="$(age-keygen -y "$tmp/clave.txt")" BACKUP_AGE_IDENTITY="$tmp/clave.txt"

echo "· AC-0021-06: el backup sale cifrado"
archivo="$(DB_NAME=$origen "$aqui/backup.sh" "$tmp/backups")"
[ -s "$archivo" ] || falla "backup.sh no generó $archivo"
if gunzip -t < "$archivo" 2>/dev/null; then falla "el backup se puede descomprimir sin descifrar"; fi
if grep -aqE 'CREATE TABLE|INSERT INTO|ada@test.com' "$archivo"; then falla "el backup tiene SQL en claro"; fi
echo "  ✓ cifrado"

echo "· AC-0021-05: backup + restore deja los mismos datos en cada tabla"
DB_NAME=$destino "$aqui/restore.sh" "$archivo" > /dev/null
contenido $origen > "$tmp/origen.txt"
contenido $destino > "$tmp/destino.txt"
[ "$(grep -c '^## ' "$tmp/origen.txt")" -gt 20 ] || falla "la base de origen no tiene el esquema de V1"
[ "$(filas $origen person)" -eq 3 ] || falla "faltan los datos de prueba en el origen"
diff "$tmp/origen.txt" "$tmp/destino.txt" || falla "el destino no quedó igual al origen"
echo "  ✓ $(grep -c '^## ' "$tmp/destino.txt") tablas con columnas y filas idénticas"

echo "· AC-0021-07: restore se niega sobre una base con tablas"
set +e
DB_NAME=$origen "$aqui/restore.sh" "$archivo" > /dev/null 2>"$tmp/error.txt"
codigo=$?
set -e
[ "$codigo" -ne 0 ] || falla "restore.sh pisó una base con tablas sin --force"
grep -q -- '--force' "$tmp/error.txt" || falla "el error no explica que hace falta --force"
contenido $origen | diff "$tmp/origen.txt" - || falla "la base de origen cambió"
echo "  ✓ se negó (código $codigo) y la base no cambió"

if $es_tidb; then
    echo "· AC-0021-09: en TiDB el backup es una foto de un solo instante (tidb_snapshot)"
    tso="$(sql -e "BEGIN; SELECT @@tidb_current_ts; COMMIT;")"
    # Después del TSO cambian dos tablas en una misma transacción: la foto no tiene que ver ninguno de los dos cambios.
    sql "$origen" -e "BEGIN;
        INSERT INTO person (name, last_name, dni, phone, email, password) VALUES ('Tarde', 'Llegó', '44444444', '1', 'tarde@test.com', 'x');
        UPDATE monthly_type SET price = price * 2; COMMIT;"
    [ "$(filas $origen person)" -eq 4 ] || falla "no se agregó la fila posterior al TSO"
    foto_archivo="$(DB_NAME=$origen BACKUP_SNAPSHOT=$tso "$aqui/backup.sh" "$tmp/foto")"
    DB_NAME=$foto "$aqui/restore.sh" "$foto_archivo" > /dev/null
    contenido $foto > "$tmp/foto.txt"
    diff "$tmp/origen.txt" "$tmp/foto.txt" || falla "la foto no es el estado de la base en el TSO $tso"
    echo "  ✓ la foto en el TSO $tso no tiene los cambios posteriores"

    echo "· AC-0021-09: si TiDB ya no tiene la versión pedida (GC), el backup falla y no deja archivo"
    set +e
    DB_NAME=$origen BACKUP_SNAPSHOT=1 "$aqui/backup.sh" "$tmp/vieja" > /dev/null 2>"$tmp/error-gc.txt"
    codigo=$?
    set -e
    [ "$codigo" -ne 0 ] || falla "backup.sh no falló con un snapshot anterior al GC"
    [ -z "$(ls -A "$tmp/vieja" 2>/dev/null)" ] || falla "quedó un archivo de un backup fallido: $(ls "$tmp/vieja")"
    grep -q 'GC safe point' "$tmp/error-gc.txt" || falla "el error no menciona el GC: $(tail -2 "$tmp/error-gc.txt")"
    echo "  ✓ falló (código $codigo) sin dejar archivo"
else
    echo "· BACKUP_SNAPSHOT se rechaza fuera de TiDB"
    set +e
    DB_NAME=$origen BACKUP_SNAPSHOT=1 "$aqui/backup.sh" "$tmp/vieja" > /dev/null 2>&1
    codigo=$?
    set -e
    [ "$codigo" -eq 2 ] || falla "backup.sh aceptó BACKUP_SNAPSHOT en MySQL (código $codigo)"
    echo "  ✓ rechazado"
fi

sql -e "DROP DATABASE $origen; DROP DATABASE $destino; DROP DATABASE $foto;"
echo "✓ backup y restore OK ($version)"
