---
id: 0019
titulo: Datos de prueba solo en la demo y sin contraseñas fijas en el código
estado: aprobada         # draft | propuesta | aprobada | implementada | archivada
autor_humano: Agustín
fecha: 07/12/2026
adrs_relacionados: [ADR-0005]
---

## Objetivo

Que un backend que va a tener datos reales de un gimnasio nunca cargue alumnos, profesores ni pagos inventados, ni cree cuentas con contraseñas conocidas. Es el primer bloqueante para darle el sistema a un gimnasio piloto.

## Restricciones

Aprobada por el humano el 07/12/2026.


- La demo pública (la que linkea el portfolio) tiene que seguir pudiendo arrancar con datos de prueba: es una vidriera y no puede quedar vacía.
- Ninguna contraseña real ni de demo vive en el código ni en el repo. Mismo criterio que `JWT_SECRET`: sale de una variable de entorno y, si falta cuando se necesita, la app no arranca.
- Los tests ya corren con `app.seed.enabled=false` (`src/test/resources/application.properties`). Eso no cambia.

## Comportamiento esperado

1. **Apagado por defecto.** `DataLoader` y `HeavyDataLoader` solo corren con `app.seed.enabled=true` puesto explícitamente. Sin la propiedad, no corren (hoy corren: `matchIfMissing = true`).
2. **Solo sobre una base vacía.** Con el seed prendido, los datos de prueba se cargan solo si no hay ninguna persona en la base (ni admin, ni profesor, ni alumno). Si hay al menos una, no se carga nada y queda una línea en el log que lo dice. Esto reemplaza los criterios actuales ("no hay tipos de membresía" en `DataLoader`, "menos de 50 alumnos" en `HeavyDataLoader`), que con datos reales cargaban datos falsos encima.
3. **Contraseñas desde el entorno.** Con el seed prendido, la contraseña de todas las cuentas de prueba sale de `APP_SEED_PASSWORD`. Si el seed está prendido y la variable falta o está vacía, el backend no arranca y el error lo dice con todas las letras. Con el seed apagado, la variable no se pide.
4. **Todo o nada.** Si la carga falla a mitad de camino, la base queda como estaba antes (sin datos de prueba a medias) y el backend no arranca. Hoy el `catch (Exception)` de `DataLoader.run` se traga el error y el backend arranca igual.
5. **Sin código destructivo.** Se borra el bloque `FORCE_RESEED` que hace `DROP TABLE` de todas las tablas. Para regenerar la demo se borra la base a mano (queda escrito en el runbook de la demo).

## Casos de borde

- **Base vacía, seed apagado:** arranca sin datos. El primer admin de un gimnasio real se crea por el procedimiento del runbook (ver Fuera de alcance).
- **Base con un solo admin y nada más, seed prendido:** no carga nada (hay una persona).
- **`APP_SEED_PASSWORD` solo con espacios:** cuenta como vacía. **Muy corta:** se acepta; la demo es pública a propósito y la contraseña se publica en el login de la demo si se quiere.
- **Reinicio a mitad del seed:** la transacción no se commitea, la base sigue vacía y el próximo arranque vuelve a intentarlo.
- **Dos instancias arrancando a la vez contra la misma base vacía:** fuera de alcance; la demo corre en una sola instancia.
- **La demo que ya existe:** su base no está vacía, así que el seed no vuelve a correr y **las contraseñas viejas (`admin123`, etc.) siguen ahí**. Se rotan a mano una vez (paso del runbook, no código).

## Criterios de aceptación

| ID | Criterio | Test |
|:---|:---|:---|
| AC-0019-01 | `DataLoader` y `HeavyDataLoader` solo se crean con `app.seed.enabled=true`: sin la propiedad no corren (`matchIfMissing = false`). | `DemoSeedTest` |
| AC-0019-02 | Con `app.seed.enabled=true` y `APP_SEED_PASSWORD` definida, sobre una base vacía se cargan los datos de prueba y el login del admin de prueba funciona con esa contraseña. | `DemoSeedTest` |
| AC-0019-03 | Con `app.seed.enabled=true` y una base que ya tiene una persona (de cualquier tipo), al levantar el contexto la cantidad de personas, alumnos y pagos no cambia. | `DemoSeedTest` |
| AC-0019-04 | Con `app.seed.enabled=true` y `APP_SEED_PASSWORD` vacía o solo con espacios, la app no arranca y el mensaje de la excepción nombra `APP_SEED_PASSWORD`. | `DemoSeedTest` |
| AC-0019-05 | Si un repositorio falla a mitad del seed, el contexto no levanta y la base queda con cero personas. | `DemoSeedTest` |
| AC-0019-06 | Ningún archivo bajo `gymapp-back/src/main/` contiene `admin123`, `marcos123`, `sofia123`, `alumno123` ni `DROP TABLE`. | `DemoSeedTest` |

## Fuera de alcance

- **Crear el primer admin de un gimnasio real desde una pantalla.** Es parte del alta de gimnasio de la spec de multi-gimnasio. Hasta entonces se crea con el procedimiento del runbook.
- **Rotar las contraseñas de la demo que ya está en Render.** Es un paso operativo de una sola vez, no código: queda en el runbook.
- **Reescribir el contenido de los datos de prueba** (cantidades, nombres): no es un bloqueante.
- **Limpiar las contraseñas del historial de git.** Una vez rotadas no sirven para nada; reescribir el historial rompe los clones y los forks.
- **`show-sql=true` en producción:** es otro cambio, va en la 0021, que ya toca `application.properties`.

## Notas de handoff

- **Qué asumí:** que la demo de Render corre con una sola instancia; que "base vacía" se mide por la tabla `person` (todas las personas heredan de ahí); que una sola contraseña para todas las cuentas de prueba alcanza para una demo.
- **Preguntas abiertas:** ¿la contraseña de la demo se muestra en la pantalla de login de la demo para los que llegan desde el portfolio? Si es así, es otro cambio de front, con su propia spec chica.
- **Lo más probable que salga mal:** el próximo deploy a Render sin `app.seed.enabled=true` y sin `APP_SEED_PASSWORD`. No rompe nada, porque la demo ya tiene datos, pero si alguien vacía la base la demo queda en blanco. El runbook tiene que listar las dos variables.
