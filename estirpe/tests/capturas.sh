#!/bin/bash
# Capturas 1920x1080 para la pagina de la tienda, en calidad Alta. Uso: tests/capturas.sh es|en [grupo 1-4 ...]   -> store_kit/capturas/<idioma>/
# Usa partidas de demostracion que empiezan en Baviera (d y e):
#   for x in "3 d" "5 e"; do set -- $x; godot --headless --path . res://tests/make_saves.tscn -- $1 60,1500,3600,4700,5600,7700,8600,9900 11 $2; done
cd "$(dirname "$0")/.."; L=$1; shift; G=${*:-1 2 3 4}; N=0; [ "$L" = en ] && N=1; D=$PWD/store_kit/capturas/$L; mkdir -p "$D"; export Q=2
one() { LIMIT=${CAP_LIMIT:-900} bash tests/shot.sh shot_ui "$D" 1920x1080 lang:$N $1 2>&1 | grep -E "captura|SCRIPT|Invalid"; }
for g in $G; do case $g in   # dos procesos a la vez para no saturar equipos sin tarjeta grafica
1) one "load:e4700 look:11:46 shot:01_mapa:3 mode:fe look:24:74 shot:16_creencias:3 load:e8600 look:11:62 shot:09_mundo:3 load:d60 look:cap:26 shot:12_nomadas:3" &
   one "load:d4700 city:47 hour:9:0:1 cam:15:.6 upall wait:.8 shot:02_ciudad_medieval:3 load:d8600 city:18 hour:19.4:0:1 cam:20:.6 upall wait:.8 shot:06_ciudad_digital:3" & wait;;
2) one "load:d1500 city:18 hour:8.2:0:1.3 cam:13:.6 wait:.8 shot:14_ciudad_bronce:3 load:d3600 city:37 hour:11:4:3.4 cam:14:.6 wait:.8 shot:17_invierno:3" &
   one "load:d9900 open:space node:andromeda wait:.4 shot:10_espacio:3 load:d4700 open:book win:_turn:-24 wait:.4 shot:08_libro:3 figs open:court:0 wait:.4 shot:15_corte:3" & wait;;
3) one "load:e3600 open:family wait:.4 shot:04_familia:3 open:realm rtab:2 wait:.4 shot:07_moneda:3 load:d7700 open:stock wait:.4 shot:13_bolsa:3" &
   one "go:new wait:.6 shot:03_creador:3 load:d8600 open:tech wait:.4 shot:11_saberes:3" & wait;;
4) one "load:e4700 battle:43 round:1 shot:05_batalla:3";;
esac; done; ls "$D"
