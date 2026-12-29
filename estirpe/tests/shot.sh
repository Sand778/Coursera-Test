#!/bin/sh
# tests/shot.sh <escena> <salida.png> <ancho>x<alto> [args]  -- ejecuta una escena de prueba con ventana virtual y muestra solo lo relevante
cd "$(dirname "$0")/.."; S=$1; O=$2; R=$3; shift 3
timeout ${LIMIT:-60} xvfb-run -a -s "-screen 0 1920x1200x24" godot --path . --audio-driver Dummy --resolution $R res://tests/$S.tscn ${PREARGS} -- "$O" "$@" 2>&1 | grep -vE "^$|GDScript backtrace|^ +\[[0-9]+\]|push_warning|sandbox|Godot Engine|Vulkan 1|ALSA|audio" | head -${LINES_MAX:-25}
