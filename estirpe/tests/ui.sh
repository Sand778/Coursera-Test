#!/bin/bash
# tests/ui.sh <carpeta> <montaje.png> <ancho de cada imagen> "pasos del proceso 1" "pasos del proceso 2" ...
# Compila, recorre pantallas en paralelo (maximo 4) y junta las capturas nuevas en una sola imagen.
if [ $# -lt 4 ] || [ -z "$1" ] || [ ! -d "$1" ]; then echo "uso: tests/ui.sh <carpeta existente> <montaje.png> <ancho> \"pasos\" ..."; exit 2; fi   # sin carpeta valida no se toca nada
D=$(cd "$1" && pwd); [ "$D" != / ] || exit 2; O=$2; W=$3; shift 3; cd "$(dirname "$0")/.." || exit 2
R=$(bash tests/check.sh); echo "$R"; echo "$R" | grep -q ERROR && exit 1
rm -rf "$D/run"; mkdir -p "$D/run"
for s in "$@"; do (LIMIT=${LIMIT:-70} LINES_MAX=14 bash tests/shot.sh shot_ui "$D/run" 1600x900 $s) & while [ $(jobs -r | wc -l) -ge 4 ]; do sleep .3; done; done; wait 2>/dev/null
python3 - "$D/run" "$O" "$W" <<'P'
import sys,glob,os
from PIL import Image
f=sorted(glob.glob(sys.argv[1]+'/*.png')); w=int(sys.argv[3]); h=w*9//16; n=2 if len(f)>2 else 1
c=Image.new('RGB',(w*n,h*((len(f)+n-1)//n)))
for i,x in enumerate(f): c.paste(Image.open(x).convert('RGB').resize((w,h),Image.LANCZOS),((i%n)*w,(i//n)*h))
c.save(sys.argv[2]); print([os.path.basename(x) for x in f])
P
