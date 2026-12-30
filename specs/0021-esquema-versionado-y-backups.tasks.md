# Tareas — 0021 — Esquema de la base versionado con Flyway y backup diario cifrado

Spec: [`0021-esquema-versionado-y-backups.md`](./0021-esquema-versionado-y-backups.md)

El tamaño es relativo (S/M/L), no horas. T1 a T3 son backend; T4 a T6 son scripts y CI. Las dos mitades no dependen entre sí, salvo T5, que usa el `V1` de T2.

En todas: test rojo primero, con el AC-ID en el nombre (en los scripts, el AC-ID va en el nombre del step de CI o del caso de test de bash).

---

## T1 — ADR: Flyway como dueño del esquema

**Toca:** `docs/adr/0013-flyway-dueno-del-esquema.md` (nuevo), `docs/adr/README.md`, `docs/SITEMAP.md`
**Depende de:** ninguna
**Tamaño:** S
**Cubre:** — (decisión; la verifican T2 y T3)

- Por qué Flyway y no Liquibase ni `ddl-auto`; por qué H2 + un job con MySQL real en vez de Testcontainers (ADR-0005).

---

## T2 — `V1` y Flyway en el arranque

**Toca:** `gymapp-back/pom.xml`, `src/main/resources/db/migration/V1__esquema_inicial.sql` (nuevo), `src/main/resources/application.properties`, `src/test/resources/application.properties`, `src/test/java/.../db/FlywaySchemaTest.java` (nuevo)
**Depende de:** T1
**Tamaño:** L (la más incierta, ver handoff de la spec)
**Cubre:** AC-0021-01, 02, 04

- `flyway-core` + `flyway-mysql`. `spring.flyway.baseline-on-migrate=true`, `baseline-version=1`.
- Para generar `V1`: levantar una MySQL 8 vacía con `ddl-auto=create` y el seed apagado, hacer `mysqldump --no-data` y limpiar el SQL hasta que corra en MySQL y en H2 en modo MySQL.
- `ddl-auto=validate` en main y en test; `show-sql=${SHOW_SQL:false}`.
- AC-0021-02: una entidad de prueba solo del classpath de test, con una columna que no existe en `V1`, en un contexto propio.

---

## T3 — Baseline sobre una base que ya existe

**Toca:** `src/test/java/.../db/FlywayBaselineTest.java` (nuevo)
**Depende de:** T2
**Tamaño:** S
**Cubre:** AC-0021-03

- H2 con las tablas creadas a mano (ejecutando `V1` por fuera de Flyway) y sin historial; después se corre Flyway y se verifica la fila de baseline.

---

## T4 — `backup.sh` y `restore.sh`

**Toca:** `scripts/db/backup.sh` (nuevo), `scripts/db/restore.sh` (nuevo), `scripts/db/test-backup-restore.sh` (nuevo)
**Depende de:** ninguna
**Tamaño:** M
**Cubre:** AC-0021-06, 07

- `backup.sh`: `mysqldump --single-transaction --routines --no-tablespaces` → `gzip` → `age -r "$BACKUP_AGE_RECIPIENT"`. Salida: `gymapp-AAAAMMDD-HHMMZ.sql.gz.age`. `set -euo pipefail`, sin `set -x`.
- `restore.sh`: si la base de destino tiene tablas, sale con error salvo `--force`.
- `test-backup-restore.sh` lo usa T5; también sirve en local con `docker compose up db`.

---

## T5 — Job de CI: backup y restauración contra MySQL real

**Toca:** `.github/workflows/db-backup-restore-test.yml` (nuevo)
**Depende de:** T2, T4
**Tamaño:** M
**Cubre:** AC-0021-05

- MySQL 8 como `services:`. Se aplica `V1` con el plugin de Maven de Flyway (o el CLI), se cargan unas filas de prueba, se hace backup con un par `age` generado en el mismo job, se restaura en otra base y se comparan los `COUNT(*)` por tabla.
- Corre en los PR que tocan `db/migration/` o `scripts/db/`. **No** se agrega a `harness.config.yml`: la compuerta local sigue sin Docker.

---

## T6 — Workflow de backup diario y runbook

**Toca:** `.github/workflows/db-backup.yml` (nuevo), `docs/RUNBOOK_BACKUPS.md` (nuevo), `docs/SITEMAP.md`
**Depende de:** T4
**Tamaño:** S
**Cubre:** AC-0021-08

- `schedule` diario (fuera del horario pico del gimnasio, por ejemplo 06:00 UTC = 03:00 en Argentina) + `workflow_dispatch`. Secretos: `PROD_DB_HOST`, `PROD_DB_PORT`, `PROD_DB_NAME`, `PROD_DB_USER`, `PROD_DB_PASSWORD`, `BACKUP_AGE_RECIPIENT`.
- `actions/upload-artifact` con `retention-days: 30`.
- AC-0021-08: un step que hace grep sobre el YAML y los scripts buscando `set -x`, `echo $PROD_DB_` y similares, y falla si encuentra alguno.
- Runbook: generar las claves `age`, cargar los secretos, restaurar, reparar una migración fallida, y la nota de los 60 días sin actividad.
