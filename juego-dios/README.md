# Demiurgo

Juego de dios para Android. Creas un mundo, siembras pueblos y los acompañas desde la Edad de
Piedra hasta la Era Estelar. Funciona sin conexión, sin anuncios y sin pedir datos.

## Instalar

1. Copia [`apk/Demiurgo.apk`](apk/Demiurgo.apk) al teléfono y ábrelo.
2. Si Android lo pide, permite «instalar aplicaciones desconocidas» para la app con la que lo abres.

Necesita Android 7.0 o posterior, con Android System WebView 80 o posterior. Probado en Android 11 emulado.

## Jugar

- **Mundo nuevo.** Cada semilla da una tierra distinta: continentes, pangea, archipiélago, dos mundos
  o mar interior. También eliges nivel del mar, clima, número de pueblos y modo (con fe o creativo).
- **Moverse.** Arrastra para desplazarte, pellizca para acercarte y toca una ciudad para ver su ficha.
- **Poderes.** Abre un grupo abajo, elige un poder y toca el mapa. Los de Tierra se usan arrastrando.

| Grupo | Para qué sirve |
| --- | --- |
| Crear | Dar vida a un pueblo, guiar un éxodo, hacerlo crecer y levantar maravillas |
| Tierra | Elevar o hundir terreno, montañas, bosques, campos y ríos |
| Milagros | Lluvia, sanación, profetas, edad de oro y señales en el cielo |
| Saber | Revelar tecnología u olvidarla, avivar la cultura y moldear los valores de un pueblo |
| Guerra | Bendecir ejércitos, enviar héroes, escudos, discordia, paz y alianzas |
| Castigos | Rayos, sequías, plagas, terremotos, volcanes, diluvios y meteoros |

- **Fe.** Los milagros cuestan fe. Se recupera cuando los pueblos te aman o te temen.
- **Plegarias.** Cuando un pueblo reza aparece un globo: concédelo por menos fe o recházalo.
- **Tiempo.** De la primera hoguera a las estrellas hay una media hora a velocidad normal. Hay
  pausa y dos velocidades más. Se guardan solos hasta cuatro mundos.

## Código

- `web/`: el juego, en JavaScript y canvas, sin dependencias. `sim.js` es el motor y no usa pantalla.
- `android/`: la app nativa que lo empaqueta y lo muestra a pantalla completa.
- `tools/prueba.mjs`: pruebas del motor (`node tools/prueba.mjs`).

Para probarlo en el ordenador: `npx http-server web` y abre la dirección que muestre.

Para compilar el APK hacen falta JDK 17 o superior, Gradle 8.9 o superior y el SDK de Android 35:

```sh
cd android
ANDROID_HOME=/ruta/al/sdk gradle assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

### Firma

El APK va firmado con una clave de desarrollo pública (`android/app/debug.keystore`), suficiente para
instalarlo a mano. Para publicarlo en Google Play crea una clave propia, no la subas al repositorio y
cámbiala en `android/app/build.gradle`.

## Licencias

Las tipografías Jersey 15 y Alegreya se distribuyen con la SIL Open Font License (`web/fonts/`).
