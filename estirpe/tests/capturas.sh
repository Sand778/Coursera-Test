#!/bin/bash
# Capturas 1920x1080 para la pagina de la tienda. Uso: tests/capturas.sh es|en   -> store_kit/capturas/<idioma>/
# Usa las partidas de demostracion que crea tests/make_saves.tscn.
cd "$(dirname "$0")/.."; L=$1; N=0; [ "$L" = en ] && N=1; D=$PWD/store_kit/capturas/$L; mkdir -p "$D"
one() { LIMIT=110 bash tests/shot.sh shot_ui "$D" 1920x1080 lang:$N $1 2>&1 | grep -E "captura|SCRIPT|Invalid"; }
# dos tandas de cuatro procesos para no saturar equipos sin tarjeta grafica
one "load:t4700 city upall wait:.8 shot:02_ciudad_medieval:3 load:t8600 city upall wait:.8 shot:06_ciudad_digital:3" &
one "load:t4700 open:book win:_turn:-24 wait:.4 shot:08_libro:3 load:t60 look:cap:26 shot:12_nomadas:3" &
one "load:t9900 colonies:luna:marte:venus:ceres:europa:ganimedes:titan:triton open:space node:titan wait:.4 shot:10_espacio:3 load:t7700 open:stock wait:.4 shot:13_bolsa:3" &
one "load:t4700 look:cap:44 shot:01_mapa:3 load:t7700 look:cap:88 shot:09_mundo:3" &
wait
one "load:t3600 open:family wait:.4 shot:04_familia:3 open:realm rtab:2 wait:.4 shot:07_moneda:3" &
one "go:new wait:.6 shot:03_creador:3 load:t8600 open:tech wait:.4 shot:11_saberes:3" &
one "load:t5600 battle round:3 shot:05_batalla:3" &
one "load:t1500 city wait:.8 shot:14_ciudad_bronce:3" &
wait; ls "$D"
