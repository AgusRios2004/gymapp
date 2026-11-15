---
id: 0016
titulo: Status de las reglas de negocio, login con 401 y avisos sin alert() nativo
estado: implementada      # draft | propuesta | aprobada | implementada | archivada
autor_humano: Agustín
fecha: 12/11/2026
adrs_relacionados: [ADR-0005]
---

## Objetivo

Tres hallazgos de la QA Sesión 02 tienen la misma raíz: el backend responde con un status que no dice lo que pasó, y el frontend avisa con el `alert()` del navegador.

- **BUG-27:** cuatro reglas de negocio se lanzan como `ResourceNotFoundException` y responden 404, cuando la [spec 0001](./0001-errores-del-backend-legibles.md) (punto 5) pide 409: borrar un ejercicio en uso, borrar un tipo de plan con pagos, borrar una rutina asignada y desactivar un alumno ya desactivado.
- **BUG-28:** una contraseña incorrecta sale como `RuntimeException("Invalid credentials!")`, que el handler convierte en 500. El usuario ve el toast de `LoginPage` y, encima, el `alert()` de "Ups! Ocurrió un error en el servidor".
- **DES-16:** el interceptor de `gym-frontend/src/lib/axios.ts` usa `alert()` nativo para 5xx, 401 y red caída. En el re-test del paso 9.1 se vieron cuatro `alert()` seguidos.

Registrados en la [bitácora de QA](../docs/notes/BITACORA_QA.md) → "Sesión 02". Es lo que falta para que la Capa 1 llegue a la QA Sesión 03 sin pendientes conocidos. Los diálogos `confirm()` (DES-15) van en la [spec 0017](./0017-stock-bajo-selector-de-ejercicios-y-confirmaciones.md).

## Restricciones

- El formato de respuesta no cambia: `WebApiResponse` con `succes`, `message` y `data` (spec 0001).
- **BUG-27 cambia solo el status.** Los cuatro mensajes quedan como los dejó la [spec 0015](./0015-mensajes-del-backend-en-espanol.md), letra por letra.
- Los avisos del frontend van por `react-toastify`, que es lo que ya usa la app (`CLAUDE.md`: no migrar a Sonner). No se agrega una librería.
- Los textos nuevos van en español rioplatense con voseo, como "Error inesperado, intentá de nuevo." de la spec 0001.
- El login no cambia su contrato de éxito: mismo cuerpo de entrada (`email`, `password`) y la misma respuesta 200 con `token` y `role`.
- Tests del backend sobre H2 (`@SpringBootTest` + `MockMvc`), con DNIs y emails únicos por test. Tests del frontend con Vitest y Testing Library, con los servicios mockeados.

## Comportamiento esperado

### A. Reglas de negocio con 409 (BUG-27)

1. Estas cuatro operaciones responden **409** con `succes: false` y el mismo `message` de hoy:

| Operación | `message` |
|:---|:---|
| `DELETE /api/exercises/{id}` de un ejercicio usado en una rutina | `No se puede eliminar el ejercicio porque está en uso en una o más rutinas.` |
| `DELETE /api/monthly-type/{id}` de un tipo de plan con pagos | `No se puede eliminar el tipo de plan porque tiene pagos registrados.` |
| `DELETE /api/routines/{id}` de una rutina asignada a un alumno | `No se puede eliminar la rutina porque está asignada a uno o más alumnos.` |
| `DELETE /api/clients/{id}` de un alumno ya desactivado | `El cliente ya está desactivado` |

2. El recurso inexistente sigue respondiendo 404 en los cuatro endpoints.

### B. Login (BUG-28)

3. `POST /api/auth/login` con una contraseña incorrecta responde **401** con `succes: false` y `message` `Email o contraseña incorrectos.`
4. Con un email que no existe responde lo mismo: 401 y el mismo mensaje. Hoy responde 404 con "User not found with email: …", que le dice a cualquiera qué emails están registrados.
5. Con un cuerpo sin `email` o sin `password` responde lo mismo. Hoy un `password` nulo da 500.
6. Con credenciales correctas responde 200 como hoy.

### C. Avisos del interceptor (DES-16)

7. El interceptor de `lib/axios.ts` no llama nunca a `alert()`. Avisa con un toast de error:

| Situación | Texto del toast |
|:---|:---|
| Respuesta 5xx | `Ocurrió un error en el servidor. Intentá más tarde.` |
| Respuesta 401 en cualquier ruta que no sea el login | `Tu sesión expiró. Iniciá sesión de nuevo.` |
| Sin respuesta (red caída, backend apagado) | `No se pudo conectar con el servidor. Revisá tu conexión.` |

