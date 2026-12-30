# Runbook — backups de la base y migraciones

> Spec [0021](../specs/0021-esquema-versionado-y-backups.md) · [ADR-0013](./adr/0013-flyway-dueno-del-esquema.md) · [ADR-0015](./adr/0015-backup-consistente-en-tidb.md) (backup en TiDB).

## Cómo funciona

- Todos los días a las 03:00 (Argentina), el workflow **db-backup** vuelca la base de producción, la comprime y la **cifra con una clave pública `age`**. El archivo queda como artefacto del run durante **30 días**.
- El repo es público: cualquiera con cuenta de GitHub puede bajar los artefactos, pero sin la clave privada no se pueden leer.
- Si el backup falla, GitHub le manda un mail al dueño del repo.
- `backup.sh` mira el motor y, según cuál sea, elige la herramienta. En los dos casos el volcado es una **foto de un único instante** de toda la base:

  | Motor | Herramienta | Cómo se garantiza la consistencia |
  |:---|:---|:---|
  | MySQL 8 | `mysqldump --single-transaction` | Todo se lee dentro de una sola transacción `REPEATABLE READ` de InnoDB. |
  | TiDB (la demo, TiDB Cloud) | `mydumper --tidb-snapshot` | Se toma un TSO (un instante de TiDB) y todas las tablas se leen en ese TSO. Si TiDB ya borró esa versión (GC), el backup **falla** y no deja archivo; nunca sale una copia mezclada. |

- La salida es la misma en los dos motores (un SQL con `CREATE DATABASE`, `USE`, tablas y datos), así que `restore.sh` es uno solo.

## Configuración (una sola vez)

1. Instalar `age` (`sudo apt install age` o `brew install age`).
2. Generar el par de claves **en tu máquina**:

   ```bash
   age-keygen -o gymapp-backup-clave.txt
   # Imprime: Public key: age1....
   ```

   **Guardá `gymapp-backup-clave.txt` en un gestor de contraseñas (Bitwarden, 1Password) y borralo del disco.** Sin ese archivo, los backups no se pueden abrir. No va al repo ni a GitHub.
3. (Recomendado) Crear en la base un **usuario solo para el backup**, con `SELECT` sobre la base de la app y nada más. En TiDB alcanza con eso (probado con TiDB 8.5.1). Así, si se filtra el secreto, con él no se puede escribir.
4. En GitHub → Settings → Secrets and variables → Actions, cargar:

   | Secreto | Valor |
   |:---|:---|
   | `PROD_DB_HOST`, `PROD_DB_PORT`, `PROD_DB_NAME` | los de la base de producción (los tiene el servicio en Render; en TiDB Cloud el puerto suele ser 4000) |
   | `PROD_DB_USER`, `PROD_DB_PASSWORD` | el usuario del paso 3 (o el de la app) |
   | `BACKUP_AGE_RECIPIENT` | la clave **pública** (`age1...`) |

5. Si el cluster de TiDB Cloud filtra por IP, permitir el acceso desde los runners de GitHub (sus IPs cambian, no hay una fija).
6. Correr el workflow a mano una vez (Actions → db-backup → Run workflow). El run tiene que terminar en verde y con el artefacto `gymapp-db-backup-<id>` adjunto.
7. Probar ese primer backup (sección "Probar que los backups sirven").

## Restaurar

```bash
# 1. Bajar el artefacto del run (Actions → db-backup → el run → Artifacts) y descomprimir el .zip.
# 2. Restaurar en una base VACÍA (restore.sh se niega a pisar una base con tablas sin --force):
DB_HOST=... DB_PORT=... DB_USER=... DB_PASSWORD=... DB_NAME=gym_restaurada \
BACKUP_AGE_IDENTITY=./gymapp-backup-clave.txt \
  scripts/db/restore.sh gymapp-AAAAMMDD-HHMMZ.sql.gz.age
```

Para restaurar sobre producción: primero restaurá en una base aparte y revisala. Recién después apuntá el backend a esa base o usá `--force` sabiendo que pisa lo que haya.

## Probar que los backups sirven

Una vez por mes: bajar el último artefacto y restaurarlo en una base descartable. Un backup que nunca se restauró no es un backup.

