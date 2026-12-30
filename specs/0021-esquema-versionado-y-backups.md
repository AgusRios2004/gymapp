---
id: 0021
titulo: Esquema de la base versionado con Flyway y backup diario cifrado
estado: aprobada         # draft | propuesta | aprobada | implementada | archivada
autor_humano: Agustín
fecha: 07/12/2026
adrs_relacionados: [ADR-0005]
---

## Objetivo

Que los cambios de esquema que vienen, empezando por agregar `gym_id` a todas las tablas para multi-gimnasio, se puedan aplicar sobre una base con datos reales sin adivinar qué va a hacer Hibernate. Y que, si algo sale mal, haya una copia de ayer desde la cual restaurar.

## Restricciones

Aprobada por el humano el 07/12/2026, junto con sumar `scripts/db/test-*.sh` al `test_glob` de `harness.config.yml`.


- Hoy el esquema lo maneja Hibernate (`ddl-auto=update`). La base de la demo ya existe y no se puede recrear de cero sin perder la demo.
- La base de producción hoy es MySQL compatible. Según el comentario de `docker-compose.yml` es TiDB Cloud, **sin verificar**: ver Notas de handoff. Lo que se elija tiene que andar con MySQL 8 y con TiDB.
- **El repo es público.** Nada de lo que produzca el backup puede quedar legible en GitHub: ni el dump, ni los logs del workflow.
- Todavía no hay hosting pago elegido. El backup no puede depender de un servidor propio.
- Los tests siguen corriendo en H2 sin Docker (ADR-0005: igual en la máquina, en Sandcastle y en CI).

## Comportamiento esperado

### Esquema

1. **Flyway administra el esquema.** Las migraciones viven en `gymapp-back/src/main/resources/db/migration/`. La primera, `V1__esquema_inicial.sql`, es el esquema que hoy genera Hibernate a partir de las entidades.
2. **Hibernate valida, no modifica.** `ddl-auto=validate` en todos los entornos, tests incluidos. Si una entidad pide una columna que ninguna migración crea, el backend no arranca y el error nombra la tabla y la columna.
3. **Base existente.** Sobre una base que ya tiene tablas pero no tiene historial de Flyway (la demo), Flyway la marca como versión 1 sin ejecutar `V1` (`baseline-on-migrate`), y desde ahí aplica `V2` en adelante.
4. **Base vacía.** Ejecuta `V1` y las siguientes, en orden.
5. **`show-sql` apagado por defecto.** Se prende con una variable de entorno si se necesita depurar.

### Backup

6. **Script de backup** (`scripts/db/backup.sh`): vuelca la base entera (estructura y datos) a un archivo comprimido y **cifrado con una clave pública `age`**. Las credenciales de la base y la clave pública salen del entorno. El nombre del archivo lleva la fecha y la hora UTC.
7. **Script de restauración** (`scripts/db/restore.sh`): toma un archivo de backup y la clave privada y lo carga en la base que se le indique. **Se niega a correr** si la base de destino tiene tablas, salvo que se le pase `--force`.
8. **Backup diario automático** con un workflow programado de GitHub Actions: corre el script contra producción con secretos del repo y guarda el archivo cifrado como artefacto con 30 días de retención. Se puede disparar a mano (`workflow_dispatch`).
9. **Si el backup falla, se entera alguien.** Un job fallido manda el mail de GitHub al dueño del repo. No se agrega otro canal.
10. **Runbook** en `docs/RUNBOOK_BACKUPS.md`: cómo generar el par de claves `age` (la privada nunca va al repo ni a GitHub), cómo restaurar paso a paso y cómo probar una restauración.

## Casos de borde

- **Base vacía con `baseline-on-migrate`:** Flyway no hace baseline sobre un esquema vacío, ejecuta `V1`. Es el comportamiento que se busca.
- **Columnas viejas que quedaron en la demo** (Hibernate `update` nunca borra; por ejemplo la `day_of_week` que todavía lee `GroupClassDaysMigration`): `validate` no se queja de columnas de más. Si una es `NOT NULL` sin default y la entidad ya no la escribe, los inserts fallan, pero eso ya pasa hoy y no lo agrega esta spec.
- **Esquema de la demo distinto de `V1`** (una columna con otro tipo, por ejemplo): `validate` lo detecta al arrancar y el deploy falla en vez de corromper datos. El arreglo es una migración `V2` que lo alinee.
- **Una migración falla a mitad de camino:** en MySQL el DDL no es transaccional y queda una fila `success = false` en `flyway_schema_history`; el backend no arranca. Se repara a mano (runbook). Por eso hay que hacer un backup antes de cada deploy con migraciones nuevas: el workflow se puede disparar a mano.
- **Base de producción caída o credenciales vencidas cuando corre el backup:** el job falla, sube un artefacto vacío y llega el mail del punto 9.
- **El repo pasa 60 días sin actividad:** GitHub desactiva los workflows programados de los repos públicos inactivos. Queda en el runbook como algo a revisar; no se resuelve con código.
- **Dump grande:** fuera de alcance hasta que haya un gimnasio real. Hoy son cientos de filas.

