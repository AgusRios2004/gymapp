# 🗺️ SITEMAP — Índice General de Documentación GymApp

> Punto de entrada único para toda la documentación del proyecto.
> **Última actualización:** 07/10/2026 (Sprint 1 cerrado, Sprint 2 activo)

---

## 📌 Estado actual del proyecto

| Capa | Estado | Descripción |
|:---|:---:|:---|
| **Capa 1 — Admin** | 🟡 En refactor | Sin bugs críticos abiertos; quedan bugs de experiencia y diseño para la QA Sesión 03. Sprint 1 cerrado (07/09 → 04/10), Sprint 2 en curso (05/10 → 18/10) cierra la capa. |
| **Capa 2 — Entrenador** | ⬜ Pendiente | Arranca cuando Capa 1 pase QA sin bugs críticos. Incluirá LLM. |
| **Capa 3 — Alumno** | ⬜ Pendiente | Después de Capa 2. |

**Stack:** Java 21 · Spring Boot 3.5.0 · JPA/Hibernate · MySQL 8 · JWT · React 19 · TypeScript 5.9 · Vite · TailwindCSS · TanStack Query

**Tema visual vigente:** 100% light/white, marca emerald ("Vitality Green") — ver [`DESIGN_SYSTEM.md`](./DESIGN_SYSTEM.md).

**Para dónde va cada tipo de información:**

| Pregunta | Documento |
|:---|:---|
| ¿Qué viene en los próximos meses? | [`ROADMAP.md`](./ROADMAP.md) |
| ¿Por qué se decidió X? | [`adr/`](./adr/) |
| ¿Qué hay que construir en esta capa? | [`prd/`](./prd/) |
| ¿Qué toca en las próximas semanas? | [`sprints/`](./sprints/) |
| ¿Qué se probó y qué bugs salieron? | [`notes/`](./notes/) |
| ¿Cómo se ve la UI? | [`DESIGN_SYSTEM.md`](./DESIGN_SYSTEM.md) |
| ¿Cómo se hace o se restaura un backup? ¿Cómo se deploya una migración? | [`RUNBOOK_BACKUPS.md`](./RUNBOOK_BACKUPS.md) |
| ¿Cómo se maneja la demo o se arranca una base nueva? | [`RUNBOOK_DEMO.md`](./RUNBOOK_DEMO.md) |

---

## 📂 Estructura de `docs/`

```
docs/
├── SITEMAP.md              ← este archivo — índice de todo
├── ROADMAP.md               ← vista de meses/capas, para planificar próximas semanas
├── DESIGN_SYSTEM.md         ← tokens de diseño vigentes (light mode, marca emerald)
├── RUNBOOK_DEMO.md          ← datos de prueba, demo pública y primer admin de una base nueva
├── RUNBOOK_BACKUPS.md       ← backup diario cifrado, restauración y deploy de migraciones
├── adr/                     ← decisiones de arquitectura, una por archivo, no se editan
│   ├── README.md            ← formato y convención de numeración
│   ├── 0001-color-de-marca-emerald.md
│   ├── 0002-tema-visual-light-mode.md
│   ├── 0003-clases-multidia-elementcollection.md
│   ├── 0004-capacidad-de-planificacion.md
│   ├── 0005-harness-commons-y-sandcastle-spec-driven.md
│   ├── 0006-partir-sprint-1-diseno-a-sprint-2.md
│   ├── 0007-gate-interactivo-en-main-sin-spec-coverage.md
│   ├── 0008-paleta-categorica-tipo-entrenamiento.md
│   ├── 0009-estandar-mobile.md
│   ├── 0010-capa2-revision-humana-obligatoria.md
│   ├── 0011-reloj-inyectado-zona-del-negocio.md
│   ├── 0012-espacios-y-choques-de-clases.md
│   ├── 0013-flyway-dueno-del-esquema.md
│   ├── 0014-flyway-reconoce-tidb.md
│   └── 0015-backup-consistente-en-tidb.md
├── notes/                  ← notas internas, bitácoras, QA logs
│   ├── BITACORA_QA.md
│   └── QA_SESION_02.md
├── prd/                    ← product requirements documents (uno por capa)
│   ├── PRD_REFACTOR.md
│   └── PRD_ENTRENADOR.md
├── sprints/                ← planificación de sprints
│   ├── README.md           ← convención de nomenclatura
│   ├── 06-09-2026-sprint-1-refactor-core-admin.md
│   ├── 05-10-2026-sprint-2-diseno-light-mode.md
│   └── 16-09-2026-sprint-3-mobile-frontend.md
└── archive/                ← docs históricos, ya no reflejan el estado actual
    ├── GEMINI.md
    ├── INFORME_CUMPLIMIENTO_HOJA_DE_RUTA.md
    ├── 2026-29-07-be-perfil-objetivo-entrenamiento.md
    ├── 2026-29-07-fe-perfil-objetivo-entrenamiento.md
    └── 2026-29-07-be-fe-testing-e2e-suite.md
```

