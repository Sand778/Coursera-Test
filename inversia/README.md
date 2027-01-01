# InversIA

Aplicación Android para invertir a largo plazo en la bolsa de EE. UU. Propone en qué invertir, explica por qué y
muestra cuánto se podría ganar o perder. **Nada se compra ni se vende sin que la persona lo apruebe.**

## Cómo funciona

- **El dinero y las acciones están en una cuenta propia de [Alpaca](https://alpaca.markets)**, un bróker de EE. UU.
  La app solo le envía las órdenes aprobadas, con las claves que la persona pega en su teléfono. Nunca custodia dinero.
- **Tres modos**, siempre visibles en la franja de arriba:

  | Modo | Precios | Dinero | Necesita |
  |---|---|---|---|
  | Ejemplo | inventados | inventado | nada |
  | Práctica | reales | virtual | cuenta gratis de Alpaca (Paper) |
  | Dinero real | reales | real | cuenta de Alpaca verificada (Live) y bloqueo de pantalla |

- **Ideas.** Sin IA, salen de reglas fijas que acercan la cartera al perfil elegido. Con una clave propia de Claude,
  la IA lee noticias recientes, elige y explica. En ambos casos el código aplica los mismos topes.
- **Revisión automática** mensual (o semanal, quincenal o apagada): deja ideas y avisa. Nunca envía órdenes.

## Límites que conviene conocer

- **Depósitos.** Alpaca no permite depositar desde otra app ni acepta tarjetas de crédito. El botón abre su página, donde
  se puede usar ACH (bancos de EE. UU.), transferencia en moneda local en algunos países o transferencia internacional.
- **País.** Alpaca decide qué países acepta al abrir la cuenta; en los demás solo ofrece el modo práctica.
- **Las estimaciones no son promesas.** El rango de 3 meses, 1 año y 5 años sale de cuánto se ha movido el precio de cada
  activo y de un crecimiento supuesto de 6 % al año para acciones, 4 % para bonos y 3 % para oro. La IA no calcula ganancias.
- **Uso personal.** Ofrecer esto a otras personas como bróker o asesor requiere licencias.

## Seguridad

- Las claves se cifran con AES-GCM y una llave del Android Keystore que no sale del teléfono. No hay copia de seguridad en la nube.
- Con dinero real, cada envío pide huella, cara o PIN.
- Cada orden lleva un identificador fijo: reintentar después de un corte de red no la duplica.
- Solo HTTPS; las pantallas donde se escriben claves no se pueden capturar.

## Compilar

Hace falta JDK 17 o superior y el SDK de Android (plataforma 37.2).

```sh
./gradlew :app:testDebugUnitTest        # pruebas
./gradlew :app:recordRoborazziDebug     # pruebas + capturas en app/build/capturas
./gradlew :app:assembleDebug            # APK de desarrollo
./gradlew :app:connectedDebugAndroidTest  # cifrado de claves; necesita un teléfono o emulador
```

Para firmar la versión final, crea un archivo **fuera del repositorio** con `storeFile`, `storePassword`, `keyAlias` y
`keyPassword`, y pasa su ruta:

```sh
INVERSIA_KEYSTORE_PROPERTIES=/ruta/keystore.properties ./gradlew :app:assembleRelease
```

Android solo acepta actualizaciones firmadas con la misma llave: si se pierde, hay que desinstalar la app para actualizarla.

## Dónde está cada cosa

| Carpeta | Contenido |
|---|---|
| `core/` | Reglas puras: catálogo de temas, estimaciones, reparto y topes |
| `data/` | Alpaca, modo ejemplo, llavero, preparación y envío de órdenes, revisión |
| `ai/` | Consejero con Claude |
| `ui/` | Pantallas (Jetpack Compose) y estado |
| `work/` | Revisión en segundo plano y avisos |
