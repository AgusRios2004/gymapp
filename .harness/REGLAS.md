<!-- Copia generada desde commons/harness/REGLAS.md. No editar en el proyecto: la compuerta falla. -->
# Reglas generales

Valen en todos los repos con harness. Lo propio de cada proyecto está en su `AGENTS.md`.

- No se escribe código de implementación sin una spec `aprobada` en `specs/`. Única excepción: un
  arreglo chico pedido por el usuario en una sesión interactiva, que no cambia el comportamiento
  esperado y lleva test. El trabajo autónomo no tiene excepción.
- Una spec no se cambia para que el código pase. Si está mal, se reporta.
- Test en rojo antes de implementar. Si hay spec, cada test lleva su `AC-ID` en el nombre.
- Una tarea no se cierra con `bash .harness/scripts/verify.sh` en rojo.
- Una tarea = un diff. Lo que se ve de paso se anota, no se arregla.
- No se editan `.env` ni claves, y sus valores no se imprimen. Una migración ya aplicada se corrige
  con una migración nueva.
- No se crean ni editan reglas, skills, subagentes, comandos ni hooks en un proyecto: se cambian en
  `commons`, para todos.
- Al cerrar una tarea en una sesión interactiva, si cambió el foco o se tomó una decisión, se anota en
  una línea con fecha en `notes/projects/<repo>/index.md` del workspace (la carpeta que contiene a
  este repo), en Current focus, Decisions o Log. En un sandbox no: no ve el vault.

## Aprender de los errores

Ante un error tuyo que una regla o un chequeo hubiera evitado, agregá una entrada en
`.harness/.estado/aprendizajes.md`: fecha, qué pasó, evidencia (commit, test o archivo) y qué
proponés. En un sandbox, ponelo en tu respuesta final: ese archivo se pierde. Proponer es todo lo que
hacés: el usuario decide qué pasa a ser regla.