---

## 📓 notes/ — Notas internas

> Todo lo que no es un diseño de solución ni un PRD: registros de QA, decisiones del día, observaciones.

| Archivo | Descripción |
|:---|:---|
| [`notes/BITACORA_QA.md`](./notes/BITACORA_QA.md) | Sesiones de QA manual. Bugs encontrados, estados y decisiones tomadas. Sesión 01 (05/09/2026): 7 bugs críticos · 7 bugs de experiencia · 13 issues de diseño. Sin pendientes abiertos: QA-0007 cerrado el 28/09; DES-14 y BUG-18 a BUG-21, el 26/09. |
| [`notes/QA_SESION_02.md`](./notes/QA_SESION_02.md) | Checklist de la QA Sesión 02 (03/10/2026): vuelve a probar los bugs de la Sesión 01 y las specs 0001 a 0010, con los usuarios de prueba y el criterio de cierre del Sprint 1 (cero bugs críticos). |

---

## 📋 prd/ — Product Requirements

> Definición de qué se construye, por qué, y los criterios de aceptación.

| Archivo | Descripción |
|:---|:---|
| [`prd/PRD_REFACTOR.md`](./prd/PRD_REFACTOR.md) | Backlog priorizado del refactor core admin. Reglas de arquitectura, decisiones técnicas y criterios de aceptación por capa. Fuente de verdad de las reglas globales (light mode, errores descriptivos, etc). |
| [`prd/PRD_ENTRENADOR.md`](./prd/PRD_ENTRENADOR.md) | Borrador de la Capa 2 (rutinas inteligentes + LLM). Sin sprint calendario — se escribe adelantado para no perder la planificación. Alcance MVP, fases del backlog y el gap técnico (`RoutineExercise` sin peso persistido) que hay que cerrar antes de generar sugerencias de progresión. |

---

## 📅 sprints/ — Sprint Planning

> **Nomenclatura:** `DD-MM-YYYY-sprint-N-descripcion-corta.md`
> Convenciones completas en [`sprints/README.md`](./sprints/README.md)

| Sprint | Período | Objetivo | Estado |
|:---:|:---|:---|:---:|
| [Sprint 1](./sprints/06-09-2026-sprint-1-refactor-core-admin.md) | 07/09 → 04/10/2026 | Refactor core admin — Fase 0 (pipeline de agentes) + bugs críticos + UX base | ✅ Cerrado (04/10/2026) |
| [Sprint 2](./sprints/05-10-2026-sprint-2-diseno-light-mode.md) | 05/10 → 18/10/2026 | Diseño light mode + UX restante — cierra Capa 1 | ✅ Todas las tareas cerradas, falta QA Sesión 03 (17/10) |
| [Sprint 3](./sprints/16-09-2026-sprint-3-mobile-frontend.md) | 16/09/2026 (adelantado, sin fecha fija) | Pasada completa de mobile + frontend contra [ADR-0009](./adr/0009-estandar-mobile.md) | 🔵 En curso |

> El nombre del archivo conserva la fecha `06-09-2026` (día en que se escribió el sprint). El período real arranca el 07/09 — ver la tabla de fechas dentro del documento.
>
> **Capacidad del proyecto:** ~2 hs/día entre semana, ~4 hs los findes. Toda fecha de sprint se calcula sobre ~12,5 hs/semana efectivas — detalle en [`ROADMAP.md`](./ROADMAP.md), el porqué en [ADR-0004](./adr/0004-capacidad-de-planificacion.md).

