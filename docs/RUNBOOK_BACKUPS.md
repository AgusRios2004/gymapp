# Runbook — backups de la base y migraciones

> Spec [0021](../specs/0021-esquema-versionado-y-backups.md) · [ADR-0013](./adr/0013-flyway-dueno-del-esquema.md).

## Cómo funciona

- Todos los días a las 03:00 (Argentina), el workflow **db-backup** vuelca la base de producción, la comprime y la **cifra con una clave pública `age`**. El archivo queda como artefacto del run durante **30 días**.
- El repo es público: cualquiera con cuenta de GitHub puede bajar los artefactos, pero sin la clave privada no se pueden leer.
- Si el backup falla, GitHub le manda un mail al dueño del repo.

## Configuración (una sola vez)

1. Instalar `age` (`sudo apt install age` o `brew install age`).
2. Generar el par de claves **en tu máquina**:

   ```bash
   age-keygen -o gymapp-backup-clave.txt
   # Imprime: Public key: age1....
   ```

   **Guardá `gymapp-backup-clave.txt` en un gestor de contraseñas (Bitwarden, 1Password) y borralo del disco.** Sin ese archivo, los backups no se pueden abrir. No va al repo ni a GitHub.
3. En GitHub → Settings → Secrets and variables → Actions, cargar:

   | Secreto | Valor |
   |:---|:---|
   | `PROD_DB_HOST`, `PROD_DB_PORT`, `PROD_DB_NAME`, `PROD_DB_USER`, `PROD_DB_PASSWORD` | los mismos de la base de producción (los tiene el servicio en Render) |
   | `BACKUP_AGE_RECIPIENT` | la clave **pública** (`age1...`) |

4. Correr el workflow a mano una vez (Actions → db-backup → Run workflow) y comprobar que el artefacto aparece.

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

Una vez por mes: bajar el último artefacto y restaurarlo en una base descartable (`docker run --rm -e MYSQL_ROOT_PASSWORD=x -p 3399:3306 mysql:8.0`). Un backup que nunca se restauró no es un backup.

## Deploy con migraciones nuevas

1. Correr **db-backup** a mano. ⚠️ Hoy falla contra TiDB (ver "Cosas a vigilar"): hasta que se arregle, el respaldo previo se hace a mano con `mysqldump --skip-lock-tables` (sin `--single-transaction`), en un momento sin uso de la demo, porque así no es una foto consistente.
2. Deployar. Flyway aplica las migraciones pendientes al arrancar.
3. Si una migración falla a mitad (en MySQL el DDL no es transaccional), el backend no arranca y queda una fila con `success = 0` en `flyway_schema_history`. Hay que deshacer a mano lo que la migración llegó a hacer, borrar esa fila y redeployar con la migración corregida. Si no se puede deshacer limpio, restaurar el backup del paso 1.

## ⚠️ Cosas a vigilar

- **GitHub desactiva los workflows programados de un repo público después de 60 días sin actividad.** Si el repo pasa dos meses sin commits, entrar a Actions y reactivar **db-backup**.
- La base de la demo es TiDB Cloud (confirmado el 30/12/2026, ver [ADR-0014](./adr/0014-flyway-reconoce-tidb.md)), que exige TLS: `backup.sh` usa `ssl-mode=REQUIRED` por defecto. Para una MySQL local sin TLS: `DB_SSL_MODE=DISABLED`.
- **`backup.sh` no anda contra TiDB.** `mysqldump --single-transaction` manda `UNLOCK TABLES` después de abrir la transacción, TiDB lo toma como fin de la transacción y el dump se corta con `ROLLBACK TO SAVEPOINT sp: SAVEPOINT sp does not exist (1305)`. Reproducido con TiDB 8.5.1 y `mysqldump` 8.0.46 de Ubuntu 24.04 (el workflow instala `mysql-client` de Ubuntu en `ubuntu-latest`, así que es probable que falle igual; contra TiDB Cloud no lo probé). El job de CI `db-backup-restore-test` usa MySQL 8 y no lo ve. Pendiente de arreglo aparte (por ejemplo, Dumpling, o `mysqldump` sin `--single-transaction` con `tidb_snapshot`). `restore.sh` sí anda contra TiDB.
- Flyway sobre TiDB: el baseline de una base con tablas funciona por el plugin del [ADR-0014](./adr/0014-flyway-reconoce-tidb.md). Si el arranque vuelve a fallar con `Unable to restore connection to its original state`, el error real está más arriba en el log (buscá `marked as broken`).
- Si Render tiene definida `SPRING_JPA_HIBERNATE_DDL_AUTO=update`, hay que **borrarla**: si no, pisa el `validate` y Hibernate vuelve a tocar el esquema.
