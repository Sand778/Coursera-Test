# MineroBTC ⛏️

Minero de **Bitcoin** para computadoras normales (Windows, macOS y Linux), con un
panel web en español, fácil de usar, y un motor robusto que se recupera solo de
los fallos.

![Estado: estable](https://img.shields.io/badge/estado-estable-brightgreen) ![Python 3.9+](https://img.shields.io/badge/python-3.9%2B-blue) ![Núcleo sin dependencias](https://img.shields.io/badge/n%C3%BAcleo-sin%20dependencias-lightgrey) ![GPU opcional](https://img.shields.io/badge/GPU-opcional%20(OpenCL)-orange)

![Panel de MineroBTC minando](docs/captura-panel.png)

---

## Antes de nada: la respuesta honesta

**¿Se puede minar con la computadora apagada?**
**No.** Minar es hacer cálculos, y una computadora apagada no calcula. Ningún
programa puede hacerlo (desconfía de quien lo prometa). Lo que sí hace MineroBTC
para que la minería sea *continua* es lo siguiente:

- arranca solo cada vez que enciendes el equipo,
- evita que el equipo se suspenda mientras mina,
- se reconecta solo si se cae internet o el pool, y usa un pool de respaldo si hace falta,
- reinicia sus propios procesos si alguno falla.

**¿Voy a ganar dinero minando Bitcoin con mi PC?**
Casi seguro que **no**. La red de Bitcoin funciona con máquinas especializadas
(ASIC) decenas de millones de veces más rápidas que un procesador normal. Con
una computadora, minar Bitcoin es una **lotería**: hay una probabilidad diminuta
pero real de ganar un bloque completo (más de 3 BTC). En promedio, la
electricidad cuesta más de lo que se gana. La **calculadora** incluida muestra
los números exactos de tu equipo con datos actuales de la red.

Ejemplo real con un portátil de 4 núcleos (≈ 5 MH/s):

| Concepto | Valor aproximado |
|---|---|
| Tiempo promedio para encontrar un bloque | ≈ 4.000 millones de años |
| Probabilidad de ganar en un año | 1 entre 4.000 millones |
| Ingreso promedio | ≈ 0,00001 USD al mes |
| Electricidad (45 W a 0,15 USD/kWh) | ≈ 4,86 USD al mes |

Si aun así quieres participar en la lotería, aprender cómo funciona la minería
o apoyar la red, MineroBTC lo hace de la forma más segura y transparente posible.

---

## Instalación (5 minutos)

### 1. Instala Python (solo la primera vez)

- **Windows:** descarga Python desde <https://www.python.org/downloads/> e
  instálalo. **Marca la casilla «Add python.exe to PATH»** durante la instalación.
- **macOS:** descarga Python desde <https://www.python.org/downloads/> (o usa el
  que pide instalar el sistema la primera vez que abres MineroBTC).
- **Linux:** casi siempre ya viene instalado. Si no: `sudo apt install python3`.

No hace falta instalar nada más: MineroBTC no usa librerías externas.

### 2. Descarga MineroBTC

En GitHub, pulsa **Code → Download ZIP**, descomprime el archivo y entra en la
carpeta `minero-bitcoin`.

### 3. Ábrelo con doble clic

| Sistema | Archivo |
|---|---|
| Windows | `Iniciar-MineroBTC-Windows.bat` |
| macOS | `Iniciar-MineroBTC-Mac.command` (la primera vez: clic derecho → Abrir) |
| Linux | `Iniciar-MineroBTC-Linux.sh` |