8. Cada uno de esos tres avisos tiene un identificador fijo de toast: si una pantalla dispara cuatro requests y los cuatro fallan, se ve **un** aviso, no cuatro.
9. Un 401 que responde `POST /auth/login` **no** es una sesión expirada: el interceptor no muestra nada y deja que `LoginPage` muestre el mensaje del backend.
10. El error se sigue propagando a quien hizo el request, como hoy, para que cada pantalla muestre su estado de error.

### D. Pantallas

11. `LoginPage`, ante un 401, muestra en un toast el `message` del backend (`Email o contraseña incorrectos.`). Si la respuesta no trae `message`, usa ese mismo texto por defecto.
12. `LoginPage`, ante un error que no es 401 (red caída, 500), no dice que las credenciales son inválidas: de eso ya avisó el interceptor.
13. El botón "Descargar reporte" del Dashboard avisa con un toast de error, no con `alert()`, cuando el PDF no se puede generar o no hay conexión.

## Casos de borde

- **Vacío:** login con cuerpo `{}` → 401 con el mensaje de credenciales, no 500.
- **Duplicado / concurrente:** varias respuestas fallidas a la vez muestran un solo toast por tipo (punto 8). Dos tipos distintos a la vez (un 500 y una red caída) muestran los dos.
- **Contraseña guardada en texto plano:** `AuthService` acepta hoy tanto la contraseña en texto plano como su hash BCrypt. No cambia (fuera de alcance); el test de login correcto usa BCrypt.
- **Mayúsculas en el email:** sin cambios, lo resuelve la base como hoy.
- **Token vencido en una pantalla interna:** 401 → toast de sesión expirada. La sesión guardada no se borra ni se redirige (fuera de alcance).
- **401 del login con la sesión de otro usuario abierta:** no aplica, `/login` no se muestra con sesión.
- **4xx que no es 401** (400, 403, 404, 409): el interceptor no avisa. Lo muestra cada pantalla con el `message` del backend, como hoy.
- **Borrado bloqueado:** después del 409 el recurso sigue existiendo.
- **Servicio externo caído, reinicio a mitad de operación:** el caso "sin respuesta" del punto 7. No hay estado nuevo que pueda quedar a medias.

## Criterios de aceptación

"Mensaje exacto" significa que el test compara el `message` o el texto completo, no un fragmento.

| ID | Criterio | Test |
|:---|:---|:---|
| AC-0016-01 | `DELETE /api/exercises/{id}` de un ejercicio usado en una rutina responde 409, `succes: false` y el mensaje exacto de la tabla A; `GET /api/exercises/{id}` lo sigue devolviendo. |  |
| AC-0016-02 | `DELETE /api/monthly-type/{id}` de un tipo de plan con un pago responde 409 con el mensaje exacto de la tabla A; `GET /api/monthly-type/{id}` lo sigue devolviendo. |  |
| AC-0016-03 | `DELETE /api/routines/{id}` de una rutina asignada a un alumno responde 409 con el mensaje exacto de la tabla A; `GET /api/routines/{id}` la sigue devolviendo. |  |
| AC-0016-04 | `DELETE /api/clients/{id}` de un alumno inactivo responde 409 con `El cliente ya está desactivado`. Con id `999999` responde 404 con `Cliente no encontrado con id: 999999`. |  |
| AC-0016-05 | `POST /api/auth/login` con el email de un administrador real y una contraseña incorrecta responde 401, `succes: false` y el mensaje exacto `Email o contraseña incorrectos.` |  |
| AC-0016-06 | `POST /api/auth/login` con un email que no existe responde 401 con el mismo mensaje exacto, y el cuerpo de la respuesta no contiene el email enviado. |  |
| AC-0016-07 | `POST /api/auth/login` con cuerpo `{}`, y con `email` real y sin `password`, responde 401 con el mismo mensaje exacto. |  |
| AC-0016-08 | `POST /api/auth/login` con el email y la contraseña correctos (guardada con BCrypt) responde 200 con `data.token` no vacío y `data.role` `ADMIN`. |  |
| AC-0016-09 | Una respuesta 500 a un request de `lib/axios` muestra el toast de error con el texto exacto de la tabla C, `window.alert` no se llama y la promesa se rechaza. Cuatro respuestas 500 usan el mismo identificador de toast. |  |
| AC-0016-10 | Una respuesta 401 a `GET /clients` muestra el toast de error `Tu sesión expiró. Iniciá sesión de nuevo.`, sin `window.alert`. |  |
| AC-0016-11 | Una respuesta 401 a `POST /auth/login` no muestra ningún toast desde el interceptor ni llama a `window.alert`, y la promesa se rechaza con el status 401. |  |
| AC-0016-12 | Un request sin respuesta muestra el toast de error `No se pudo conectar con el servidor. Revisá tu conexión.`, sin `window.alert`. |  |
| AC-0016-13 | En `LoginPage`, si el login falla con 401 y `message` "Email o contraseña incorrectos.", se muestra exactamente un toast de error con ese texto. Si el 401 no trae `message`, el toast dice lo mismo. |  |
| AC-0016-14 | En `LoginPage`, si el login falla sin respuesta (red caída), no se muestra ningún toast con la palabra "contraseña" ni "credenciales". |  |
| AC-0016-15 | En el Dashboard, si el reporte responde con error o el `fetch` falla, se muestra un toast de error y `window.alert` no se llama. |  |

