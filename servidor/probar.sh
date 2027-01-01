#!/bin/bash
# Levanta un Postgres temporal, instala el esquema dos veces (debe poder repetirse) y corre las pruebas.
set -e; cd "$(dirname "$0")"; B=$(ls -d /usr/lib/postgresql/*/bin | tail -1); D=$(mktemp -d); trap '$COMO "$B/pg_ctl" -D "$D/d" -m immediate stop >/dev/null 2>&1; rm -rf "$D"' EXIT
COMO=""; if [ "$(id -u)" = 0 ]; then chown postgres "$D"; COMO="runuser -u postgres --"; fi
$COMO "$B/initdb" -D "$D/d" -U postgres -A trust -E UTF8 --locale=C.UTF-8 >/dev/null; $COMO "$B/pg_ctl" -D "$D/d" -o "-k $D -h ''" -w -l "$D/log" start >/dev/null
P="psql -h $D -U postgres -qAt -v ON_ERROR_STOP=1"; $P -f imitacion.sql; $P -f esquema.sql 2>/dev/null; $P -f esquema.sql 2>/dev/null; $P -f prueba.sql 2>&1 | grep -E "bien|FALLA|ERROR" | sed 's/^psql:prueba.sql:[0-9]*: //; s/NOTICE:  //' ; test "${PIPESTATUS[0]}" = 0 && echo "Servidor correcto"