---

## ⚙️ Reglas de desarrollo (vigentes)

| Documento | Descripción |
|:---|:---|
| [`../CLAUDE.md`](../CLAUDE.md) | Entry point para agentes de Claude — stack, capa actual, reglas activas. |
| [`../GEMINI.md`](../GEMINI.md) | Mismo contenido que `CLAUDE.md`, para Gemini CLI / Antigravity. |
| [`../gymapp-back/GEMINI.md`](../gymapp-back/GEMINI.md) | Backend: Java 21, Spring Boot, JPA, JWT, DTOs, GlobalExceptionHandler. |
| [`../gym-frontend/GEMINI.md`](../gym-frontend/GEMINI.md) | Frontend: React 19, TypeScript, TailwindCSS, TanStack Query, Zod. |
| [`DESIGN_SYSTEM.md`](./DESIGN_SYSTEM.md) | Tokens de color, componentes UI. Modo: 100% light/white. |
| [`../AGENTS.md`](../AGENTS.md) | Contexto del harness: cómo correr la compuerta, límites duros, dónde buscar. Lo leen los agentes de Sandcastle. |
| [`../harness.config.yml`](../harness.config.yml) | Comandos de install/lint/typecheck/test que usan hooks, CI y Sandcastle. |
| [`../specs/README.md`](../specs/README.md) | Convención de specs, estados y AC-IDs. |
| [`../.agents/skills/gym-theme-guardian/SKILL.md`](../.agents/skills/gym-theme-guardian/SKILL.md) | Skill que carga un agente de IDE/Antigravity automáticamente al maquetar UI — debe decir lo mismo que `DESIGN_SYSTEM.md`. |

---

## 📚 archive/ — Documentación histórica

> Ya no refleja el estado actual del proyecto. Se conserva como referencia de decisiones pasadas, no como fuente de verdad. **No seguir estas reglas si contradicen los documentos vigentes de arriba.**
>
> **Estos 5 archivos viven únicamente en `archive/`.** Hasta el 06/09/2026 existía una copia idéntica de cada uno en `docs/` raíz (el commit `894de10` los copió en vez de moverlos), y `docs/GEMINI.md` — que describe el tema "Industrial Dark" con amber — parecía vigente. Si volvés a ver alguno fuera de `archive/`, es un duplicado: borralo.

| Archivo | Por qué quedó obsoleto |
|:---|:---|
| [`archive/GEMINI.md`](./archive/GEMINI.md) | Visión general y stack de julio 2026. Describía tema "Industrial Dark" (reemplazado por light mode el 05/09) y un roadmap de nutrición/hidratación que no es el sprint actual. |
| [`archive/INFORME_CUMPLIMIENTO_HOJA_DE_RUTA.md`](./archive/INFORME_CUMPLIMIENTO_HOJA_DE_RUTA.md) | Auditoría de cumplimiento de julio 2026 (35% global) sobre una hoja de ruta de nutrición/hidratación que no es la prioridad actual (ahora es el refactor de Capa 1 Admin). |
| [`archive/2026-29-07-be-perfil-objetivo-entrenamiento.md`](./archive/2026-29-07-be-perfil-objetivo-entrenamiento.md) | Plan BE Fase 1 — completado ✅, ya ejecutado. |
| [`archive/2026-29-07-fe-perfil-objetivo-entrenamiento.md`](./archive/2026-29-07-fe-perfil-objetivo-entrenamiento.md) | Plan FE Fase 1 — completado ✅, ya ejecutado. |
| [`archive/2026-29-07-be-fe-testing-e2e-suite.md`](./archive/2026-29-07-be-fe-testing-e2e-suite.md) | Suite E2E de julio — 100% PASS ✅, snapshot de un momento anterior del código. |

---

## 📂 Estructura completa del repositorio

