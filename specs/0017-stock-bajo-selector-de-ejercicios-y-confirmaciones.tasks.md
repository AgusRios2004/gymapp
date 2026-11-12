# Tareas — 0017 — Umbral único de stock bajo, selector de ejercicios con buscador y confirmaciones con el modal del design system

Spec: [`0017-stock-bajo-selector-de-ejercicios-y-confirmaciones.md`](./0017-stock-bajo-selector-de-ejercicios-y-confirmaciones.md)

El tamaño es relativo (S/M), no horas. T1 toca backend y frontend; el resto es frontend (Vitest + Testing Library con los servicios mockeados). T7 va al final: su test queda rojo hasta que no quede ningún `confirm` (T5, T6) ni `alert` (spec 0016).

En todas: test rojo primero, con el AC-ID en el nombre.

---

## T1 — Stock bajo: `<= 5` en el KPI y en el Inventario

**Toca:** `repository/ProductRepository.java`, `service/DashboardService.java`, `src/test/java/.../service/DashboardLowStockTest.java` (nuevo), `gym-frontend/src/constants/stock.ts` (nuevo), `gym-frontend/src/pages/ProductsPage.tsx`, `gym-frontend/src/pages/ProductsPage.test.tsx`, `gym-frontend/src/pages/DashboardPage.tsx`, `gym-frontend/src/pages/DashboardPage.test.tsx`
**Depende de:** ninguna
**Tamaño:** S
**Cubre:** AC-0017-01, 02, 03

- Back: `countByStockLessThanEqual` con una constante `LOW_STOCK_THRESHOLD = 5` en `DashboardService`. Test con `@DataJpaTest`, como `DashboardRevenueTest`.
- Front: `LOW_STOCK_THRESHOLD` en `constants/stock.ts`; el Inventario la usa y el ícono lleva `aria-label="Stock bajo"`; la descripción del KPI se arma con la constante.

---

## T2 — `SearchableSelect` con grupos

**Toca:** `gym-frontend/src/components/ui/SearchableSelect.tsx`, `gym-frontend/src/components/ui/SearchableSelect.test.tsx`
**Depende de:** ninguna
**Tamaño:** S
**Cubre:** AC-0017-04, 05

- Prop opcional `getGroup`. Sin ella, el componente se comporta igual que hoy (tests de la spec 0005 sin tocar).
- Encabezado: `<li role="presentation">`, sin `id` de opción. El resaltado y el teclado siguen indexando solo opciones.
- El scroll al resaltado busca la opción por `id`, no por posición entre los hijos de la lista.

---

## T3 — "Nueva rutina" con el buscador

**Toca:** `gym-frontend/src/utils/exercises.ts` (nuevo), `gym-frontend/src/components/routines/CreateRoutineModal.tsx`, `gym-frontend/src/components/routines/CreateRoutineModal.test.tsx` (nuevo)
**Depende de:** T2
**Tamaño:** M
**Cubre:** AC-0017-06, 07

- `utils/exercises.ts`: `sortByMuscleGroup` (orden de `MUSCLE_GROUPS`, el resto al final) y `matchesExercise` (nombre o grupo, con `normalizeSearch`).
- El valor del buscador es el ejercicio cuyo `id` coincide con `exerciseId` de la fila; al limpiar, `exerciseId` queda `undefined`.

---

## T4 — "Editar rutina" con el buscador

**Toca:** `gym-frontend/src/components/routines/EditRoutineModal.tsx`, `gym-frontend/src/components/routines/EditRoutineModal.test.tsx` (nuevo)
**Depende de:** T3
**Tamaño:** M
**Cubre:** AC-0017-08

- `Controller` de React Hook Form en vez de `register` sobre el `<select>`.
- Una fila nueva arranca sin ejercicio (`undefined`), no con `0`.

---

## T5 — Confirmaciones de Alumnos y Tienda (DES-15)

**Toca:** `gym-frontend/src/pages/ClientsPage.tsx`, `gym-frontend/src/pages/ClientsPage.test.tsx`, `gym-frontend/src/pages/ProductsPage.tsx`, `gym-frontend/src/pages/ProductsPage.test.tsx`
**Depende de:** T1 (las dos tocan `ProductsPage`)
**Tamaño:** M
**Cubre:** AC-0017-09, 10

- Estado "pendiente de confirmar" (el alumno o el producto) y un `ConfirmModal` por pantalla.
- Los tests de `AC-0004-08` y `AC-0004-13` dejan de espiar `window.confirm` y manejan el diálogo.

---

## T6 — El resto de las confirmaciones

**Toca:** `gym-frontend/src/pages/MonthlyTypesPage.tsx` y su test, `gym-frontend/src/pages/StaffPage.tsx`, `gym-frontend/src/pages/StaffPage.test.tsx` (nuevo), `gym-frontend/src/components/routines/EditRoutineModal.tsx` y su test, `gym-frontend/src/components/clients/ClientModal.tsx` y su test
**Depende de:** T4 (las dos tocan `EditRoutineModal`)
**Tamaño:** M
**Cubre:** AC-0017-11, 12, 13, 14

- En `ClientModal`, el `ConfirmModal` va fuera del `div` de fondo clickeable (ver notas de handoff).

---

## T7 — Regla de lint contra los diálogos nativos

**Toca:** `gym-frontend/eslint.config.js`, `gym-frontend/src/utils/dialogs.lint.test.ts` (nuevo), `specs/0017-…md` (columna Test y estado), `docs/notes/BITACORA_QA.md`, `docs/sprints/05-10-2026-sprint-2-diseno-light-mode.md`
**Depende de:** T5, T6 y la spec 0016 (T3, T4)
**Tamaño:** S
**Cubre:** AC-0017-15

- `'no-alert': 'error'`. Mismo enfoque que el test de `AC-0009-13`.
- Al cerrar: suites en verde, las dos specs a `implementada`, y BUG-23, BUG-24, BUG-27, BUG-28, DES-15 y DES-16 a ✅ en la bitácora y en la tabla del sprint.