- Lo más fiel es un TiDB local: `docker run --rm -p 4000:4000 pingcap/tidb:v8.5.1`, y crear un usuario con contraseña (`restore.sh` exige una) con `DB_SSL_MODE=DISABLED`.
- También restaura en MySQL 8 (`docker run --rm -e MYSQL_ROOT_PASSWORD=x -p 3399:3306 mysql:8.0`): los comentarios propios de TiDB (`/*T![clustered_index] ... */`) MySQL los ignora.

## Backup a mano desde tu máquina

```bash
sudo apt install age mysql-client mydumper   # mydumper solo hace falta si la base es TiDB
DB_HOST=... DB_PORT=... DB_NAME=... DB_USER=... DB_PASSWORD=... BACKUP_AGE_RECIPIENT=age1... \
  scripts/db/backup.sh ./backups
```

Con `BACKUP_SNAPSHOT='AAAA-MM-DD hh:mm:ss'` (o un TSO) se vuelca la base **como estaba en ese momento**. Solo funciona en TiDB y dentro de la ventana del GC, que por defecto es de 10 minutos. Sirve para sacar la foto de justo antes de un error si se reacciona rápido. La fecha se interpreta en la zona horaria de la base (`SELECT @@time_zone`). En un TiDB con la zona del sistema en UTC es UTC, no la hora argentina. Si hay dudas, usá un TSO.

## Deploy con migraciones nuevas

1. Correr **db-backup** a mano.
2. Deployar. Flyway aplica las migraciones pendientes al arrancar.
3. Si una migración falla a mitad (en MySQL y en TiDB el DDL no es transaccional), el backend no arranca y queda una fila con `success = 0` en `flyway_schema_history`. Hay que deshacer a mano lo que la migración llegó a hacer, borrar esa fila y redeployar con la migración corregida. Si no se puede deshacer limpio, restaurar el backup del paso 1.

## ⚠️ Cosas a vigilar

- **GitHub desactiva los workflows programados de un repo público después de 60 días sin actividad.** Si el repo pasa dos meses sin commits, entrar a Actions y reactivar **db-backup**.
- La base de la demo es TiDB Cloud (confirmado el 30/12/2026, ver [ADR-0014](./adr/0014-flyway-reconoce-tidb.md)), que exige TLS: `backup.sh` usa `ssl-mode=REQUIRED` por defecto. Para una base local sin TLS: `DB_SSL_MODE=DISABLED`. `mydumper` solo sabe pedir TLS o no pedirlo: con cualquier valor distinto de `DISABLED` usa `--ssl`, que equivale a `REQUIRED`, aunque se pida `VERIFY_IDENTITY`.
- **Ventana del GC en TiDB.** Si un backup tarda más que `tidb_gc_life_time` (10 minutos por defecto), falla con un error del GC. Hoy la base tarda segundos. mydumper no extiende el GC por su cuenta. Si algún día la base crece hasta tardar minutos, hay que subir `tidb_gc_life_time` (si el plan de TiDB Cloud lo permite) o pasar a la exportación de TiDB Cloud.
- En TiDB, mydumper escribe los archivos por tabla **sin cifrar** en un directorio temporal (permisos 700) que `backup.sh` borra al terminar, falle o no. En el runner de GitHub la máquina se descarta después del job; en tu máquina, el directorio queda en `/tmp` mientras dura el backup. En MySQL el volcado va directo a `gzip | age` y no toca el disco.
- **El job `db-backup-restore-test` prueba contra un TiDB sin TiKV**, que no tiene GC. El test escribe a mano el "safe point" del GC en `mysql.tidb` para que TiDB acepte `tidb_snapshot`. En un cluster real (y en TiDB Cloud) ese valor lo mantiene el GC.
- Flyway sobre TiDB: el baseline de una base con tablas funciona por el plugin del [ADR-0014](./adr/0014-flyway-reconoce-tidb.md). Si el arranque vuelve a fallar con `Unable to restore connection to its original state`, el error real está más arriba en el log (buscá `marked as broken`).
- Si Render tiene definida `SPRING_JPA_HIBERNATE_DDL_AUTO=update`, hay que **borrarla**: si no, pisa el `validate` y Hibernate vuelve a tocar el esquema.
