#!/bin/bash
# Doble clic en Finder para abrir MineroETC.
cd "$(dirname "$0")" || exit 1
if command -v python3 >/dev/null 2>&1 && python3 -c 'import sys; sys.exit(0 if sys.version_info >= (3, 9) else 1)'; then
  echo "Iniciando MineroETC… El panel se abrirá en tu navegador."
  echo "Si cierras esta ventana, la minería se detiene."
  exec python3 -m etc "$@"
fi
osascript -e 'display dialog "MineroETC necesita Python 3.9 o superior. Se abrirá la página oficial de descarga." buttons {"Aceptar"} default button 1' >/dev/null 2>&1
open "https://www.python.org/downloads/"
exit 1
