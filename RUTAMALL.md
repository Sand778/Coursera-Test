# RutaMall+

App Android para no perderse en los malls de Panamá: buscas un local y te lleva paso a paso, con escaleras y elevadores. Se usa sin cuenta. Además tiene reseñas, precios, promociones y un programa de puntos con facturas, que los dueños encienden cuando haya servidor.

Son dos apps con el mismo núcleo: **RutaMall+**, para el público, y **RutaMall+ Creador**, solo para los dueños, donde se corrigen los mapas y se decide qué se enciende ([guía](docs/GUIA_CREADOR.md)).

Malls incluidos: **Albrook Mall** (657 locales), **Multiplaza** (312), **Metromall** (216), **Altaplaza** (141) y **Soho Mall** (28).

## Compilar

Necesitas JDK 17 o superior y el SDK de Android 36.

```bash
./gradlew assembleRelease -PfirmaDePrueba        # los dos APK, en app/ y creador/, carpeta build/outputs/apk/release/
./gradlew spotlessApply                          # da formato al código; revisarFormato lo comprueba
./gradlew testDebugUnitTest                      # pruebas de rutas, puntos, facturas, pantallas y servidor
```

### Firma

Hay dos llaves y no se mezclan:

| Llave | Para qué | Cómo se usa |
|---|---|---|
| De prueba | Instalar y probar. Está en el repositorio, así que **cualquiera podría firmar con ella** | `-PfirmaDePrueba`. El nombre del APK termina en `-prueba` |
| De producción | Publicar. La creas tú y nunca se sube | Archivo `keystore.properties` |

Sin `keystore.properties` y sin `-PfirmaDePrueba`, la versión `release` no compila y explica por qué. Para publicar, crea tu llave y guarda en la raíz del proyecto un archivo `keystore.properties` con estas cuatro claves:

```properties
storeFile=ruta/a/tu-llave.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Android no deja instalar una versión firmada con otra llave encima de la anterior: quien tenga el APK de prueba debe desinstalarlo antes de instalar el de producción. `tools/probar_firma.sh` comprueba estas reglas.

## Cómo está organizado

| Carpeta | Contenido |
|---|---|
| `nucleo/` | Lo que comparten las apps: datos, mapas, rutas, puntos, servidor, cuentas, diseño y pantallas (Kotlin y Jetpack Compose) |
| `app/` | La app del público: arranque, ícono y tarea semanal |
| `creador/` | La app de los dueños: recorrido, editor de mapa, comercial, pruebas y configuración |
| `data/v1/` | Mapas que la app descarga, y `locales_gps.csv` con la latitud y longitud de cada local |
| `tools/` | Programas que arman los mapas y actualizan los directorios |
| `servidor/` | Base de datos opcional para compartir reseñas, promociones y puntos ([guía](docs/SERVIDOR.md)) |

## Cómo se actualiza la app

Hay dos tipos de cambio:

| Cambio | Cómo llega al público |
|---|---|
| Textos, orden del inicio, funciones encendidas, reglas de puntos, precios de planes, posiciones de locales | Desde el Creador: con servidor, al tocar **Publicar**; sin servidor, al subir el archivo que exporta. No hay que instalar nada |
| Pantallas o funciones nuevas de código | Con una versión nueva de la app. Llega apagada, se prueba en el Creador y luego se enciende |

La app busca la configuración cada vez que se abre, en este orden:

1. El servidor, si está conectado.
2. El archivo [`data/v1/config.json`](data/v1/config.json) de este repositorio.
3. La copia que viene dentro del APK.

Si lo que llega está incompleto o tiene un valor imposible, la app sigue con la última configuración que funcionó.

Sin servidor, el público entra solo como invitado: mapa, buscador, rutas, favoritos y «Mi auto». Las funciones que comparten datos entre personas (reseñas, precios, ofertas, puntos) no aparecen aunque estén encendidas, porque lo que alguien escriba se quedaría en su teléfono.

## Cómo se actualizan los locales

Cada lunes GitHub ejecuta `tools/actualizar.py`, que lee las páginas públicas de los malls, detecta locales nuevos y cerrados, rehace los mapas y los publica en `data/v1/`. La app revisa esa carpeta y descarga lo que cambió, sin instalar una versión nueva. Esto empieza a funcionar cuando el proyecto esté en la rama principal (`master`).

Si una página cambia de formato, no responde o trae menos del 70 % de los locales, ese mall se queda como estaba. Cada local conserva siempre el mismo identificador, así que no se pierden favoritos ni reseñas. Soho no publica un directorio completo y se mantiene a mano en `tools/fuentes/directorio_soho.json`.

## Qué tan exactas son las posiciones

Los mapas guardan de dónde salió cada posición. El público solo ve «Ubicación aproximada en este piso» cuando corresponde; el detalle se ve en el Creador:

| Nivel | Significado | Locales |
|---|---|---|
| GPS | Punto publicado en OpenStreetMap | 34 |
| Por número o plano | Ubicado por su número de local o por el plano oficial del mall | 682 |
| Aproximada | Se conoce el piso y la zona, no el punto exacto | 638 |

Por mall: en Albrook 507 de 657 locales salen del plano oficial. En Metromall, 209 de 216 tienen GPS o número. En Multiplaza, Altaplaza y Soho todas son aproximadas, porque esos malls no publican un plano con medidas.

El plano de Albrook está transcrito en `tools/plano_albrook.py` (número de cada local, baños y cajeros). Cuando el mall publique uno nuevo, se edita ese archivo y se corre `tools/construir_datos.py`.

Cualquier usuario puede corregir un local desde su ficha, y los dueños las verifican caminando con el Creador: eso queda en `tools/fuentes/correcciones.json` y nada lo mueve después. Con el servidor activo, una corrección se comparte cuando tres personas coinciden.

## Créditos

Contornos de los edificios y puntos: © colaboradores de OpenStreetMap, licencia [ODbL](https://www.openstreetmap.org/copyright). Directorios: páginas públicas de cada mall. Tipografías Bricolage Grotesque y Figtree, licencia SIL OFL 1.1. RutaMall+ no está afiliada a los malls ni a las tiendas; los nombres pertenecen a sus dueños.
