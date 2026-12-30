# Tareas — 0020 — Permisos del profesor y login solo para el personal activo

Spec: [`0020-permisos-del-profesor-y-login-del-personal.md`](./0020-permisos-del-profesor-y-login-del-personal.md)

Se implementa sobre `main` con la 0018 (PR #16) ya mergeada. El tamaño es relativo (S/M), no horas. T1 a T4 son backend (MockMvc + `spring-security-test` sobre H2, como `RolePermissionsTest`); T5 y T6 son frontend (Vitest + Testing Library).

En todas: test rojo primero, con el AC-ID en el nombre.

---

## T1 — Quién puede entrar: login y token

**Toca:** `service/AuthService.java`, `security/CustomUserDetailsService.java`, `src/test/java/.../security/StaffOnlyLoginTest.java` (nuevo)
**Depende de:** ninguna
**Tamaño:** S
**Cubre:** AC-0020-01, 02, 03, 04

- Una sola regla, `puedeEntrar(Person)`: ADMIN, o PROFESSOR con `active = true`. La usan el login (si no puede, la misma `UnauthenticatedException` genérica) y `loadUserByUsername` (si no puede, `User` con `enabled = false`).
- Verificar que el filtro JWT no autentica un `UserDetails` deshabilitado. Si lo autentica, que lo chequee el filtro.

---

## T2 — Reglas nuevas de la matriz

**Toca:** `config/SecurityConfig.java`, `src/test/java/.../security/RolePermissionsTest.java`
**Depende de:** ninguna
**Tamaño:** S
**Cubre:** AC-0020-05, 06

- Las cinco reglas `hasRole("ADMIN")` del punto 3, antes del `anyRequest`. Test parametrizado con `@WithMockUser(roles = ...)`; "no es 403" alcanza para AC-06 (un 404 o un 400 cuentan como "pasó la seguridad").

---

## T3 — Ningún endpoint sin pensar

**Toca:** `src/test/java/.../security/EndpointPermissionsCoverageTest.java` (nuevo)
**Depende de:** T2
**Tamaño:** S
**Cubre:** AC-0020-07

- `RequestMappingHandlerMapping.getHandlerMethods()` contra una tabla en el test (método + patrón → roles). Falla nombrando el endpoint que falta.

---

## T4 — Dashboard sin recaudación para el profesor

**Toca:** el DTO de `/api/dashboard/stats`, `service/DashboardService.java`, `src/test/java/.../service/DashboardRevenueTest.java`
**Depende de:** ninguna
**Tamaño:** S
**Cubre:** AC-0020-08

- `monthlyRevenue` pasa de `double` a `Double`; si quien pide no es admin, no se calcula y queda en `null`.

---

## T5 — Planes e Inventario sin acciones de admin

**Toca:** `gym-frontend/src/pages/MonthlyTypesPage.tsx`, su test, `gym-frontend/src/pages/ProductsPage.tsx`, `gym-frontend/src/pages/ProductsPage.test.tsx`
**Depende de:** ninguna
**Tamaño:** S
**Cubre:** AC-0020-09, 10

- `user?.role === 'ADMIN'` alrededor de las acciones, como `SIdebar.tsx`. Si aparece en más de dos lugares, un helper `isAdmin(user)` en `src/utils/`.

---

## T6 — Dashboard sin plata para el profesor

**Toca:** `gym-frontend/src/pages/DashboardPage.tsx`, `gym-frontend/src/pages/DashboardPage.test.tsx`, `gym-frontend/src/types/index.ts`
**Depende de:** T4
**Tamaño:** S
**Cubre:** AC-0020-11
