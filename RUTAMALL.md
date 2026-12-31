# RutaMall

App Android para no perderse en los malls de Panamá: buscas un local y te lleva paso a paso, con escaleras y elevadores. Además tiene reseñas, precios, promociones y un programa de puntos con facturas.

Malls incluidos: **Albrook Mall** (442 locales), **Multiplaza** (312), **Metromall** (216), **Altaplaza** (126) y **Soho Mall** (28).

## Compilar

Necesitas JDK 17 o superior y el SDK de Android 36.

```bash
./gradlew :app:assembleRelease      # APK en app/build/outputs/apk/release/
./gradlew :app:testDebugUnitTest    # pruebas de rutas, puntos, facturas, pantallas y servidor
```

El APK sale firmado con una llave de desarrollo incluida en el repositorio. Sirve para probar. Para publicar en Google Play crea tu propia llave y un archivo `keystore.properties` con `storeFile`, `storePassword`, `keyAlias` y `keyPassword`. No subas ese archivo a GitHub.

## Cómo está organizado

| Carpeta | Contenido |
|---|---|
| `app/` | La app (Kotlin y Jetpack Compose) |
| `data/v1/` | Mapas que la app descarga, y `locales_gps.csv` con la latitud y longitud de cada local |
| `tools/` | Programas que arman los mapas y actualizan los directorios |
| `servidor/` | Base de datos opcional para compartir reseñas, promociones y puntos ([guía](docs/SERVIDOR.md)) |

## Cómo se actualizan los locales

Cada lunes GitHub ejecuta `tools/actualizar.py`, que lee las páginas públicas de los malls, detecta locales nuevos y cerrados, rehace los mapas y los publica en `data/v1/`. La app revisa esa carpeta y descarga lo que cambió, sin instalar una versión nueva. Esto empieza a funcionar cuando el proyecto esté en la rama principal (`master`).

Si una página cambia de formato o no responde, ese mall se queda como estaba. Soho no publica un directorio completo y se mantiene a mano en `tools/fuentes/directorio_soho.json`.

## Qué tan exactas son las posiciones

Cada local indica de dónde salió su posición, y la app lo muestra:

| Nivel | Significado | Locales |
|---|---|---|
| GPS | Punto publicado en OpenStreetMap | 34 |
| Por número o plano | Ubicado por su número de local o por el plano oficial | 254 |
| Aproximada | Se conoce el piso y la zona, no el punto exacto | 836 |

Cualquier usuario puede corregir un local desde su ficha, y también se puede fijar a mano en `tools/fuentes/`. Con el servidor activo, una corrección se comparte cuando tres personas coinciden.

## Créditos

Contornos de los edificios y puntos: © colaboradores de OpenStreetMap, licencia [ODbL](https://www.openstreetmap.org/copyright). Directorios: páginas públicas de cada mall. Tipografías Bricolage Grotesque y Figtree, licencia SIL OFL 1.1. RutaMall no está afiliada a los malls ni a las tiendas; los nombres pertenecen a sus dueños.
