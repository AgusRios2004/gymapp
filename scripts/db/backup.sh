#!/usr/bin/env bash
# Spec 0021 / ADR-0015: vuelca la base entera (estructura y datos), la comprime y la cifra con una clave
# pública age. Sin la clave privada el archivo no se puede leer.
#
# Uso:   scripts/db/backup.sh [DIRECTORIO_DE_SALIDA]
# Env:   DB_HOST DB_PORT DB_NAME DB_USER DB_PASSWORD [DB_SSL_MODE] BACKUP_AGE_RECIPIENT
#        [BACKUP_SNAPSHOT]  solo TiDB: TSO o fecha 'AAAA-MM-DD hh:mm:ss' a volcar (por defecto, ahora)
# Usa:   mysql, age; mysqldump en MySQL; mydumper en TiDB
# Sale:  imprime la ruta del archivo gymapp-AAAAMMDD-HHMMZ.sql.gz.age
#
# Consistencia (los dos motores dan una foto de un único instante de toda la base):
# - MySQL: mysqldump --single-transaction lee todo dentro de una transacción REPEATABLE READ de InnoDB.
# - TiDB:  mysqldump --single-transaction NO sirve (manda UNLOCK TABLES, que en TiDB cierra la transacción).
#          Se toma un TSO y mydumper lee todas las tablas con tidb_snapshot = ese TSO. Si TiDB ya no tiene
#          esa versión (el GC la borró: tidb_gc_life_time, 10 min por defecto) mydumper falla y no queda archivo.
set -euo pipefail

: "${BACKUP_AGE_RECIPIENT:?Falta BACKUP_AGE_RECIPIENT (la clave pública age, empieza con age1)}"
# shellcheck source=_mysql_credenciales.sh
source "$(dirname "$0")/_mysql_credenciales.sh"

destino="${1:-.}"
mkdir -p "$destino"
archivo="$destino/gymapp-$(date -u +%Y%m%d-%H%MZ).sql.gz.age"
parcial="$archivo.parcial"
trabajo="$(mktemp -d)"
trap 'rm -rf "$MYSQL_CNF" "$parcial" "$trabajo"' EXIT

sql() { mysql --defaults-extra-file="$MYSQL_CNF" -N -B "$@"; }

volcar_mysql() {
    # --single-transaction: copia consistente sin bloquear las tablas mientras el gimnasio opera.
    mysqldump --defaults-extra-file="$MYSQL_CNF" \
        --single-transaction --routines --triggers --no-tablespaces --set-gtid-purged=OFF \
        --databases "$DB_NAME"
}

volcar_tidb() {
    local snapshot="${BACKUP_SNAPSHOT:-}" salida="$trabajo/mydumper" f tabla
    if [ -z "$snapshot" ]; then
        # TSO de "ahora": el que TiDB le asigna a una transacción nueva.
        snapshot="$(sql -e "BEGIN; SELECT @@tidb_current_ts; COMMIT;")"
    fi
    # mydumper lee host, usuario y contraseña del mismo archivo 600 que mysql (nunca de la línea de comandos),
    # pero ignora su ssl-mode: sin --ssl se conecta sin TLS. Con --ssl exige TLS (equivale a REQUIRED).
    local tls=()
    [ "$DB_SSL_MODE" = "DISABLED" ] || tls=(--ssl)
    mydumper --defaults-file="$MYSQL_CNF" "${tls[@]}" --database "$DB_NAME" --outputdir "$salida" \
        --tidb-snapshot "$snapshot" --threads 2 --verbose 1 >&2

    # mydumper deja un archivo por tabla. Se arma un único SQL con el mismo formato que espera restore.sh.
    # Vistas, triggers y rutinas no se usan (TiDB no tiene triggers ni rutinas): si aparecen, fallar.
    if compgen -G "$salida/*-schema-view.sql" > /dev/null || compgen -G "$salida/*-schema-triggers.sql" > /dev/null \
        || compgen -G "$salida/*-schema-post.sql" > /dev/null; then
        echo "mydumper volcó vistas, triggers o rutinas, y backup.sh no sabe armarlos. No se generó el backup." >&2
        return 1
    fi
    echo "-- Backup de gymapp (TiDB, mydumper). Snapshot TSO: $snapshot"
    echo "/*!40101 SET NAMES utf8mb4 */;"
    echo "/*!40014 SET FOREIGN_KEY_CHECKS=0 */;"
    echo "CREATE DATABASE /*!32312 IF NOT EXISTS*/ \`$DB_NAME\` /*!40100 DEFAULT CHARACTER SET utf8mb4 */;"
    echo "USE \`$DB_NAME\`;"
    for f in "$salida/$DB_NAME".*-schema.sql; do
        tabla="${f#"$salida/$DB_NAME".}"
        tabla="${tabla%-schema.sql}"
        echo "DROP TABLE IF EXISTS \`$tabla\`;"
        cat "$f"
        echo
    done
    for f in "$salida/$DB_NAME".*.sql; do
        case "$f" in *-schema.sql) continue ;; esac
        cat "$f"
        echo
    done
    echo "/*!40014 SET FOREIGN_KEY_CHECKS=1 */;"
}

version="$(sql -e "SELECT VERSION()")"
if [[ "$version" != *TiDB* ]] && [ -n "${BACKUP_SNAPSHOT:-}" ]; then
    echo "BACKUP_SNAPSHOT solo existe en TiDB (esta base es $version)." >&2
    exit 2
fi

# En MySQL el volcado va directo a gzip y age: nunca toca el disco sin cifrar. En TiDB, mydumper escribe
# los archivos por tabla en un directorio temporal (700) que se borra al salir.
{
    if [[ "$version" == *TiDB* ]]; then volcar_tidb; else volcar_mysql; fi
} | gzip -9 | age -r "$BACKUP_AGE_RECIPIENT" > "$parcial"

# Solo se renombra si toda la cadena terminó bien (pipefail): nunca queda un backup a medias con nombre final.
mv "$parcial" "$archivo"
echo "$archivo"
