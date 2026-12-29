#!/bin/sh
# Genera todo lo visual que no se guarda en git: modelos 3D (art/models) y recursos del motor (gen/).
# Necesita: pip install -r tools/requirements.txt   y Godot 4.7 en el PATH.   PY=python3 tools/build_all.sh
set -e; cd "$(dirname "$0")/.."; mkdir -p art/models
(cd tools/forge && ${PY:-python3} gen.py ../../art/mat/mats.json ../../art/models | tail -1)
godot --headless --path . --import >/dev/null 2>&1 || true
godot --headless --path . -s tools/build_assets.gd -- all | tail -1
godot --headless --path . --import >/dev/null 2>&1 || true
test -s gen/human/human.json && test -s gen/mat/mats.json && test -s gen/models/marks.json