Se abrirá el panel en tu navegador (<http://127.0.0.1:8547>).

### 4. Pega tu dirección de Bitcoin y pulsa «Guardar y empezar»

Es la dirección de **tu billetera**. Si tu equipo encontrara un bloque, el
premio llegaría directamente ahí: no hay que crear cuentas en ningún sitio. El
programa comprueba la dirección (Legacy, SegWit y Taproot) para evitar errores
de copiado.

---

## Minar de forma continua

En **Configuración → Funcionamiento continuo** activa:

1. **Iniciar MineroBTC automáticamente al encender el equipo.** No pide
   permisos de administrador y se desactiva con el mismo interruptor.
2. **Evitar que el equipo se suspenda mientras mina.**

> En un portátil, **cerrar la tapa** suele suspenderlo. Si quieres que siga
> minando con la tapa cerrada, cambia esa opción en la configuración de energía
> de tu sistema (y vigila la temperatura).

### Protecciones automáticas

| Protección | Qué hace |
|---|---|
| Batería | Pausa al desconectar el cargador del portátil y reanuda al conectarlo |
| Temperatura | Pausa si el procesador supera el límite (por defecto 85 °C) y reanuda al enfriarse (Linux) |
| Inactividad | Opcional: mina solo cuando no usas el teclado ni el ratón |
| Horario | Opcional: mina solo en una franja horaria (por ejemplo, la tarifa nocturna) |
| Prioridad baja | Tus otros programas siempre van primero |
| Intensidad | Del 10 al 100 %: menos calor, ruido y consumo |

---

## El panel

- **Panel:** estado, velocidad en tiempo real, gráfico de la última hora y de
  24 horas, acciones aceptadas, mejor dificultad, conexión y protecciones.
- **Configuración:** dirección, pools (principal y de respaldo), núcleos,
  intensidad, **tarjeta gráfica (GPU)**, protecciones e inicio automático.
- **Calculadora:** probabilidad, ingresos esperados y costo de la electricidad
  con datos reales de la red (mempool.space, con blockchain.info como respaldo).
- **Registro:** todo lo que hace el programa, en directo.
- **Ayuda:** preguntas frecuentes en lenguaje sencillo.

Funciona en modo claro y oscuro, y también desde el móvil (solo desde el
mismo equipo).

---

## Comandos de terminal (opcional)

```bash
python -m minero                       # abre el panel y empieza a minar
python -m minero iniciar --sin-panel   # solo terminal (servidores sin pantalla)
python -m minero configurar            # asistente de configuración en la terminal
python -m minero calculadora           # mide tu equipo y estima ganancias
python -m minero prueba --conexion     # autodiagnóstico, velocidad y prueba de pools
python -m minero prueba --gpu          # probar la minería por GPU (tarjeta gráfica)
python -m minero autoinicio activar    # arrancar solo al encender el equipo
python -m minero autoinicio desactivar
```

---

## Minería por GPU (tarjeta gráfica) — opcional

Una tarjeta gráfica calcula los hashes de SHA-256 **más rápido** que el
procesador (de 10 a 60 veces en una GTX 1050 Ti, por ejemplo). Es el modo real de
«calcular más rápido»: es **hardware dedicado**, no una IA. MineroBTC puede usar
la GPU **además** de los núcleos del procesador.

**La respuesta honesta sigue siendo la misma:** ni siquiera una GPU te acerca a
ganar. Para Bitcoin, una tarjeta gráfica es **cientos de miles de veces más
lenta** que un solo ASIC, consume unos 75 W extra y gasta más electricidad de la
que podría producir. La minería por GPU para Bitcoin quedó obsoleta hacia 2011.
Actívala solo si quieres aprovechar la tarjeta que ya tienes; no mejora de forma
apreciable tus probabilidades.

**Cómo activarla**

1. Instala el soporte de OpenCL (una sola vez):
   ```bash
   pip install pyopencl
   ```
   En **NVIDIA** el controlador oficial ya incluye OpenCL; en **AMD** e **Intel**
   suele venir con el controlador de la tarjeta. Si no hay tarjeta ni `pyopencl`,
   MineroBTC sigue funcionando solo con el procesador: la GPU es opcional.
2. Comprueba que tu tarjeta se detecta y que los cálculos son correctos:
   ```bash
   python -m minero prueba --gpu
   ```
3. En el panel, ve a **Configuración → Tarjeta gráfica (GPU)** y marca
   «Usar también la tarjeta gráfica para minar».

**Cómo está hecho (seguridad de los datos):** el núcleo OpenCL calcula el doble
SHA-256 de Bitcoin para millones de nonces a la vez, continuando desde el
*midstate* que calcula el anfitrión (igual que la CPU). Cuando encuentra un
candidato, el motor **recalcula el hash con `hashlib` y lo verifica** antes de
enviarlo al pool, así que un error del kernel nunca enviaría datos incorrectos.
La GPU usa un «índice» distinto del de los hilos de CPU en el mismo reparto de
`extranonce2`, de modo que nunca repiten trabajo entre sí.

---

## Cómo funciona por dentro

```
           ┌──────────────── Panel web (127.0.0.1) ────────────────┐
           │   estado · gráfico · configuración · calculadora      │
           └───────────────────────▲───────────────────────────────┘
                                   │ API JSON con token
┌──────────┐  Stratum V1   ┌───────┴────────┐   trabajos    ┌──────────────┐
│   Pool   │◄─────────────►│     Motor      │──────────────►│ Trabajador 1 │
│ (solo)   │  acciones     │  supervisor    │◄──────────────│ Trabajador 2 │
└──────────┘               │  protecciones  │   acciones    │     …        │
                           │  estadísticas  │               │ (1 por núcleo)│
                           └───────┬────────┘               └──────────────┘
                                   │ trabajos / acciones    ┌──────────────┐
                                   └───────────────────────►│  GPU (OpenCL)│
                                                            │  (opcional)  │
                                                            └──────────────┘
```

- **`trabajador.py`:** calcula doble SHA-256 en un proceso por núcleo, con la
  optimización *midstate*. Rinde unos 1,7 MH/s por núcleo en Python puro.
- **`gpu.py`:** minería por GPU opcional (OpenCL): un kernel que calcula el doble
  SHA-256 para millones de nonces a la vez, con verificación del anfitrión. Si no
  hay `pyopencl` ni tarjeta compatible, no afecta al resto del programa.
- **`stratum.py`:** cliente Stratum V1 con TLS, reconexión con espera
  exponencial, pool de respaldo, detección de conexiones colgadas,
  `client.reconnect`, `set_extranonce` y `suggest_difficulty`.
- **`motor.py`:** reparte el trabajo y **vuelve a verificar cada acción** antes
  de enviarla al pool. También reinicia hilos caídos, aplica las protecciones y
  guarda el historial.
- **`direcciones.py`:** validación Base58Check y Bech32/Bech32m (BIP-173/350).
- **`sistema.py`:** batería, temperatura, inactividad y bloqueo de suspensión
  en Windows, macOS y Linux, sin librerías externas.
- **`autoinicio.py`:** carpeta Inicio (Windows), LaunchAgent (macOS) y
  systemd de usuario o XDG autostart (Linux).
- **`rentabilidad.py`:** calculadora con datos en vivo y respaldo sin conexión.
- **`configuracion.py` / `estadisticas.py`:** guardado atómico; si el archivo
  de configuración se daña, se respalda y se regenera.

### Seguridad y privacidad

- El panel **solo escucha en 127.0.0.1**: nadie desde otra computadora puede
  verlo ni controlarlo.
- Cada ejecución genera un **token secreto**, de modo que otras páginas web
  abiertas en tu navegador no pueden controlar el minero (CSRF). Además se
  valida la cabecera `Host` contra ataques de *DNS rebinding* y se aplica una
  política CSP estricta.
- No se envía ningún dato a terceros, salvo tu dirección al pool que elijas y
  las consultas públicas de la calculadora.
- Nada se instala de forma oculta. El inicio automático es un archivo visible
  que se quita desde el panel.

### Dónde se guardan los datos

| Sistema | Carpeta |
|---|---|
| Windows | `%APPDATA%\MineroBTC` |
| macOS | `~/Library/Application Support/MineroBTC` |
| Linux | `~/.local/share/minero-btc` |

Allí están `config.json`, `estadisticas.json` y los registros (`registros/minero.log`).

### Desinstalar

1. Desactiva el inicio automático (en el panel o con `python -m minero autoinicio desactivar`).
2. Borra la carpeta `minero-bitcoin` y la carpeta de datos indicada arriba.

---

## Pruebas automáticas

```bash
python -m unittest discover -s tests -t .
```

Son 34 pruebas, entre ellas:

- reproducir el hash exacto del **bloque génesis** a partir de un trabajo Stratum,
- minar contra un **pool Stratum simulado** que valida cada acción con un método
  independiente (el de cgminer): acciones aceptadas, trabajos nuevos,
  reconexión, pool de respaldo, detección de bloque, pausa, hilos caídos y
  dirección rechazada,
- validación de direcciones, configuración dañada, protecciones, calculadora,
- seguridad del panel: token, cabecera `Host` y JSON inválido.

Se comprobaron con Python 3.9 y 3.13.

---

## Preguntas rápidas

**¿Qué pool uso?** Por defecto, *Public Pool* (solo, 0 % de comisión) y, de
respaldo, *CKPool Solo* (2 %). Los pools normales exigen una velocidad mínima
que una computadora no alcanza, así que nunca pagarían nada.

**¿Qué es una «acción» (share)?** Una solución «fácil» que demuestra que tu
equipo trabaja bien. No es dinero.

**¿Y la «mejor dificultad»?** El mejor resultado de tu equipo. Para ganar un
bloque tendría que superar la dificultad de toda la red.

**¿Hay alternativas que sí den dinero?** Los mineros ASIC solo son rentables con
electricidad muy barata. Algunas criptomonedas pensadas para CPU (como Monero)
dan algo de forma constante, aunque suele ser poco frente a la electricidad.
⚠️ **Cuidado con la «minería en la nube» con ganancias fijas: la mayoría son estafas.**