## Fuera de alcance

- **Cerrar la sesión y redirigir al login cuando el token vence.** Hoy el 401 solo avisa; el usuario queda en la pantalla con la sesión guardada. Es un cambio de flujo (limpiar `localStorage`, navegar desde fuera de React) que merece su spec.
- **El aviso doble ante un 5xx.** El interceptor avisa y además cada pantalla muestra su toast o su estado de error. Sacar uno de los dos exige revisar pantalla por pantalla cuál maneja el error y cuál no. Con esta spec deja de ser un `alert()` bloqueante y se deduplica entre requests, pero un 500 todavía puede mostrar dos toasts.
- **Contraseñas en texto plano.** `AuthService` compara primero con `equals` contra lo guardado. Es una deuda de seguridad, no un hallazgo de la QA.
- **Los mensajes de `CustomUserDetailsService`** ("User not found with email"): no llegan al usuario, los consume el filtro JWT.
- **Mostrar literal el `message` en los borrados de plan, rutina y producto.** `MonthlyTypesPage` y `EditRoutineModal` muestran un texto fijo cuando el borrado falla, y `ProductsPage` no muestra nada. El 409 de esta spec no cambia eso.
- **Rediseño de `LoginPage`** (usa `blue-500` y el nombre "Functional Kids"): no es de esta spec.
- **`window.confirm`:** spec 0017.

## Notas de handoff

**Qué se asumió:**

- Para el 409 se reutiliza `BusinessRuleException`, que el handler ya mapea a 409 desde la spec 0001. Para el 401 se reutiliza `UnauthenticatedException`, que el handler ya mapea a 401 desde la spec 0002.
- Ninguna pantalla del frontend decide algo según el 404 de esos cuatro endpoints (verificado con `grep`: el único `status === 404` está en `nutritionService`, para el plan de nutrición). Pasar a 409 no cambia lo que ve el usuario.
- "El cliente ya está desactivado" sale de `DELETE /api/clients/{id}`, que el frontend no usa (usa `PATCH /status`, spec 0004). Se corrige igual porque es uno de los cuatro de BUG-27.
- El interceptor distingue el login por la URL del request (`/auth/login`), no por el mensaje.

**Decisiones de aprobación (12/11/2026):**

Agustín pidió el 12/11/2026 terminar el proyecto sin más consultas. La spec pasa a `aprobada` con estas decisiones tomadas por el agente, **a revisar por Agustín**:

1. Email inexistente y contraseña incorrecta responden igual (401, mismo mensaje). Antes el email inexistente daba 404.
2. Texto del login: `Email o contraseña incorrectos.`
3. Los tres avisos del interceptor siguen existiendo, como toast y deduplicados. No se eliminó el aviso de 5xx aunque duplique el de la pantalla.
4. El 401 fuera del login solo avisa: no cierra la sesión ni redirige.
5. Los dos `alert()` del reporte del Dashboard entran acá (la bitácora solo nombraba el interceptor).

**Qué es lo más probable que salga mal:**

- **Los tests de la spec 0015 que no afirmaban el status** (`CatalogNotFoundMessagesTest`, `RoutineErrorMessagesTest`) tienen que seguir en verde: afirman el mensaje, que no cambia.
- **El test `ExceptionMessagesLanguageTest` (AC-0015-13)** excluye `AuthService` por nombre. Con el mensaje nuevo en español la exclusión sobra, pero no se toca: es de otra spec.
- **El aviso doble** del punto anterior puede leerse como "DES-16 a medias" en la QA Sesión 03.
- **Nada de esto se probó en el navegador.** El toast del interceptor se dispara fuera de React; `ToastContainer` está montado en `main.tsx`, así que debería verse en cualquier ruta, login incluido.
