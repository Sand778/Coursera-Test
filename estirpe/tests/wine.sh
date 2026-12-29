#!/bin/sh
# Ejecuta el .exe exportado con Wine y su autoprueba. Uso: tests/wine.sh [captura.png]
cd "$(dirname "$0")/.."; unset TMPDIR XDG_RUNTIME_DIR; export WINEPREFIX=${WINEPREFIX:-$HOME/.wine-estirpe} WINEDEBUG=-all
timeout ${LIMIT:-100} xvfb-run -a -s "-screen 0 1600x900x24" wine build/windows/Estirpe.exe --audio-driver Dummy --resolution 1280x720 --windowed ${EXTRA} -- --autoprueba 2>&1 | grep -vE "cpu-note|^$|X connection"
f=$(find "$WINEPREFIX/drive_c" -name autoprueba.png | head -1); [ -n "$f" ] && [ -n "$1" ] && cp "$f" "$1"; ls -la "$f"
