#!/usr/bin/env bash
# Ejecuta: ./Iniciar-MineroBTC-Linux.sh   (o doble clic → "Ejecutar")
cd "$(dirname "$0")" || exit 1
if command -v python3 >/dev/null 2>&1 && python3 -c 'import sys; sys.exit(0 if sys.version_info >= (3, 9) else 1)'; then
  echo "Iniciando MineroBTC… El panel se abrirá en tu navegador. (Ctrl+C para salir)"
  exec python3 -m minero "$@"
fi
echo "MineroBTC necesita Python 3.9 o superior. Instálalo con el gestor de paquetes de tu distribución,"
echo "por ejemplo:  sudo apt install python3"
exit 1
