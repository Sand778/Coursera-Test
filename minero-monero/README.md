# MineroXMR ⛏️ (Monero)

Minero de **Monero (XMR)** para computadoras normales (Windows, macOS y Linux),
con un panel web en español, fácil de usar, que por dentro usa **XMRig** —el
minero de RandomX más eficiente que existe— y lo descarga, configura y supervisa
por ti.

![Estado: estable](https://img.shields.io/badge/estado-estable-brightgreen) ![Python 3.9+](https://img.shields.io/badge/python-3.9%2B-blue) ![Motor: XMRig](https://img.shields.io/badge/motor-XMRig-orange) ![CPU RandomX](https://img.shields.io/badge/minado-CPU%20(RandomX)-blueviolet)

---

## Antes de nada: la respuesta honesta

**¿Puedo minar Monero con mi tarjeta gráfica (GPU), por ejemplo una 1050 Ti?**
**No tiene sentido.** Monero usa el algoritmo **RandomX**, diseñado *a propósito*
para rendir bien en procesadores normales y **mal en GPU y ASIC**. Una 1050 Ti
rendiría **peor que tu propio procesador** y gastaría más electricidad. Por eso
MineroXMR mina con la **CPU**: es lo correcto para Monero. (Si quieres usar la GPU,
sirve para el minero de **Bitcoin** de este mismo repositorio, donde la GPU sí
es más rápida.)

**¿Voy a ganar dinero?**
A diferencia de Bitcoin con CPU (una lotería casi imposible), en Monero tu
procesador recibe pagos **pequeños pero constantes** a través de un pool, en
proporción a tu trabajo. Aun así, suele ser **poco**, y muchas veces la
electricidad cuesta más de lo que se gana. La **calculadora** incluida muestra
los números exactos de tu equipo con datos actuales de la red.

**¿Y si de todas formas quiero usar la GPU?**
Se puede: XMRig tiene un modo **GPU por OpenCL** para RandomX, y MineroXMR deja
activarlo en **Configuración → Tarjeta gráfica (GPU)** (funciona a la vez que la
CPU). Pero sé realista: en una **1050 Ti** son solo **unos cientos de H/s**, tu
procesador rinde más, y la GPU suele **gastar más electricidad de la que aporta**.
Está desactivado por defecto; actívalo solo si quieres aprovechar la tarjeta y
medirlo tú mismo. Necesita el controlador de tu GPU con OpenCL (en NVIDIA ya
viene) y una tarjeta con al menos ~3 GB de memoria.

**¿Puedo minar con la computadora apagada?**
**No.** Minar es hacer cálculos, y una computadora apagada no calcula. Lo que sí
hace MineroXMR para que la minería sea *continua*:

- arranca solo cada vez que enciendes el equipo,
- evita que el equipo se suspenda mientras mina,
- reinicia XMRig si se cae, y XMRig se reconecta solo al pool (con uno de respaldo).

---

## Qué hace MineroXMR

- **Usa XMRig como motor** (no reinventa RandomX, que en Python sería miles de
  veces más lento). Lo **descarga de su fuente oficial verificando su firma
  SHA-256**, o puedes indicar la ruta de un XMRig que ya tengas.
- **Genera la configuración por ti** a partir de tu dirección, el pool y tus
  ajustes. Tú no tocas ningún archivo.
- **Panel web en español** con velocidad en tiempo real, acciones aceptadas,
  ganancia estimada, estado del pool y protecciones.
- **Protecciones automáticas:** intensidad ajustable, prioridad baja, pausa por
  temperatura, por batería, mientras usas el equipo, y por horario.
- **Validación de tu dirección de Monero** (Base58 de CryptoNote + Keccak-256),
  para que no pierdas los pagos por un error de copiado.
- **Seguridad:** el binario se verifica por SHA-256; el panel y la API de XMRig
  escuchan solo en `127.0.0.1` con un token secreto por ejecución.

---

## Cómo empezar (Windows)

1. Instala **Python 3.9 o superior** desde [python.org](https://www.python.org/downloads/).
   En Windows, marca la casilla **«Add python.exe to PATH»**.
2. Descomprime `MineroXMR.zip` y haz doble clic en **`Iniciar-MineroXMR-Windows.bat`**
   (en Mac, `Iniciar-MineroXMR-Mac.command`; en Linux, `Iniciar-MineroXMR-Linux.sh`).
3. Se abrirá el panel en tu navegador. Pega la **dirección de tu monedero de
   Monero** y pulsa «Guardar y empezar».
4. La primera vez, MineroXMR **descarga XMRig** (verificando su firma) y empieza
   a minar.

> **Antivirus:** muchos antivirus marcan XMRig como «riesgo» porque el malware de
> criptominería lo abusa. El programa es legítimo y de código abierto. Si tu
> antivirus lo borra o bloquea, añade una **excepción** para la carpeta de
> MineroXMR, o descarga XMRig tú mismo de <https://xmrig.com/download> e indica su
> ruta en Configuración → Motor XMRig.

Para que arranque solo al encender el equipo, actívalo en
**Configuración → Funcionamiento continuo**.

### Más velocidad: páginas grandes (opcional, Windows)

RandomX va bastante más rápido con las **«páginas grandes»** de memoria, pero
Windows solo las permite con permisos de administrador. Para aprovecharlas, abre
**`Iniciar-MineroXMR-Windows-ADMIN.bat`** en lugar del lanzador normal: Windows
pedirá confirmación (aviso de Control de cuentas) y XMRig las activará. La primera
vez Windows puede pedirte **cerrar sesión y volver a entrar** para que el permiso
surta efecto. Si prefieres no dar permisos de administrador, el lanzador normal
funciona igual, solo un poco más lento.

---

## Comandos de terminal (opcional)

```bash
python -m monero                       # abre el panel y empieza a minar
python -m monero iniciar --sin-panel   # solo terminal (servidores sin pantalla)
python -m monero configurar            # asistente de configuración en la terminal
python -m monero calculadora           # estima ganancias y costo de luz
python -m monero prueba                # autodiagnóstico (dirección, Keccak, XMRig)
python -m monero prueba --descargar    # descarga y verifica XMRig ahora
python -m monero autoinicio activar    # arrancar solo al encender el equipo
```

---

## Cómo funciona por dentro

```
        ┌──────────────── Panel web (127.0.0.1) ────────────────┐
        │   estado · gráfico · configuración · calculadora       │
        └───────────────────────▲───────────────────────────────┘
                                │ API JSON con token
┌──────────┐  config.json  ┌────┴─────┐   lanza/supervisa   ┌───────────────┐
│  Pool    │◄─────────────►│  Motor   │────────────────────►│     XMRig     │
│ (Monero) │  (lo maneja   │ (Python) │◄── API HTTP local ──│ (RandomX, CPU)│
└──────────┘    XMRig)     │ pausa,   │   /2/summary,       └───────────────┘
                           │ reinicia │   /json_rpc pause/resume
                           └──────────┘
```

- **`xmrig.py`:** descarga verificada (SHA-256) de XMRig, genera su `config.json`,
  lo lanza y habla con su API HTTP (estadísticas y pausa/reanudar).
- **`motor.py`:** supervisa XMRig (lo reinicia si se cae), aplica protecciones por
  temperatura y horario (pausa/reanuda por API, sin reiniciar), y lleva las
  estadísticas. La batería y la pausa «mientras usas el equipo» las hace XMRig.
- **`direcciones.py`:** valida direcciones de Monero (Base58 de CryptoNote +
  Keccak-256), sin librerías externas.
- **`sistema.py`:** batería, temperatura, inactividad y bloqueo de suspensión.
- **`autoinicio.py`:** arranque automático (Windows, macOS, Linux), visible y
  reversible, sin permisos de administrador.
- **`rentabilidad.py`:** calculadora con datos en vivo (dificultad de la red y
  precio del XMR) y respaldo sin conexión.
- **`panel.py` / `configuracion.py` / `estadisticas.py`:** panel web local seguro,
  configuración validada con guardado atómico y estadísticas persistentes.

El **núcleo (este programa) no necesita librerías externas**: solo la biblioteca
estándar de Python 3.9+. Lo único que se descarga aparte es **XMRig** (el motor),
verificado por SHA-256.

---

## Pruebas

```bash
python -m pytest tests/
```

Las pruebas validan Keccak-256 y las direcciones de Monero, la generación de la
configuración de XMRig y el parseo de su API, y ejecutan el **motor de punta a
punta** contra un XMRig *falso* (`tests/fake_xmrig.py`) que imita su API HTTP: se
comprueba que mina, acumula acciones, pausa/reanuda y se reinicia solo si el
proceso se cae.

---

## Avisos

- Mina solo en equipos que sean tuyos o donde tengas permiso explícito. Minar en
  equipos ajenos sin permiso es ilegal.
- Vigila la temperatura y el consumo, sobre todo en portátiles.
- Cuidado con la «minería en la nube» que promete ganancias fijas: la mayoría son
  estafas.
