#!/usr/bin/env bash
# Genera el instalador de Windows con makensis nativo (no necesita Wine).
# Requiere haber ejecutado antes: npx electron-builder --win --x64 --dir   (crea release/win-unpacked)
set -euo pipefail
cd "$(dirname "$0")/.."
NSIS_ROOT="${NSIS_ROOT:-$(ls -d ~/.cache/electron-builder/nsis-3*/nsis-3* 2>/dev/null | head -1)}"
MAKENSIS="${MAKENSIS:-$NSIS_ROOT/linux/makensis}"
VERSION=$(node -p "require('./package.json').version")
export NSISDIR="$NSIS_ROOT"
"$MAKENSIS" -V2 -DSRC="$(pwd)/release/win-unpacked" -DOUT="$(pwd)/release/PlantaSigma3D-Setup-${VERSION}.exe" build/installer.nsi
ls -la release/PlantaSigma3D-Setup-*.exe
