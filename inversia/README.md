# InversIA

Aplicación Android para invertir a largo plazo en la bolsa de EE. UU. y, en una parte pequeña, en criptomonedas.
Propone en qué invertir, explica por qué y muestra cuánto se podría ganar o perder. **Nada se compra ni se vende sin que
la persona lo apruebe.** Está pensada para usarse desde Panamá.

## Cómo funciona

- **El dinero está en cuentas propias.** Las acciones, en [Alpaca](https://alpaca.markets); las criptomonedas, en
  [Kraken](https://www.kraken.com) (Alpaca no ofrece cripto en Panamá). La app solo envía las órdenes aprobadas, con las
  claves que la persona pega en su teléfono. Nunca custodia dinero ni monedas.
- **Tres modos**, siempre visibles en la franja de arriba:

  | Modo | Precios | Dinero | Bolsa necesita | Cripto necesita |
  |---|---|---|---|---|
  | Ejemplo | inventados | inventado | nada | nada |
  | Práctica | reales | virtual | cuenta gratis de Alpaca (Paper) | nada |
  | Dinero real | reales | real | cuenta de Alpaca verificada (Live) | cuenta de Kraken verificada |

- **Ideas.** Sin IA, salen de reglas fijas que acercan la cartera al perfil elegido. Con una clave propia de Claude,
  la IA lee noticias recientes, elige y explica. En ambos casos el código aplica los mismos topes.
- **Cripto.** Ocho monedas grandes para comprar y vender. Las ideas de cripto siempre salen de reglas: solo Bitcoin y
  Ethereum, hasta 0, 2 o 5 % de todo el dinero según el perfil.
- **Revisión automática** mensual (o semanal, quincenal o apagada): deja ideas y avisa. Nunca envía órdenes.

## Límites que conviene conocer

- **Depósitos.** Se hacen en la página de Alpaca o de Kraken. Desde Panamá, por transferencia internacional en dólares: el
  ACH panameño no llega a ninguna de las dos. La tarjeta solo sirve para comprar cripto en la página de Kraken.
- **País.** Alpaca decide a quién acepta al abrir la cuenta. Datos revisados en enero de 2027; están en la app, en
  «Invertir desde Panamá».
- **Las estimaciones no son promesas.** El rango de 3 meses, 1 año y 5 años sale de cuánto se ha movido el precio de cada
  activo y de un crecimiento supuesto de 6 % al año para acciones, 4 % para bonos, 3 % para oro y ninguno para cripto. La IA
  no calcula ganancias.
- **Uso personal.** Ofrecer esto a otras personas como bróker o asesor requiere licencias.

## Seguridad

| Riesgo | Qué hace la app |
|---|---|
| Alguien toma el teléfono | Pide huella, cara o PIN al abrir y en cada orden real |
| Roban las claves de Kraken | Solo acepta claves **sin** permiso de retiro: con ellas no se pueden enviar monedas |
| Otra app lee sus archivos | Claves y datos cifrados con AES-256-GCM y una llave del Android Keystore; sin copia en la nube |
| Una librería o un fallo envía datos fuera | Cortafuegos: solo 5 direcciones, en el código (`data/Firewall.kt`) y en Android (`network_security_config.xml`) |
| Espían la conexión | Solo HTTPS y solo certificados del sistema; transparencia de certificados desde Android 16 |
| Graban o capturan la pantalla | Pantalla oculta en capturas, grabaciones y apps recientes |
| Otra app dibuja encima para engañar | Ignora los toques y, desde Android 12, quita esas ventanas |
| APK modificada, root o depurador | No opera con dinero real |
| Una racha de compras por error o robo | Tope diario, 500 dólares al empezar; subirlo pide huella |
| Corte de red al comprar | Cada orden lleva un identificador fijo y se comprueba antes de repetir |

Ninguna app es imposible de robar. Las señales de root y de depuración se pueden ocultar, y quien tenga el teléfono
desbloqueado y su PIN puede operar hasta el tope diario. Activa la verificación en dos pasos en Alpaca y Kraken.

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
Si la firmas con otra llave, cambia también `Phone.CERTIFICATE`: es la huella con la que la app comprueba que es la original.

## Dónde está cada cosa

| Carpeta | Contenido |
|---|---|
| `core/` | Reglas puras: catálogo de temas, estimaciones, reparto y topes |
| `data/` | Alpaca, Kraken, simulación, cortafuegos, cifrado, tope diario, preparación y envío de órdenes, revisión |
| `ai/` | Consejero con Claude |
| `ui/` | Pantallas (Jetpack Compose) y estado |
| `work/` | Revisión en segundo plano y avisos |
