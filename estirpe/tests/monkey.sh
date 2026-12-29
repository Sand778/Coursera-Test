#!/bin/bash
# tests/monkey.sh <segundos> partida:semilla ...   Mono de pruebas en paralelo (maximo 4) sobre copias de las partidas.
cd "$(dirname "$0")/.."; T=$1; shift; B=$(mktemp -d); S=${XDG_DATA_HOME:-$HOME/.local/share}/Estirpe
for x in "$@"; do n=${x%%:*}; k=${x##*:}; D=$B/$n-$k; mkdir -p $D/Estirpe/saves; cp $S/saves/$n.sav $D/Estirpe/saves/
 (XDG_DATA_HOME=$D timeout $((T+45)) xvfb-run -a -s "-screen 0 1600x900x24" godot --path . --fixed-fps 60 --audio-driver Dummy --resolution 1600x900 ${EXTRA} res://tests/ui_monkey.tscn -- $n $k $T > $D/log 2>&1; echo "salida $?" >> $D/log) & while [ $(jobs -r | wc -l) -ge 4 ]; do sleep .3; done; done; wait
for f in $B/*/log; do echo "== $(basename $(dirname $f))"; grep -E "^MONO|ultimas|LENTO|ATASCO|NO CARGA|^salida" $f; grep -A4 -E "SCRIPT ERROR|^ERROR" $f | grep -vE "leaked|resources still|cleanup|^--" | awk '{c[$0]++; if(c[$0]==1) o[++n]=$0} END{for(i=1;i<=n&&i<=40;i++) print c[o[i]] "x " o[i]}' | cut -c1-230; done; rm -rf $B
