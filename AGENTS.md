# AGENTS.md

GymApp: sistema de gestión de gimnasio (admin, entrenador, alumno). Monorepo con backend en
`gymapp-back/` (Java 21, Spring Boot 3.5, JPA, MySQL 8, Spring Security + JWT, Maven) y frontend en
`gym-frontend/` (React 19, TypeScript, Vite, Tailwind 3, React Router, RHF + Zod, TanStack Query).

Las reglas generales están en [`.harness/REGLAS.md`](./.harness/REGLAS.md): leelas antes de
trabajar. Acá va solo lo propio de este proyecto. `CLAUDE.md` y `GEMINI.md` solo importan estos dos
archivos: las reglas se editan acá, no ahí.

## Comandos

Salen de `harness.config.yml`: esa es la fuente. La compuerta es `bash .harness/scripts/verify.sh`
(con `--file RUTA`, solo el lint de un archivo). Sandcastle: `npm run sandcastle`; su imagen se
reconstruye con `npm run sandcastle:image` cuando cambian `pom.xml` o `package-lock.json`.

## Límites duros

- La app es 100% light mode: no se reintroduce dark mode ni amber como marca. Marca `emerald-600`,
  fondo blanco, texto `slate-900`, bordes `slate-200` (ADR-0001, ADR-0002; `docs/DESIGN_SYSTEM.md`).
  Un doc que mencione `bg-slate-950`, `bg-zinc-900`, `bg-gray-900` o "prohibido bg-white" como regla
  activa es viejo: ignoralo y avisá para corregirlo (`docs/SITEMAP.md`, "Documentación histórica").
- No editar `.sandcastle/.env` ni `harness.config.yml` para que algo pase. Las claves no se leen.
- A Gemini (`worker.py`, Antigravity) puede ir código, nunca datos reales: ni dumps ni backups de la
  base, ni el `.env`. Regla del dueño.
- No se avanza a la Capa 2 hasta que la Capa 1 pase la QA sin bugs críticos (`docs/prd/PRD_REFACTOR.md`).

## Reglas de arquitectura

Repetidas de `docs/prd/PRD_REFACTOR.md`; ante la duda, gana el original.

- Errores: el backend siempre devuelve un `message` descriptivo y el frontend lo muestra literal en un toast.
- Selects con más de 10 opciones: el componente `SearchableSelect`.
- El profesor logueado se auto-asigna en pagos y asistencias; solo ADMIN puede sobreescribirlo.
- DNI obligatorio en el cliente, validado en front y back.
- Backend: `gymapp-back/GEMINI.md` (capas, DTOs, `WebApiResponse`, `GlobalExceptionHandler`).
- Frontend: `gym-frontend/GEMINI.md` (carpetas, TypeScript estricto, RHF + Zod, servicios en `src/services/`).
- UI: `EmptyState`/`Skeleton` para loading, vacío y error; ninguna vista queda en blanco.

**Skills de terceros:** `.claude/skills/` tiene linkeadas las de diseño y animación de Emil Kowalski
(origen en `commons/skills/terceros/emilkowalski/ORIGEN.md`). Son criterio general: si chocan con
`docs/DESIGN_SYSTEM.md` o con este archivo, gana el proyecto. Los toasts siguen en `react-toastify`
(no migrar a Sonner), los bordes `slate-200` se mantienen y no hay dark mode.

## Antes de escribir código

1. Leé `docs/SITEMAP.md` para saber si ya existe un doc sobre lo que vas a tocar.
2. Si es un bug o tarea del sprint activo, buscá su ID en el doc del sprint (`docs/sprints/`): puede
   depender de otras. Los bugs abiertos de la QA están en `docs/notes/BITACORA_QA.md`.
3. El trabajo autónomo toma specs `aprobada` de `specs/` (convención en `specs/README.md`), no
   tareas sueltas del sprint.
4. Si dudás por qué algo se decidió así, revisá `docs/adr/` antes de asumir que es un error.

## Al terminar

- Actualizá el estado de la tarea (⬜/🔵/✅/🔴) en el doc de sprint que corresponda.
- Un doc nuevo se suma a `docs/SITEMAP.md`: es el índice único, no quedan docs huérfanos.
- Una decisión de arquitectura que alguien podría volver a preguntar va como ADR en `docs/adr/`
  (formato en `docs/adr/README.md`): no alcanza con mencionarla en el sprint.

## Dónde buscar

| Necesitás saber | Leé |
|:---|:---|
| Índice de toda la documentación | `docs/SITEMAP.md` |
| En qué capa y sprint estamos, y en qué orden se construye | `docs/ROADMAP.md`, `docs/sprints/` |
| Por qué se decidió X | `docs/adr/` (el harness y sandcastle: ADR-0005) |
| Qué entra en el alcance | `docs/prd/` |
| Cómo se ve la UI | `docs/DESIGN_SYSTEM.md` |
| Qué se está construyendo ahora | `specs/` |

No copiar el contenido de esos documentos acá. Se leen cuando hacen falta.
