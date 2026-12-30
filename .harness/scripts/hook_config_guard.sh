#!/usr/bin/env bash
# hook_config_guard.sh — la configuración de agentes se cambia en commons.
#
# Se dispara en PreToolUse sobre Edit/Write/NotebookEdit. Bloquea crear o editar
# reglas, skills, subagentes, comandos y hooks dentro de un proyecto, y todo
# .harness/ salvo .harness/.estado/ (donde se anotan los aprendizajes).
#
# Existe porque cada repo terminó con su propia versión de las mismas reglas.
#
# No cubre escrituras por Bash. Las de .harness/ y lector.md las detecta
# verify.sh con .harness/SUMAS.

set -uo pipefail

RAIZ="${CLAUDE_PROJECT_DIR:-$(pwd)}"
[ -f "$RAIZ/${HARNESS_CONFIG:-harness.config.yml}" ] || exit 0

RUTA="$(
  python3 -c '
import json, os, re, sys
try:
    d = json.load(sys.stdin)
except Exception:
    sys.exit(0)
t = d.get("tool_input") or {}
ruta = t.get("file_path") or t.get("notebook_path") or ""
if not ruta:
    sys.exit(0)
raiz = os.path.realpath(sys.argv[1])
# El directorio se resuelve (symlinks, ..); el archivo puede no existir todavía.
rel = os.path.relpath(os.path.realpath(os.path.join(d.get("cwd") or raiz, ruta)), raiz)
if rel.startswith(".." + os.sep):
    sys.exit(0)
if re.search(r"(^|/)\.claude/(agents|skills|rules|commands|hooks|output-styles)/", rel) or (
    rel.startswith(".harness/") and not rel.startswith(".harness/.estado/")
):
    print(rel)
' "$RAIZ" 2>/dev/null
)"

[ -n "$RUTA" ] || exit 0

{
  echo "Bloqueado: $RUTA es configuración de agentes y no se cambia en el proyecto."
  echo "Vale para todos los repos y se edita en commons."
  echo "Anotá qué cambiarías y por qué en .harness/.estado/aprendizajes.md y"
  echo "avisale al usuario. No lo escribas por Bash."
} >&2
exit 2
