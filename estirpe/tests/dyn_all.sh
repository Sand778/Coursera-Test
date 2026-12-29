#!/bin/sh
# Salud de la dinastia en varias eras, en paralelo. Uso: tests/dyn_all.sh anios semillas partida...
cd "$(dirname "$0")/.."; y=$1; n=$2; shift 2
printf '%s\n' "$@" | xargs -P 4 -I{} sh -c "timeout 100 godot --headless --path . -s tests/dyn_run.gd -- {} $y $n 2>&1 | grep -E 'partidas|ERROR: |SCRIPT|Parse' | grep -v 'resources still'"
