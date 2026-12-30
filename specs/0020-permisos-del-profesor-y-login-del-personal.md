---
id: 0020
titulo: Permisos del profesor y login solo para el personal activo
estado: propuesta        # draft | propuesta | aprobada | implementada | archivada
autor_humano: Agustín
fecha: 07/12/2026
adrs_relacionados: []
---

## Objetivo

Completar la spec 0018 (permisos por rol, PR #16) con lo que falta para darle el sistema a un gimnasio real. Por un lado, que el profesor opere sin poder tocar precios, personal, espacios ni ver la recaudación. Por otro, que solo pueda entrar el personal activo.

## Restricciones

Decididas por el humano el 07/12/2026:

- **El profesor es operativo.** Puede: alumnos (alta, edición y activar/desactivar), asistencia, cobrar cuotas, vender productos, rutinas, ejercicios, clases, ficha física, nutrición y hábitos. **Solo el ADMIN:** personal (ya en la 0018), espacios, planes y precios (`monthly-type`), alta, edición y baja de productos, reportes, recaudación del dashboard y dar de baja alumnos (`DELETE /api/clients/{id}`).
- **Los alumnos no se loguean hasta la Capa 3.** Las reglas de "el alumno ve solo lo suyo" de la 0018 se quedan en el backend, listas para la Capa 3, pero el login no le emite token a un alumno.
- Se mantiene todo lo de la 0018: 403 con `WebApiResponse`, el hash nunca sirve como contraseña, `password` nunca sale por la API.
- Se mantiene la regla de la spec 0002: el profesor logueado se auto-asigna en pagos y asistencias.

## Comportamiento esperado

1. **Login solo para el personal activo.** `POST /api/auth/login` responde 401 con el mensaje genérico de la spec 0016 para un alumno, aunque la contraseña sea correcta. También para un profesor desactivado.
2. **Un token deja de servir cuando la persona ya no puede entrar.** El JWT dura 30 días. Si en ese tiempo el profesor se desactiva o la persona se borra, el siguiente request con ese token responde 401. Lo mismo para un token de alumno emitido antes de este cambio.
3. **Reglas nuevas en `SecurityConfig`,** sumadas a las de la 0018:

   | Recurso | ADMIN | PROFESSOR |
   |:---|:---:|:---:|
   | `POST/PUT/PATCH /api/spaces/**` | ✅ | ❌ |
   | `POST/PUT/DELETE /api/monthly-type/**` | ✅ | ❌ |
   | `POST/PUT/DELETE /api/products/**` | ✅ | ❌ |
   | `/api/reports/**` | ✅ | ❌ |
   | `DELETE /api/clients/{id}` | ✅ | ❌ |

   `GET` de espacios, planes y productos sigue abierto al personal: el profesor los necesita para cobrar, vender y armar clases. La venta (`POST /api/payments/product`) es del profesor: descuenta stock, pero no es el alta, edición o baja de productos.
4. **Dashboard sin plata para el profesor.** `GET /api/dashboard/stats` con PROFESSOR devuelve `monthlyRevenue: null`; con ADMIN, el número de siempre.
5. **Ningún endpoint sin pensar.** Un test lista todos los endpoints registrados y falla si alguno no figura en la tabla de permisos del test. Así, un endpoint nuevo obliga a decidir quién lo usa.
6. **La UI no ofrece lo que el backend va a rechazar.** Con PROFESSOR no se ven: los botones de crear, editar y borrar en Planes, el alta, edición y borrado en el Inventario de productos (el punto de venta sí) y, en el Dashboard, la recaudación, el promedio por alumno y "Reportes PDF".

## Casos de borde

- **Profesor desactivado con un request en vuelo:** ese request termina; el siguiente da 401.
- **Profesor reactivado:** vuelve a poder loguearse; los tokens viejos, si no vencieron, vuelven a valer (la regla mira el estado de la persona, no el token).
- **`monthlyRevenue` null en el front:** ninguna pantalla puede mostrar `$NaN`; para PROFESSOR esos bloques no se renderizan.
- **Admin desactivado:** los admins no tienen estado activo/inactivo hoy; no cambia.

## Criterios de aceptación

| ID | Criterio | Test |
|:---|:---|:---|
| AC-0020-01 | `POST /api/auth/login` con email y contraseña correctos de un alumno responde 401 con el mismo `message` que una contraseña incorrecta. |  |
| AC-0020-02 | `POST /api/auth/login` con un profesor desactivado y su contraseña correcta responde 401 con el mensaje genérico. |  |
| AC-0020-03 | Un token válido de un profesor, usado después de desactivarlo, recibe 401 en `GET /api/clients`. |  |
| AC-0020-04 | Un token válido de un alumno recibe 401 en `GET /api/clients/{suId}`. |  |
| AC-0020-05 | Con rol PROFESSOR, cada combinación método + ruta de la tabla del punto 3 responde 403; con ADMIN, ninguna responde 403. |  |
| AC-0020-06 | Con rol PROFESSOR, `GET /api/spaces`, `GET /api/monthly-type`, `GET /api/products`, `POST /api/payments/product` y `PATCH /api/clients/{id}/status` no responden 403. |  |
| AC-0020-07 | Un test recorre todos los endpoints registrados en Spring y falla si alguno no está en la tabla de permisos del test. |  |
| AC-0020-08 | `GET /api/dashboard/stats` con PROFESSOR devuelve `monthlyRevenue: null`; con ADMIN devuelve un número. |  |
| AC-0020-09 | Con un usuario PROFESSOR, la página Planes no muestra crear, editar ni borrar; con ADMIN, sí. |  |
| AC-0020-10 | Con un usuario PROFESSOR, el Inventario no muestra crear, editar ni borrar producto y el punto de venta sigue disponible. |  |
| AC-0020-11 | Con un usuario PROFESSOR, el Dashboard no muestra la recaudación, el promedio por alumno ni "Reportes PDF"; con ADMIN, sí. |  |

## Fuera de alcance

- **Que el profesor no vea la lista completa de pagos (`GET /api/payments`).** Con los montos se puede calcular la recaudación. Hoy la decisión es "el profesor cobra", y restringir el listado es otra decisión de producto.
- **Los dos `GET /api/payments/{id}` con la misma ruta (siempre dan 500).** Es otro bug y el front no los usa: va con la spec de anular pagos.
- **Pantallas y permisos de escritura del alumno:** son de la Capa 3.
- **Que cada gimnasio vea solo lo suyo:** es la spec de multi-gimnasio, que se monta sobre esta.
- **Cambiar y recuperar contraseña:** otra spec de la fase 2.
- **Acortar el JWT o sacarlo de `localStorage`:** el punto 2 cubre el riesgo concreto (persona dada de baja).

## Notas de handoff

- **Depende de la 0018 mergeada (PR #16).** Se implementa sobre `main` después de ese merge.
- **Qué asumí:** que un profesor desactivado no tiene que poder entrar; que el profesor necesita leer espacios, planes y productos para operar.
- **Choque de decisiones, resuelto así:** el 30/11 se aprobó que el alumno vea lo suyo (0018) y el 07/12, que los alumnos no se loguean hasta la Capa 3. Se respetan las dos: las reglas de la 0018 quedan, pero el login no le da token a un alumno.
- **Preguntas abiertas:** ¿el profesor puede ver el listado completo de pagos con montos?
- **Lo más probable que salga mal:** una pantalla del profesor que hoy llama a un endpoint que pasa a ser solo de admin (por ejemplo, una carga de datos al abrir la página) y empieza a mostrar un toast de 403. Los tests cubren el backend, no eso. **La QA Sesión 03 tiene que recorrer la app logueado como profesor.**
