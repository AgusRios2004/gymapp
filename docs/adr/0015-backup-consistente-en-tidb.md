# 0015 — El backup de TiDB se hace con mydumper en un TSO fijo; el de MySQL sigue con mysqldump

**Fecha:** 30/12/2026
**Estado:** Activa (resuelve el problema de backup que dejó anotado la [0014](./0014-flyway-reconoce-tidb.md))

## Contexto

La demo corre sobre TiDB Cloud ([ADR-0014](./0014-flyway-reconoce-tidb.md)). `scripts/db/backup.sh` (spec 0021) volcaba con `mysqldump --single-transaction`, y eso no anda en TiDB: mysqldump manda `UNLOCK TABLES` justo después de `START TRANSACTION WITH CONSISTENT SNAPSHOT`, TiDB lo toma como fin de la transacción (en su log general, `txnStartTS` vuelve a 0) y el dump se corta con `ROLLBACK TO SAVEPOINT sp: SAVEPOINT sp does not exist (1305)`.

Sacar `--single-transaction` hace que termine, pero cada tabla se lee en un momento distinto. Un pago grabado a mitad del volcado puede quedar sin su cliente, o al revés.

TiDB da consistencia de otra forma: con `tidb_snapshot = <TSO>`, una sesión lee la base como estaba en ese instante (MVCC). mysqldump no deja ejecutar nada en su sesión antes de volcar: no tiene `--init-command` y rechaza `init-command` en el archivo de opciones.

## Decisión

- `backup.sh` mira `SELECT VERSION()`:
  - **MySQL:** sigue igual (`mysqldump --single-transaction`), con la misma garantía de antes: una transacción `REPEATABLE READ` de InnoDB.
  - **TiDB:** toma un TSO (`@@tidb_current_ts` de una transacción nueva) y vuelca con **mydumper `--tidb-snapshot <TSO>`**. Cada conexión de mydumper fija `tidb_snapshot` en ese TSO antes de leer.
- **Garantía en TiDB:** todas las tablas, estructura y datos, salen del mismo instante. Si TiDB ya no tiene esa versión porque el GC la borró (`tidb_gc_life_time`, 10 minutos por defecto), mydumper falla y `backup.sh` no deja archivo. Puede fallar, pero nunca sale una copia mezclada.
- `backup.sh` arma con los archivos de mydumper **un solo SQL con el mismo formato que mysqldump** (`CREATE DATABASE`, `USE`, `DROP TABLE IF EXISTS`, `CREATE TABLE`, `INSERT`, con las claves foráneas apagadas mientras carga). Así `restore.sh` no cambia y restaura los dos.
- `BACKUP_SNAPSHOT` (opcional, solo TiDB) pide un TSO o una fecha concretos. Lo usa el test de consistencia y sirve para sacar la foto de antes de un error, dentro de la ventana del GC.
- **CI:** `db-backup-restore-test` corre contra MySQL 8 y TiDB 8.5.1. Compara columnas y todas las filas de cada tabla restaurada con las originales, y en TiDB prueba que la foto no ve cambios posteriores al TSO y que un TSO borrado por el GC hace fallar el backup (AC-0021-09).

## Alternativas consideradas

- **mysqldump sin `--single-transaction`:** termina, pero sin foto consistente. Descartada por lo del contexto.
- **Dumpling** (la herramienta oficial de TiDB): hace lo mismo con `tidb_snapshot`, pero la contraseña solo se le puede pasar por la línea de comandos (`-p`), y eso lo prohíbe el AC-0021-08. Además, hay que bajar un binario de 39 MB fuera de los repositorios de Ubuntu.
- **Exportación de TiDB Cloud:** es consistente, pero se dispara desde la consola o la API de TiDB Cloud, con otra credencial. Deja el backup afuera del workflow, del cifrado con `age` y del mail de error.
- **mydumper también para MySQL:** sumaría riesgo sin ganar nada; mysqldump ya da una foto consistente en MySQL.

## Consecuencias

- El workflow y quien haga un backup a mano de la demo necesitan `mydumper` (`apt install mydumper`, versión 0.10 en Ubuntu 24.04).
- mydumper 0.10 ignora el `ssl-mode` del archivo de opciones. `backup.sh` le pasa `--ssl`, que equivale a `REQUIRED` (TLS obligatorio, sin verificar el certificado), igual que el `ssl-mode` por defecto de los scripts.
- En TiDB el volcado pasa por un directorio temporal sin cifrar (700, se borra al salir). En MySQL sigue yendo directo a `gzip | age`.
- Si la base crece hasta que el volcado tarde más que la ventana del GC, el backup va a empezar a fallar. Hoy tarda segundos.
- El TiDB del CI no tiene TiKV ni GC. El test escribe a mano el safe point en `mysql.tidb` para poder usar `tidb_snapshot`.
- No se probó contra TiDB Cloud (no nos conectamos a la demo). Sí se probó con un usuario con solo `SELECT` y con TLS obligatorio (`REQUIRE SSL`) en un TiDB 8.5.1 local.