```
gymapp/
├── CLAUDE.md                          ← entry point para agentes Claude
├── GEMINI.md                          ← entry point para Gemini/Antigravity (mismo contenido)
├── docker-compose.yml
├── docs/
│   ├── SITEMAP.md                     ← índice
│   ├── ROADMAP.md                     ← vista de meses/capas
│   ├── DESIGN_SYSTEM.md
│   ├── adr/
│   │   ├── README.md
│   │   ├── 0001-color-de-marca-emerald.md
│   │   ├── 0002-tema-visual-light-mode.md
│   │   ├── 0003-clases-multidia-elementcollection.md
│   │   ├── 0004-capacidad-de-planificacion.md
│   │   ├── 0005-harness-commons-y-sandcastle-spec-driven.md
│   │   ├── 0006-partir-sprint-1-diseno-a-sprint-2.md
│   │   ├── 0007-gate-interactivo-en-main-sin-spec-coverage.md
│   │   ├── 0008-paleta-categorica-tipo-entrenamiento.md
│   │   ├── 0009-estandar-mobile.md
│   │   ├── 0010-capa2-revision-humana-obligatoria.md
│   │   ├── 0011-reloj-inyectado-zona-del-negocio.md
│   │   ├── 0012-espacios-y-choques-de-clases.md
│   │   ├── 0013-flyway-dueno-del-esquema.md
│   │   ├── 0014-flyway-reconoce-tidb.md
│   │   └── 0015-backup-consistente-en-tidb.md
│   ├── notes/
│   │   ├── BITACORA_QA.md
│   │   └── QA_SESION_02.md
│   ├── prd/
│   │   ├── PRD_REFACTOR.md
│   │   └── PRD_ENTRENADOR.md
│   ├── sprints/
│   │   ├── README.md
│   │   ├── 06-09-2026-sprint-1-refactor-core-admin.md
│   │   ├── 05-10-2026-sprint-2-diseno-light-mode.md
│   │   └── 16-09-2026-sprint-3-mobile-frontend.md
│   └── archive/                       ← docs históricos, no vigentes
│       ├── GEMINI.md
│       ├── INFORME_CUMPLIMIENTO_HOJA_DE_RUTA.md
│       ├── 2026-29-07-be-perfil-objetivo-entrenamiento.md
│       ├── 2026-29-07-fe-perfil-objetivo-entrenamiento.md
│       └── 2026-29-07-be-fe-testing-e2e-suite.md
├── AGENTS.md                          ← contexto para agentes del harness (comandos, límites, router)
├── harness.config.yml                 ← único archivo propio del harness de commons (ADR-0005)
├── specs/                             ← specs con AC-IDs que consume Sandcastle
├── .harness/scripts/                  ← compuerta vendoreada desde commons (verify.sh)
├── .sandcastle/                       ← rol spec-driven de commons + Dockerfile Java/Node
├── .claude/                           ← hooks del harness; skills linkeadas a commons
├── .agents/
│   └── skills/gym-theme-guardian/SKILL.md   ← reglas de tema para agentes de IDE
├── gymapp-back/                       ← Spring Boot (Java 21)
│   ├── GEMINI.md
│   └── src/main/java/com/aplicacionGym/gymapp/
│       ├── config/       # SecurityConfig, DataLoader, HeavyDataLoader
│       ├── controller/   # 12 controllers REST
│       ├── dto/          # request/ y response/ DTOs
│       ├── entity/       # 18 entidades JPA + enums/
│       ├── exception/    # GlobalExceptionHandler + excepciones custom
│       ├── mapper/       # Mappers Entity ↔ DTO
│       ├── repository/   # Interfaces Spring Data JPA
│       ├── security/     # JWT + CustomUserDetailsService
│       └── service/      # 14 services con @Transactional
└── gym-frontend/                      ← React 19 + TypeScript
    ├── GEMINI.md
    └── src/
        ├── components/   # ui/ (Button, Card, Input, EmptyState, Skeleton...), auth/, clients/, routines/, physical/
        ├── context/      # AuthContext
        ├── hooks/
        ├── layouts/      # MainLayout
        ├── pages/        # 14 páginas
        ├── services/     # 17 servicios Axios
        └── types/        # TypeScript interfaces
```
