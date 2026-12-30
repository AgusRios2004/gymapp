# 0013 — Flyway es el dueño del esquema; Hibernate solo valida

**Fecha:** 07/12/2026
**Estado:** Activa · Complementada por [ADR-0014](./0014-flyway-reconoce-tidb.md) (TiDB)

## Contexto

Hasta acá el esquema lo creaba y modificaba Hibernate (`ddl-auto=update`). Sirvió mientras la base solo tenía datos de prueba, pero `update` no borra ni renombra columnas, no avisa qué va a cambiar y no deja historial. Lo que viene (multi-gimnasio: `gym_id` en todas las tablas, con datos reales de gimnasios) no se puede aplicar a ciegas. Ver la [spec 0021](../../specs/0021-esquema-versionado-y-backups.md).

## Decisión

- **Flyway** aplica las migraciones de `gymapp-back/src/main/resources/db/migration/` al arrancar. `V1__esquema_inicial.sql` es el esquema que generaba Hibernate al 07/12/2026 (dump de MySQL 8 con las claves foráneas movidas al final).
- **Hibernate valida** (`ddl-auto=validate`) en todos los entornos, tests incluidos. Si una entidad no coincide con el esquema, el backend no arranca.
- Una base que ya existía sin historial (la demo) se marca como versión 1 sin ejecutar `V1` (`baseline-on-migrate`).
- **Tests:** las mismas migraciones corren en H2 en modo MySQL, con una base nueva por contexto (`${random.uuid}` en la URL). La compatibilidad con MySQL real la prueba un job de CI con una MySQL 8 de servicio. No se usa Testcontainers.

## Alternativas consideradas

- **Seguir con `ddl-auto=update`:** descartada por lo del contexto.
- **Liquibase:** hace lo mismo con más ceremonia (changelogs en XML/YAML). Con un solo motor de base, SQL plano alcanza y se lee mejor.
- **Testcontainers en los tests de Java:** probaría todo contra MySQL real, pero obliga a tener Docker en Sandcastle y en la máquina (ADR-0005 pide que la compuerta corra igual en todos lados).

## Consecuencias

- Todo cambio de entidad lleva su migración `V<n>__descripcion.sql` en el mismo PR. Sin ella, el arranque falla en los tests.
- Las migraciones tienen que correr en MySQL y en H2 en modo MySQL. Si algo no tiene equivalente, se resuelve en la migración (como las claves foráneas al final de `V1`).
- Una migración que falla a mitad deja una fila `success = false` en `flyway_schema_history` y se repara a mano (ver `docs/RUNBOOK_BACKUPS.md`). Antes de un deploy con migraciones se corre el backup a mano.
- `GroupClassDaysMigration` (spec 0003) sigue corriendo al arrancar; pasará a ser una migración `V<n>` cuando se confirme que todas las bases ya la aplicaron.
