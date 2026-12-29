#!/bin/sh
# Partidas automaticas en paralelo. Uso: sim_all.sh <anios> <semillas...>
cd "$(dirname "$0")/.."; Y=$1; shift
for s in "$@"; do ( timeout 420 godot --headless --script tests/sim_run.gd -- seed=$s years=$Y diff=$((s%3)) > /tmp/sim_$s.log 2>&1; echo "salida $s: $?" >> /tmp/sim_$s.log ) & done; wait
for s in "$@"; do grep -vE "^Godot|ObjectDB|at: cleanup|resources still|at: clear|^$" /tmp/sim_$s.log | head -${LINES_MAX:-40}; done
