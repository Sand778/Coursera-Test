# MineroETC ⛏️ (Ethereum Classic)

Minero de **Ethereum Classic (ETC)** para computadoras con **tarjeta gráfica**
(Windows y Linux), con un panel web en español, fácil de usar, que por dentro usa
**lolMiner** —un minero de Etchash muy eficiente— y lo descarga, configura y
supervisa por ti.

![Estado: estable](https://img.shields.io/badge/estado-estable-brightgreen) ![Python 3.9+](https://img.shields.io/badge/python-3.9%2B-blue) ![Motor: lolMiner](https://img.shields.io/badge/motor-lolMiner-orange) ![GPU Etchash](https://img.shields.io/badge/minado-GPU%20(Etchash)-blueviolet)

---

## Antes de nada: la respuesta honesta

**¿Qué hardware necesito para minar Ethereum Classic?**
ETC usa el algoritmo **Etchash**, que carga un archivo **DAG** en la memoria de la
tarjeta gráfica. Ese DAG ya pesa **más de 4 GB y crece con el tiempo**, así que
hoy necesitas una **GPU con más de 5 GB de memoria**.

> ⚠️ Una tarjeta de **4 GB (como una GTX 1050 Ti) ya NO puede minar ETC**: el DAG
> no le cabe y lolMiner no arrancará esa moneda. No es un fallo del programa, es un
> límite del algoritmo. **El minado por CPU tampoco es viable** para ETC.

**¿Voy a ganar dinero?**
Con una GPU adecuada recibes pagos pequeños pero **constantes** del pool, en
proporción a tu velocidad. Depende mucho del precio del ETC y del costo de tu
electricidad; a veces la luz cuesta más de lo que se gana. La **calculadora**
incluida muestra los números de tu equipo con datos actuales de la red.

**¿Puedo minar con la computadora apagada?**
**No.** Minar es hacer cálculos y una computadora apagada no calcula. Lo que sí
hace MineroETC: arranca solo al encender el equipo, evita que se suspenda mientras
mina, y lolMiner se reconecta solo al pool (con uno de respaldo).

---

## Qué hace MineroETC

- **Usa lolMiner como motor** (Etchash en GPU). Lo **descarga desde su GitHub
  oficial por HTTPS** y te muestra su firma SHA-256 (puedes exigir una firma
  concreta para verificación estricta), o puedes indicar la ruta de un lolMiner
  que ya tengas.
- **Arma su configuración por ti** a partir de tu dirección, el pool y tus ajustes.
- **Panel web en español** con velocidad en tiempo real, acciones aceptadas,
  ganancia estimada, temperatura y consumo de la GPU, y estado del pool.
- **Protecciones:** límite de temperatura (lolMiner detiene la GPU y la reanuda),
  horario, y modo de eficiencia o rendimiento.
- **Valida tu dirección de ETC** (formato 0x + suma de comprobación EIP-55).
- **Seguridad:** el panel y la API de lolMiner escuchan solo en `127.0.0.1`.

---

## Cómo empezar (Windows)

1. Instala **Python 3.9 o superior** desde [python.org](https://www.python.org/downloads/)
   (marca «Add python.exe to PATH»).
2. Descomprime `MineroETC.zip` y haz doble clic en **`Iniciar-MineroETC-Windows.bat`**
   (en Linux, `Iniciar-MineroETC-Linux.sh`).
3. Se abrirá el panel en tu navegador. Pega la **dirección de tu monedero de ETC**
   (empieza por 0x) y pulsa «Guardar y empezar».
4. La primera vez, MineroETC **descarga lolMiner** y empieza a minar.

> **Antivirus:** muchos antivirus marcan los mineros como «riesgo» porque el
> malware los abusa. lolMiner es legítimo. Si tu antivirus lo borra o bloquea,
> añade una **excepción** para la carpeta de MineroETC, o descarga lolMiner tú
> mismo de <https://lolminer.site> e indica su ruta en Configuración → Motor lolMiner.

---

## Comandos de terminal (opcional)

```bash
python -m etc                       # abre el panel y empieza a minar
python -m etc iniciar --sin-panel   # solo terminal
python -m etc configurar            # asistente de configuración en la terminal
python -m etc calculadora           # estima ganancias y costo de luz
python -m etc prueba                # autodiagnóstico (dirección, lolMiner)
python -m etc prueba --descargar    # descarga lolMiner ahora
python -m etc autoinicio activar    # arrancar solo al encender el equipo
```

---

## Cómo funciona por dentro

```
        ┌──────────────── Panel web (127.0.0.1) ────────────────┐
        │   estado · gráfico · configuración · calculadora       │
        └───────────────────────▲───────────────────────────────┘
                                │ API JSON con token
┌──────────┐   argumentos  ┌────┴─────┐   lanza/supervisa   ┌───────────────┐
│  Pool    │◄─────────────►│  Motor   │────────────────────►│   lolMiner    │
│ (ETC)    │  (lo maneja   │ (Python) │◄── API HTTP local ──│ (Etchash, GPU)│
└──────────┘   lolMiner)   │ pausa,   │   estadísticas      └───────────────┘
                           │ reinicia │
                           └──────────┘
```

- **`lolminer.py`:** descarga lolMiner (con firma SHA-256), arma sus argumentos
  (`--algo ETCHASH --pool --user --apiport --tls --devices --tstop`), lo lanza y
  lee su API HTTP.
- **`motor.py`:** supervisa y reinicia lolMiner, pausa/reanuda (manual y por
  horario) deteniendo y relanzando el proceso (lolMiner no tiene API de pausa; la
  temperatura la gestiona lolMiner con `--tstop`), y lleva las estadísticas.
- **`direcciones.py`:** valida direcciones de ETC (0x + 40 hex) con la suma de
  comprobación **EIP-55** (Keccak-256), sin librerías externas.
- **`rentabilidad.py`:** calculadora con datos en vivo (velocidad de la red y
  precio del ETC) y respaldo sin conexión.
- **`panel.py` / `configuracion.py` / `estadisticas.py` / `sistema.py` /
  `autoinicio.py`:** panel web local seguro, configuración validada, estadísticas,
  integración con el sistema y arranque automático.

El **núcleo no necesita librerías externas** (solo la biblioteca estándar de
Python 3.9+). Lo único que se descarga aparte es **lolMiner** (el motor).

---

## Pruebas

```bash
python -m pytest tests/
```

Validan Keccak-256 y las direcciones EIP-55, la construcción de los argumentos de
lolMiner y el parseo de su API, y ejecutan el **motor de punta a punta** contra un
lolMiner *falso* (`tests/fake_lolminer.py`): se comprueba que mina, acumula
acciones, lee temperatura y número de GPUs, pausa/reanuda y se reinicia si el
proceso se cae.

---

## Avisos

- Mina solo en equipos tuyos o donde tengas permiso explícito.
- Vigila la temperatura y el consumo de la GPU; asegura buena ventilación.
- Cuidado con la «minería en la nube» que promete ganancias fijas: la mayoría son estafas.
