#!/bin/bash
# tests/shot.sh <escena> <salida.png> <ancho>x<alto> [args]  -- ejecuta una escena de prueba con ventana virtual y muestra solo lo relevante
# Se detiene en cuanto un script no compila, para no esperar al limite de tiempo.
cd "$(dirname "$0")/.."; S=$1; O=$2; R=$3; shift 3; L=$(mktemp)
setsid timeout ${LIMIT:-60} xvfb-run -a -s "-screen 0 1920x1200x24" godot --path . --audio-driver Dummy --resolution $R res://tests/$S.tscn ${PREARGS} -- "$O" "$@" >"$L" 2>&1 & P=$!
while kill -0 $P 2>/dev/null; do grep -qE "Parse Error|Compile Error|res://tests/" "$L" && { sleep .5; kill -TERM -$P 2>/dev/null; break; }; sleep .3; done; wait $P 2>/dev/null
grep -vE "^$|GDScript backtrace|^ +\[[0-9]+\]|push_warning|sandbox|Godot Engine|Vulkan 1|ALSA|audio" "$L" | head -${LINES_MAX:-25}; rm -f "$L"
