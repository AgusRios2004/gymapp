# 0014 — Flyway reconoce TiDB con un plugin propio, y las migraciones se prueban contra TiDB en CI

**Fecha:** 30/12/2026
**Estado:** Activa (complementa la [0013](./0013-flyway-dueno-del-esquema.md), no la reemplaza) · El problema de `backup.sh` con TiDB se resolvió en la [0015](./0015-backup-consistente-en-tidb.md)

## Contexto

El primer deploy con Flyway (PR #19) falló en Render al arrancar: `FlywaySqlException: Unable to restore connection to its original state` / `Connection is closed`. La demo siguió con la versión anterior.

- **La base de la demo es TiDB** (TiDB Cloud, como decía `docker-compose.yml`). Lo confirma que Hibernate informa `Database version: 8.0.11`, que es lo que informa TiDB (un TiDB 8.5.1 local da lo mismo), y que el error se reproduce idéntico con TiDB y no con MySQL 8.
- **Causa:** Flyway 11 de código abierto ya no trae el plugin de TiDB (`flyway-database-tidb` se publicó hasta la 10.26.5), así que trata a TiDB como un MySQL. En el baseline de una base con tablas y sin historial crea `flyway_schema_history` con `CREATE TABLE ... AS SELECT`, y TiDB responde `'CREATE TABLE ... SELECT' is not implemented yet` (error 1105). Hikari descarta esa conexión y Flyway, al intentar restaurarla, tira el `Connection is closed`, que tapa el error real.
- La base vacía no tenía el problema: sin baseline, Flyway crea la tabla de historial con un `CREATE TABLE` común.
- Nadie lo vio antes porque los tests corren en H2 (ADR-0005) y el job de CI con MySQL 8 de la 0013 solo prueba los scripts de backup, no el arranque.

## Decisión

- **Plugin propio de Flyway para TiDB** en `gymapp-back/src/main/java/com/aplicacionGym/gymapp/config/flyway/`, registrado en `META-INF/services/org.flywaydb.core.extensibility.Plugin`. Reconoce TiDB por la versión (`...-TiDB-...`) y es un MySQL en todo salvo en el baseline: crea la tabla y después inserta la fila, como hacía el plugin oficial hasta la 10. El lock sigue siendo el de MySQL (`GET_LOCK`): en el deploy fallido el lock se tomó bien y el error vino después.
- **Job de CI `db-motores-test`** (`FlywayMotorRealTest`): arranca el backend contra TiDB 8.5.1 y contra MySQL 8, sobre una base vacía, sobre una base creada por Hibernate con `ddl-auto=update` (como la demo) y con una migración posterior al baseline. Corre en los PR que tocan `pom.xml`, recursos, entidades o `config/`. En `verify.sh` el test se saltea: necesita Docker.
- Se mantiene todo lo de la 0013: Flyway dueño del esquema, `ddl-auto=validate`, `baseline-on-migrate`.

## Alternativas consideradas

- **Volver a `ddl-auto=update` o apagar Flyway en la demo:** tapa el problema y deshace la 0013.
- **Subir de versión Flyway:** no alcanza. Revisé `flyway-core` y `flyway-mysql` 11.20.3 y 12.11.0 en Maven Central y ninguno trae un tipo de base para TiDB: lo siguen tratando como MySQL.
- **Usar `flyway-database-tidb` 10.26.5 con Flyway 11.7.2:** mezcla versiones de una API interna. Las dos clases propias son más cortas que verificar esa compatibilidad.
- **Crear `flyway_schema_history` a mano en la demo:** sirve una vez, pero cualquier base nueva sobre TiDB con tablas previas vuelve a fallar, y el CI seguiría sin verlo.

## Consecuencias

- El plugin depende de clases internas de Flyway (`MySQLDatabaseType`, `MySQLDatabase`). Si una subida de Spring Boot trae otro Flyway y esas clases cambian, falla la compilación o `db-motores-test`, no el deploy.
- Cambiar de versión de TiDB en la demo: actualizar la imagen del job (`pingcap/tidb:v8.5.1`).
- **`backup.sh` tampoco anda contra TiDB** (es otro problema): `mysqldump --single-transaction` manda `UNLOCK TABLES` justo después de abrir la transacción, TiDB lo toma como fin de la transacción, y el dump se corta con `ROLLBACK TO SAVEPOINT sp: SAVEPOINT sp does not exist`. Queda anotado en `docs/RUNBOOK_BACKUPS.md` hasta que se arregle aparte. `restore.sh` sí anda.
