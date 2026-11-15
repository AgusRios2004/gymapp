# 0012 — Espacios como entidad administrable y reglas de choque de clases

**Fecha:** 12/11/2026
**Estado:** Activa

## Contexto

`GroupClass` no tenía lugar y no se validaba ningún choque: se podían dar de alta dos clases a la misma hora con el mismo profesor. Ver la [spec 0006](../../specs/0006-espacios-y-choques-de-clases.md). Había que decidir cómo modelar el lugar y dónde calcular el choque.

## Decisión

- **El espacio es una entidad (`GymSpace`, tabla `gym_space`) que administra el ADMIN**, no un texto libre en la clase. `GroupClass.space` es un `@ManyToOne` `EAGER` nullable: las clases anteriores quedan "Sin espacio" hasta que alguien las edite, sin migración (`ddl-auto=update` agrega la columna).
- **Un espacio no se borra, se da de baja** (mismo criterio que el staff). Una clase que ya lo usa puede conservarlo al editarse aunque esté inactivo; para elegirlo en una clase nueva o cambiarlo tiene que estar activo.
- **El choque se calcula en `GroupClassService`**, en memoria, con las clases del mismo espacio y las del mismo profesor. Chocan si comparten al menos un día y los horarios se superponen con desigualdad estricta (10:00–11:00 y 11:00–12:00 no chocan). Se controla primero el espacio y después el profesor. Una clase sin espacio nunca choca por espacio; sí cuenta para el profesor.
- `startTime`/`endTime` siguen siendo `String`, pero se validan como `HH:mm` estricto y con fin posterior al inicio, y se parsean a `LocalTime` para comparar.

## Alternativas consideradas

- **Consulta SQL de superposición.** Descartada: comparar horarios guardados como `String` en SQL es frágil y las clases son pocas.
- **Texto libre para el lugar.** Descartada: permitiría "Sala 1" y "sala1" como lugares distintos y no se podría detectar el choque.
- **Bloqueo a nivel base para la concurrencia.** Fuera de alcance: un solo admin, volumen muy bajo.

## Consecuencias

- Dos ADMIN guardando a la vez clases que chocan podrían crear el choque (no hay restricción en la base).
- Los datos viejos que ya chocan no se corrigen solos: editar una de esas clases sin resolver el choque devuelve 409.
- Los mensajes de choque (409) nombran el espacio o el profesor, el día, el horario y la clase con la que chocan, y el front los muestra literal en un toast.