## Criterios de aceptación

| ID | Criterio | Test |
|:---|:---|:---|
| AC-0021-01 | El contexto de tests levanta con Flyway activo y `ddl-auto=validate` sobre H2 vacía: las migraciones crean todo lo que piden las entidades. | `FlywaySchemaTest` |
| AC-0021-02 | Si se agrega a una entidad de prueba una columna que ninguna migración crea, el contexto no levanta y el mensaje nombra la tabla y la columna. | `FlywaySchemaTest` |
| AC-0021-03 | Sobre una base con las tablas de `V1` ya creadas y sin `flyway_schema_history`, al arrancar queda una fila de baseline con versión 1, sin errores de "la tabla ya existe". | `FlywaySchemaTest` |
| AC-0021-04 | `src/main/resources/application.properties` no tiene `ddl-auto=update` ni `show-sql=true` como valor por defecto. | `FlywaySchemaTest` |
| AC-0021-05 | En CI, contra una MySQL 8 y un TiDB de servicio con datos cargados por `V1` y un set chico de filas (con acentos, comillas, saltos de línea, `NULL`, bits y fechas), `backup.sh` seguido de `restore.sh` sobre una base vacía deja en cada tabla las mismas columnas y las mismas filas, comparadas una por una. | `scripts/db/test-backup-restore.sh` (CI) |
| AC-0021-06 | El archivo que produce `backup.sh` no se puede leer con `gunzip` ni con `zcat` sin pasar antes por `age -d`: no contiene texto SQL en claro. | `scripts/db/test-backup-restore.sh` (CI) |
| AC-0021-07 | `restore.sh` contra una base que tiene al menos una tabla, sin `--force`, termina con código distinto de 0 y no modifica la base. | `scripts/db/test-backup-restore.sh` (CI) |
| AC-0021-08 | Ni el workflow de backup ni los scripts de `scripts/db/` imprimen el host, el usuario ni la contraseña de la base: no hay `set -x`, ni `echo`/`printf` de esas variables, ni contraseña en la línea de comandos, y los secretos entran solo por `env:`. | `DbBackupSecretsTest` |
| AC-0021-09 | En TiDB, el backup es una foto de un solo instante: un backup pedido en un TSO no contiene los cambios grabados después de ese TSO, y si el GC ya borró esa versión, `backup.sh` falla sin dejar archivo. | `scripts/db/test-backup-restore.sh` (CI) |

## Fuera de alcance

- **Un backup externo a GitHub (S3, Drive, etc.):** hace falta cuando haya hosting pago y un gimnasio real. 30 días de artefactos alcanzan para el piloto.
- **Point-in-time recovery:** es del proveedor de base. Si se contrata, se usa además de esto.
- **Sacar `GroupClassDaysMigration`:** sigue siendo idempotente y la demo puede necesitarlo. Se reemplaza por una migración `V2` en otra spec, cuando se confirme que todas las bases ya la corrieron.
- **Correr `test-backup-restore.sh` dentro de `verify.sh`:** necesita una MySQL o un TiDB; queda en el job de CI. En local se corre a mano con uno descartable.
- **Testcontainers en los tests de Java:** rompería la restricción de correr sin Docker en Sandcastle. La compatibilidad con MySQL real la cubre el job de CI del AC-0021-05.
- **Agregar `gym_id`:** es la spec de multi-gimnasio; esta deja el terreno listo.

## Notas de handoff

- **Qué asumí:** que la base de producción es TiDB Cloud (lo dice `docker-compose.yml`, sin verificar); que `mysqldump` sirve contra TiDB para el tamaño actual (TiDB recomienda Dumpling para volúmenes grandes); que alcanza con 30 días de retención; que tenés que guardar la clave privada `age` en un lugar seguro fuera de la máquina (un gestor de contraseñas).
- **Preguntas abiertas:** ¿dónde está realmente la base de producción de la demo? Se ve en las variables de entorno del servicio en Render. Si no es TiDB, ajustar el flag de SSL del script.
- **Lo más probable que salga mal:** que `V1` generado desde MySQL no corra igual en H2 en modo MySQL (`ENGINE=InnoDB`, collations, tipos `TINYINT(1)`). Va a hacer falta limpiar el SQL a mano hasta que pase en los dos, y esa limpieza es la tarea más incierta de la spec. Lo segundo: que el esquema real de la demo difiera de `V1` en algo que `validate` detecte recién en el deploy. Antes del primer deploy, comparar `mysqldump --no-data` de la demo contra `V1`, y hacer un backup antes de ese deploy.
- **Actualización 30/12/2026:** la base de la demo es TiDB Cloud (confirmado, [ADR-0014](../docs/adr/0014-flyway-reconoce-tidb.md)), y `mysqldump --single-transaction` no anda contra TiDB. En TiDB el backup pasó a hacerse con mydumper en un TSO fijo ([ADR-0015](../docs/adr/0015-backup-consistente-en-tidb.md)). Se ampliaron el AC-0021-05 (TiDB y comparación fila por fila) y se agregó el AC-0021-09 (foto de un solo instante).
