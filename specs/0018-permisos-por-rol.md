---
id: 0018
titulo: Permisos por rol y contraseñas fuera de la API
estado: aprobada
autor_humano: Agustín
fecha: 30/11/2026
adrs_relacionados: []
---

## Objetivo

Que cada rol acceda solo a lo que le corresponde y que ninguna contraseña guardada salga por la API ni sirva para entrar.

## Restricciones

Aprobadas por el usuario el 30/11/2026: solo el ADMIN maneja administradores y profesores, y el alumno solo ve lo suyo.

## Comportamiento esperado

1. `/api/administrators/**` es solo de ADMIN. En `/api/professors/**`, el staff lee y solo ADMIN escribe.
2. Un alumno lee su ficha, rutinas, pagos, productos, asistencias, registros físicos, ejercicios y hábitos. No ve los de otro y no escribe.
3. Los catálogos de clases, espacios y ejercicios se leen con cualquier sesión. El resto es de staff.
4. Sin permiso se responde 403 con `WebApiResponse`.
5. `password` se puede enviar pero nunca se devuelve.
6. El login no acepta el hash guardado como contraseña. Una contraseña vieja en texto plano sigue entrando y se guarda hasheada en ese momento.
7. El front no tiene alta pública de profesores: `/register` lleva al login. Al staff lo da de alta el admin desde Staff.

## Casos de borde

- Contraseña guardada nula: 401, no 500.
- Sesión sin `Person` detrás pidiendo datos de un alumno: 403.

## Criterios de aceptación

| ID | Criterio | Test |
|:---|:---|:---|
| AC-0018-01 | PROFESSOR y alumno reciben 403 en administradores; ADMIN, 200 | `RolePermissionsTest` |
| AC-0018-02 | PROFESSOR lee profesores pero no crea, edita ni da de baja; un alumno no los lee | `RolePermissionsTest` |
| AC-0018-03 | Un alumno lee lo suyo y recibe 403 en lo de otro alumno | `RolePermissionsTest` |
| AC-0018-04 | Un alumno no lista clientes, pagos, reportes ni dashboard, y no escribe | `RolePermissionsTest` |
| AC-0018-05 | Ninguna respuesta de profesores incluye `password` | `RolePermissionsTest` |
| AC-0018-06 | El hash guardado no sirve como contraseña; la real sí | `RolePermissionsTest` |
| AC-0018-07 | Una contraseña en texto plano entra y queda hasheada; una nula responde 401 | `RolePermissionsTest` |
| AC-0018-08 | `/register` no ofrece alta pública de profesores y lleva al login | `App.test.tsx` |

## Fuera de alcance

- Que el alumno cargue sus propios hábitos o ejercicios: se decide aparte.
- Diferencias entre ADMIN y PROFESSOR fuera de administradores y profesores.

## Notas de handoff

Los tests que usaban `@WithMockUser` sin rol pasan a usar ADMIN: no probaban permisos.
