# ADR — Architecture Decision Records

Acá se guarda **por qué** se tomó una decisión que podría volver a discutirse — no el backlog (eso va en `prd/`), no el día a día (eso va en `sprints/` o `notes/`).

## Regla de oro

Un ADR se escribe una vez y **no se edita** cuando la decisión queda obsoleta — se agrega uno nuevo que la reemplaza y se linkean entre sí. Esto es intencional: queremos poder reconstruir la historia de por qué se hizo algo, no solo el estado actual (para eso ya está el código y `DESIGN_SYSTEM.md`).

## Cuándo escribir uno

Cuando alguien podría preguntar "¿por qué está hecho así?" dentro de 3 meses y la respuesta no sea obvia mirando el código. Ejemplos: elegir una librería, una estructura de datos no trivial, un color de marca, una convención que afecta a todo el equipo.

No hace falta un ADR para: un bug fix, una tarea de sprint, un ajuste visual menor.

## Nomenclatura

```
NNNN-titulo-corto-en-minusculas.md
```

Numeración secuencial, nunca se reutiliza ni se reordena.

## Formato

```markdown
# NNNN — Título

**Fecha:** DD/MM/YYYY
**Estado:** Activa | Reemplazada por ADR-NNNN

## Contexto
¿Qué problema o pregunta motivó esto?

## Decisión
Qué se decidió, en una o dos frases.

## Alternativas consideradas
Qué otras opciones había y por qué no se eligieron (si las hubo).

## Consecuencias
Qué implica esta decisión hacia adelante.
```

## Índice

| ADR | Título | Estado |
|:---:|:---|:---|
| [0001](./0001-color-de-marca-emerald.md) | Color de marca: emerald, no amber | Activa |
| [0002](./0002-tema-visual-light-mode.md) | Tema visual único: light mode | Activa |
| [0003](./0003-clases-multidia-elementcollection.md) | Clases con múltiples días: `@ElementCollection` | Activa |
| [0004](./0004-capacidad-de-planificacion.md) | Capacidad de planificación: ~12,5 hs/semana, no días hábiles | Activa |
| [0005](./0005-harness-commons-y-sandcastle-spec-driven.md) | Harness de commons y Sandcastle `spec-driven` en vez del loop propio | Activa |
| [0006](./0006-partir-sprint-1-diseno-a-sprint-2.md) | Partir el Sprint 1: el diseño pasa a un Sprint 2 | Activa |
| [0007](./0007-gate-interactivo-en-main-sin-spec-coverage.md) | Compuerta interactiva en `main` sin `spec_coverage` | Activa |
| [0008](./0008-paleta-categorica-tipo-entrenamiento.md) | Paleta categórica por tipo de entrenamiento, no por día | Activa |
| [0009](./0009-estandar-mobile.md) | Estándar mobile: breakpoints, touch targets ≥44px, sin scroll horizontal de página | Activa |
| [0011](./0011-reloj-inyectado-zona-del-negocio.md) | "Hoy" en el backend sale de un `Clock` inyectado con la zona del negocio, no de la zona de la JVM | Activa |
| [0012](./0012-espacios-y-choques-de-clases.md) | Espacios como entidad administrable y reglas de choque de clases | Activa |
| [0013](./0013-flyway-dueno-del-esquema.md) | Flyway es el dueño del esquema; Hibernate solo valida | Activa |
| [0014](./0014-flyway-reconoce-tidb.md) | Flyway reconoce TiDB con un plugin propio y las migraciones se prueban contra TiDB en CI | Activa |
| [0015](./0015-backup-consistente-en-tidb.md) | El backup de TiDB se hace con mydumper en un TSO fijo; el de MySQL sigue con mysqldump | Activa |
