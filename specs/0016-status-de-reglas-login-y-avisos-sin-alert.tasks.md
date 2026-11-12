# Tareas — 0016 — Status de las reglas de negocio, login con 401 y avisos sin alert() nativo

Spec: [`0016-status-de-reglas-login-y-avisos-sin-alert.md`](./0016-status-de-reglas-login-y-avisos-sin-alert.md)

El tamaño es relativo (S/M), no horas. T1 y T2 son backend (`@SpringBootTest` + `MockMvc` sobre H2); T3 y T4, frontend (Vitest). T1 y T2 son independientes. T4 depende de T2 solo por el texto del mensaje.

En todas: test rojo primero, con el AC-ID en el nombre.

---

## T1 — Las cuatro reglas de negocio responden 409

**Toca:** `service/ExerciseService.java`, `service/MonthlyTypeService.java`, `service/RoutineService.java`, `service/ClientService.java`, `src/test/java/.../controller/BusinessRulesConflictStatusTest.java` (nuevo), comentario en `CatalogNotFoundMessagesTest.java` y `RoutineErrorMessagesTest.java`
**Depende de:** ninguna
**Tamaño:** S
**Cubre:** AC-0016-01, 02, 03, 04

- Cambia el tipo de la excepción a `BusinessRuleException` en los cuatro `throw`. El texto no se toca.
- Los fixtures salen de los tests de la spec 0015 (ejercicio dentro de una rutina, plan con un pago, rutina asignada).
- AC-04: además del 409, el id `999999` sigue en 404.
- Los tests de la 0015 decían "el status no se afirma (BUG-27)": se actualiza ese comentario, no las aserciones.

---

## T2 — Login: 401 con mensaje en español

**Toca:** `service/AuthService.java`, `src/test/java/.../controller/AuthLoginTest.java` (nuevo)
**Depende de:** ninguna
**Tamaño:** S
**Cubre:** AC-0016-05, 06, 07, 08

- `UnauthenticatedException("Email o contraseña incorrectos.")` para email inexistente, contraseña incorrecta y campos nulos.
- El test guarda un `Administrator` con la contraseña en BCrypt (`PasswordEncoder` del contexto) y un email único.
- `/api/auth/**` es público: los requests del test van sin usuario.

---

## T3 — El interceptor avisa con toast

**Toca:** `gym-frontend/src/lib/axios.ts`, `gym-frontend/src/lib/axios.test.ts` (nuevo)
**Depende de:** ninguna
**Tamaño:** S
**Cubre:** AC-0016-09, 10, 11, 12

- `toast.error(texto, { toastId })` con un id fijo por tipo de aviso.
- El test usa un `adapter` de axios propio para simular 500, 401 y la falta de respuesta, con `react-toastify` mockeado y un spy sobre `window.alert`.
- El login se reconoce por la URL del request (`/auth/login`).

---

## T4 — LoginPage y reporte del Dashboard

**Toca:** `gym-frontend/src/pages/LoginPage.tsx`, `gym-frontend/src/pages/LoginPage.test.tsx` (nuevo), `gym-frontend/src/pages/DashboardPage.tsx`, `gym-frontend/src/pages/DashboardPage.test.tsx`, `specs/0016-…md` (columna Test y estado)
**Depende de:** T2 (texto), T3
**Tamaño:** S
**Cubre:** AC-0016-13, 14, 15

- `LoginPage`: 401 → `message` del backend o el texto por defecto; sin respuesta o 5xx → nada (avisa el interceptor); otro 4xx → "No se pudo iniciar sesión."
- Dashboard: los dos `alert()` de `handleDownloadReport` pasan a `toast.error`.
- Al cerrar: suite del front y del back en verde, spec a `implementada`.
