#!/bin/sh
# Sube build/windows a Steam con SteamPipe. Necesita steamcmd y una cuenta de Steamworks con permiso de publicacion.
# Uso: STEAM_USER=tu_cuenta store_kit/steam/subir.sh      (steamcmd pide la contrasena; no la escribas aqui)
cd "$(dirname "$0")" && grep -q '"APPID"' app_build.vdf && { echo "Edita app_build.vdf: falta tu App ID"; exit 1; }
exec steamcmd +login "$STEAM_USER" +run_app_build "$PWD/app_build.vdf" +quit
