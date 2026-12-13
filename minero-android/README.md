# MineroBTC para Android

La versión para teléfonos Android del minero de Bitcoin MineroBTC: una app nativa (Kotlin y Jetpack Compose), en español, que mina para un pool usando el procesador del teléfono y cuida la batería.

**Descargar:** [`descargas/MineroBTC-1.1.0.apk`](descargas/MineroBTC-1.1.0.apk) (1,4 MB, Android 8.0 o superior). La página de descarga, con los pasos de instalación, está en [`descargas/index.html`](descargas/index.html).

## Lo que hay que saber

- **Ganarás muy poco o nada.** Un teléfono calcula entre unos cientos de miles y un par de millones de hashes por segundo. La red de Bitcoin es unas mil billones de veces más rápida. Encontrar un bloque con 1 MH/s tomaría en promedio más de 10 000 millones de años. La pestaña **Calculadora** lo muestra con los datos actuales de la red.
- **Con el teléfono apagado no se puede minar.** La app sigue minando con la pantalla apagada y, si lo activas, vuelve a empezar al encender el teléfono.
- **No está en Google Play.** Las políticas de Google Play prohíben las apps que minan en el propio teléfono, así que se instala como APK ("fuentes desconocidas").

## Cómo instalarla

1. Abre el enlace del APK en el teléfono y descárgalo.
2. Ábrelo. Si Android dice que no puede instalar apps desconocidas, toca **Configuración** y activa **Permitir de esta fuente** para tu navegador.
3. Toca **Instalar**. Si Play Protect avisa que no conoce la app, toca **Más detalles → Instalar de todas formas**.
4. Abre MineroBTC, pega la dirección de tu billetera de Bitcoin (empieza por `bc1`, `1` o `3`) y toca **Empezar a minar**.

La app nunca pide tus palabras de recuperación ni contraseñas, solo la dirección pública.

### Comprobar el archivo

- SHA-256 del APK: `a5657194a5c7c9dfb496a12ca79bfca59b5764afec4ab185aa35fd81b89ad2f3`
- Huella SHA-256 del certificado de firma: `40:70:99:ae:4b:b6:36:01:25:8c:d3:3b:b8:39:00:a9:0a:90:6a:3d:97:d5:07:53:30:bd:2b:ce:23:b1:c7:77`

## Qué hace

- **Minería real por Stratum V1** contra Public Pool (solo, 0 % de comisión), con CKPool Solo (2 %) como respaldo. También admite cualquier pool `stratum+tcp://` o `stratum+ssl://`. Se reconecta con espera progresiva, cambia al pool de respaldo tras 3 fallos y vuelve al principal después de 15 minutos.
- **Hash SHA-256d optimizado** en Kotlin puro: midestado de la cabecera, sin asignaciones de memoria en el bucle y descarte rápido con los 32 bits altos. Cada envío se vuelve a comprobar con `MessageDigest` antes de mandarlo al pool.
- **Servicio en primer plano** con notificación fija y botones de Pausar, Reanudar y Detener. Usa un *wakelock* parcial solo mientras mina y se reinicia sola si Android la cierra (`START_STICKY`).
- **Protecciones activadas por defecto:** mina solo mientras carga; pausa si la batería pasa de 40 °C (vuelve a 37 °C); sin cargador, pausa con menos del 50 % de batería; pausa con el ahorro de energía; pausa si Android avisa de calor; usa la mitad de los núcleos.
- **Optimización automática (`AdaptiveController`):** control adaptativo que aprende la respuesta térmica del teléfono (cuántos grados sube la batería por punto de intensidad) y ajusta la intensidad para la mayor velocidad SOSTENIDA sin que salten las pausas por calor; el control manual pasa a ser el tope. No acelera el cálculo de hashes ni cambia la probabilidad de encontrar un bloque: SHA-256 no tiene atajos, así que eso es imposible por diseño. Se puede desactivar.
- **Supervisión:** si un hilo de minería falla, se reinicia (máximo 10 veces cada 5 minutos). Las estadísticas se guardan cada minuto y la configuración se escribe de forma atómica (si se corrompe, se recupera sola).
- **Interfaz en español** con modo claro y oscuro: panel con gráfica interactiva, calculadora de rentabilidad con datos de mempool.space o blockchain.info, ajustes, ayuda y registro técnico.

## Estructura

```
app/src/main/java/com/minerobtc/android/
  core/      Minería sin dependencias de Android (se prueba en la JVM):
             Sha256, Bitcoin, Job, Address, Stratum, Engine, Stats,
             Settings, Protection, Profitability, Format
  service/   MiningService, MinerController, DeviceMonitor,
             Notifications, BootReceiver
  ui/        Pantallas en Compose: Panel, Calculadora, Ajustes,
             Ayuda, Bienvenida
app/src/test/  63 pruebas: hash, direcciones, motor contra un pool
               simulado, protecciones, optimización adaptativa,
               calculadora e interfaz (Robolectric)
descargas/     APK firmado y página de descarga
```

## Compilar

Hace falta el JDK 17 o superior y el SDK de Android (plataforma 36).

```bash
./gradlew testDebugUnitTest   # pruebas
./gradlew assembleDebug       # APK de prueba
./gradlew assembleRelease     # APK optimizado
```

Para firmar la versión final, crea `keystore.properties` en esta carpeta (está en `.gitignore`, nunca la subas):

```
storeFile=firma/minerobtc-release.jks
storePassword=...
keyAlias=minerobtc
keyPassword=...
```

Sin ese archivo, `assembleRelease` firma con la clave de depuración. Las actualizaciones deben firmarse siempre con la misma clave: si cambia, Android obliga a desinstalar la versión anterior.

## Qué se ha probado y qué no

- **Probado:** 63 pruebas automáticas pasan. El motor completo envía shares a un pool Stratum simulado que los valida por su cuenta. También se probaron la reconexión, el cambio de pool, la detección de bloque, las pausas, el reinicio de hilos caídos y la interfaz en Robolectric con capturas. El lint de Android no encuentra errores.
- **Sin probar:** un teléfono o emulador real (el equipo donde se compiló no tiene aceleración para el emulador), los pools reales desde ese equipo, y el comportamiento del servicio en segundo plano en las capas de Android de cada fabricante (Samsung, Xiaomi y otros cierran apps con más agresividad).
