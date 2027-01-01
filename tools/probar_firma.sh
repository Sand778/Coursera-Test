#!/bin/bash
# Comprueba que `release` no se firme en silencio con la llave de prueba (E3) y que lea las claves de la guía (E2).
# No compila: solo planea las tareas. Uso: tools/probar_firma.sh [gradle|./gradlew]
set -u
cd "$(dirname "$0")/.."
G=${1:-./gradlew}
if [ -e keystore.properties ]; then echo "Aparta tu keystore.properties antes de correr esta prueba."; exit 2; fi
trap 'rm -f keystore.properties' EXIT
fallas=0

planea() { $G ":$APP:assembleRelease" --dry-run -q "$@" 2>&1; }

espera() { # nombre, texto que debe salir, salida
    if grep -qF -- "$2" <<<"$3"; then echo "bien · $1"; else echo "FALLA $1: $3"; fallas=1; fi
}

for APP in app creador; do
echo "— $APP"; rm -f keystore.properties
espera "sin llave, release no compila" "Falta keystore.properties" "$(planea)"
if planea -PfirmaDePrueba >/dev/null; then echo "bien · con -PfirmaDePrueba sí compila"; else echo "FALLA -PfirmaDePrueba"; fallas=1; fi
printf 'storeFile=firma/desarrollo.keystore\nstorePassword=android\n' > keystore.properties
espera "dice qué clave falta" "le falta: keyAlias, keyPassword" "$(planea)"
printf 'storeFile=no-existe.jks\nstorePassword=a\nkeyAlias=b\nkeyPassword=c\n' > keystore.properties
espera "dice si la llave no existe" "No existe la llave no-existe.jks" "$(planea)"
printf 'storeFile=firma/desarrollo.keystore\nstorePassword=android\nkeyAlias=androiddebugkey\nkeyPassword=android\n' > keystore.properties
if planea >/dev/null; then echo "bien · con las cuatro claves de la guía compila"; else echo "FALLA claves de la guía"; fallas=1; fi
done
[ $fallas = 0 ] && echo "Firma correcta"
exit $fallas
