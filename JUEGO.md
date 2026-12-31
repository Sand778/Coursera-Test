# Punto y Corona

Juego de estrategia en tiempo real para Android. No hay personajes: todo son puntos de colores, y cada punto tiene un rango. Empiezas como campesino y puedes acabar siendo rey: conquistando el mundo o manejando a los demás reyes desde la sombra.

Funciona sin internet, sin anuncios y sin cuenta. El único permiso que usa es la vibración.

## Instalarlo en el celular

1. Abre este enlace desde el celular: [descargar PuntoYCorona.apk](https://github.com/sand778/coursera-test/raw/claude/practical-keller-7aul1u/dist/PuntoYCorona.apk).
2. Toca el archivo descargado. Android te pedirá permiso para instalar aplicaciones de esa fuente (el navegador): acéptalo.
3. Si Play Protect avisa de que no conoce al desarrollador, elige instalar de todas formas. Es normal en cualquier app que no viene de Play Store.

Necesita Android 7 o posterior. Si la pantalla se queda en blanco, actualiza «Android System WebView» en Play Store.

## Cómo se juega

- **Tocar** un lugar lo abre. **Arrastrar** mueve el mapa y **pellizcar** lo acerca.
- El tiempo corre solo. Puedes pausarlo o cambiar la velocidad arriba.
- La barra de abajo tiene todo lo demás: **Tú** (rango y ascensos), **Comercio**, **Ejército**, **Reinos** (cortes, deudas y guerras) y **Crónica** (lo que ha pasado).
- De vez en cuando aparece una decisión. El juego se detiene hasta que eliges, y lo que elijas tiene consecuencias.
- La ayuda de los primeros pasos te lleva por tu primera granja, tu primera ruta y tu primer combate.

### La escala

Campesino → Labrador → Hacendado → Mercader o Capitán → Barón → Vizconde → Conde → Marqués → Duque → Rey

Cada ascenso pide renombre, oro y además méritos de **una** de las dos rutas. Puedes mezclarlas.

| | Ruta de la espada | Ruta del oro |
|---|---|---|
| Creces con | Soldados, batallas y tierras | Negocios, caravanas y bancos |
| Mandas con | Ejércitos | Deudas, sobornos e intrigas en cada corte |
| Ganas cuando eres Rey y… | Tienes el 60 % del mundo, o no queda otro rey | Todos los demás reyes son tus títeres |

### En batalla

Cada táctica vence a otra: **carga** vence a **flanco**, **flanco** vence a **muro** y **muro** vence a **carga**. El rival cambia de táctica durante el combate; responde a tiempo.

### Mundos

- **Valdoro**: equilibrado, el mejor para empezar.
- **Las Mil Islas**: el comercio rinde más.
- **Arenas de Kahr**: pocas coronas y muchas tribus.
- **Hielo de Norr**: el difícil.

Cada mundo guarda su propia partida, y se guarda sola.

## Para quien quiera tocar el código

- `web/` es el juego: JavaScript sin dependencias. `js/sim.js` es la simulación y `js/data.js` tiene los números de equilibrio.
- `android/` es la envoltura que lo convierte en APK.
- `tests/` tiene las pruebas: `node tests/smoke.mjs` y `node tests/bots.mjs 2 2500`.

Para probarlo en el navegador:

```
cd web && python3 -m http.server 8000
```

Para compilar el APK hacen falta JDK 17 o posterior y el SDK de Android 36:

```
cd android && ./gradlew assembleRelease
```

El APK sale en `android/app/build/outputs/apk/release/`.

### Sobre la firma

El APK está firmado con una clave de pruebas (`android/app/pruebas.keystore`) que está en este repositorio, así que cualquiera puede verla. Sirve para instalarlo a mano. Antes de publicarlo en Play Store hay que crear una clave propia y no subirla al repositorio.

Las tipografías Grenze Gotisch y Alegreya Sans se incluyen con licencia SIL OFL (textos en `web/fonts/`).
