#!/bin/sh
# Ejecuta el .exe exportado con Wine (10 o posterior: el 9.0 falla al arrancar con cualquier juego de Godot 4.7) y su autoprueba.
# Uso: WINE_BIN=/ruta/bin tests/wine.sh [captura.png]
cd "$(dirname "$0")/.."; W=${WINE_BIN:+$WINE_BIN/}wine; unset TMPDIR; export XDG_RUNTIME_DIR=$(mktemp -d) WINEPREFIX=${WINEPREFIX:-$HOME/.wine-estirpe11} WINEDEBUG=-all WINEDLLOVERRIDES="winedbg.exe=d;mscoree,mshtml="; chmod 700 $XDG_RUNTIME_DIR
timeout ${LIMIT:-100} xvfb-run -a -s "-screen 0 1600x900x24" $W build/windows/Estirpe.exe --audio-driver Dummy --resolution 1280x720 --windowed ${EXTRA} -- --autoprueba 2>&1 | grep -vE "cpu-note|^$|X connection"
f=$(find "$WINEPREFIX/drive_c" -name autoprueba.png 2>/dev/null | head -1); [ -n "$f" ] && ls -la "$f" && [ -n "$1" ] && cp "$f" "$1"; exit 0
