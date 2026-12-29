#!/bin/sh
# Compila todos los scripts y muestra solo los errores.
cd "$(dirname "$0")/.."
python3 tests/lint.py
timeout 50 godot --headless --import >/dev/null 2>&1
timeout 40 godot --headless --path . res://tests/check.tscn 2>&1 | grep -E "ERROR|at:|WARNING|scripts" | grep -vE "g.gd:0|Failed to load script|gdscript_resource_format|depended scripts" | head -${1:-24}
