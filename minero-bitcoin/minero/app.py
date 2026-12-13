"""Punto de entrada: comandos de MineroBTC.

    python -m minero                     abre el panel y empieza a minar
    python -m minero iniciar             igual que el anterior (con opciones)
    python -m minero configurar          asistente de configuración en la terminal
    python -m minero calculadora         ¿cuánto puedo ganar con mi equipo?
    python -m minero prueba              autodiagnóstico y prueba de velocidad
    python -m minero autoinicio activar  arrancar solo al encender el equipo
"""

from __future__ import annotations

import argparse
import logging
import logging.handlers
import multiprocessing as mp
import os
import signal
import sys
import threading
import time
import webbrowser

from . import APP_NAME, __version__, autoinicio
from .configuracion import POOLS_PREDEFINIDOS, ConfigError, ConfigStore, data_dir
from .direcciones import validar_direccion
from .estadisticas import Stats
from .rentabilidad import calculate, format_hashrate, network_data

log = logging.getLogger("minero")


def _ensure_streams() -> None:
    """Con pythonw.exe (sin consola) stdout/stderr son None: se redirigen a la nada."""
    if sys.stdout is None:
        sys.stdout = open(os.devnull, "w", encoding="utf-8")  # noqa: SIM115
    if sys.stderr is None:
        sys.stderr = open(os.devnull, "w", encoding="utf-8")  # noqa: SIM115
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding="utf-8", errors="replace")
        except (AttributeError, ValueError):
            pass


def setup_logging(verbose: bool = False):
    from .panel import MemoryLogHandler

    root = logging.getLogger("minero")
    root.setLevel(logging.DEBUG if verbose else logging.INFO)
    root.handlers.clear()
    log_dir = data_dir() / "registros"
    log_dir.mkdir(parents=True, exist_ok=True)
    file_handler = logging.handlers.RotatingFileHandler(
        log_dir / "minero.log", maxBytes=1_000_000, backupCount=5, encoding="utf-8")
    file_handler.setFormatter(logging.Formatter("%(asctime)s %(levelname)-8s %(name)s: %(message)s"))
    root.addHandler(file_handler)
    console = logging.StreamHandler(sys.stdout)
    console.setFormatter(logging.Formatter("%(asctime)s  %(message)s", "%H:%M:%S"))
    root.addHandler(console)
    memory = MemoryLogHandler()
    root.addHandler(memory)
    return memory


# ============================================================================ iniciar

def cmd_iniciar(args) -> int:
    from .motor import Miner, MinerError
    from .panel import PanelServer, wait_for_ping

    memory = setup_logging(args.detallado)
    store = ConfigStore()
    cfg = store.get()
    base_port = args.puerto or cfg["puerto_panel"]

    if not args.sin_panel and wait_for_ping(base_port):
        url = f"http://127.0.0.1:{base_port}/"
        print(f"{APP_NAME} ya está funcionando. Abriendo el panel: {url}")
        if not args.sin_navegador:
            webbrowser.open(url)
        return 0

    log.info("%s %s · datos en %s", APP_NAME, __version__, data_dir())
    stats = Stats(data_dir() / "estadisticas.json")
    miner = Miner(store, stats)
    quit_event = threading.Event()

    def request_quit(*_):
        quit_event.set()

    for sig in (signal.SIGINT, signal.SIGTERM):
        try:
            signal.signal(sig, request_quit)
        except (ValueError, OSError):
            pass

    server = None
    if not args.sin_panel:
        for port in range(base_port, base_port + 10):
            try:
                server = PanelServer(miner, store, port, memory, on_quit=request_quit)
                break
            except OSError:
                if wait_for_ping(port):
                    print(f"{APP_NAME} ya está funcionando en el puerto {port}.")
                    if not args.sin_navegador:
                        webbrowser.open(f"http://127.0.0.1:{port}/")
                    return 0
        if server is None:
            log.error("No se encontró un puerto libre para el panel (%d–%d).", base_port, base_port + 9)
            return 1
        server.start()
        if not args.sin_navegador:
            threading.Timer(0.8, webbrowser.open, args=(server.url,)).start()
        print(f"\n  Panel de {APP_NAME}: {server.url}\n  (Ctrl+C para salir)\n")

    if cfg["minar_al_abrir"] and validar_direccion(cfg["direccion"]).valida and not args.no_minar:
        try:
            miner.start()
        except MinerError as exc:
            log.error("%s", exc)
    elif not validar_direccion(cfg["direccion"]).valida:
        log.info("Falta tu dirección de Bitcoin: complétala en el panel para empezar a minar.")
        if args.sin_panel:
            log.error("Usa 'python -m minero configurar' para indicar tu dirección.")
            return 2

    last_print = 0.0
    try:
        while not quit_event.wait(1.0):
            if args.sin_panel and time.time() - last_print >= 15:
                last_print = time.time()
                status = miner.status()
                sesion = status["sesion"]
                print(f"[{status['estado']}] {format_hashrate(status['hashrate'])} · "
                      f"aceptadas {sesion['aceptadas']} · rechazadas {sesion['rechazadas']} · "
                      f"mejor dificultad {sesion['mejor_dificultad']:.4g} · {status['motivo']}")
    finally:
        log.info("Cerrando %s…", APP_NAME)
        miner.shutdown()
        if server:
            server.stop()
    return 0


# ============================================================================ configurar

def _ask(prompt: str, default: str = "") -> str:
    suffix = f" [{default}]" if default else ""
    try:
        answer = input(f"{prompt}{suffix}: ").strip()
    except EOFError:
        answer = ""
    return answer or default


def cmd_configurar(_args) -> int:
    setup_logging()
    store = ConfigStore()
    cfg = store.get()
    print(f"\n=== Configuración de {APP_NAME} ===\n")
    print("1) Tu dirección de Bitcoin (la de tu billetera; ahí llegaría el premio).")
    while True:
        address = _ask("   Dirección", cfg["direccion"])
        result = validar_direccion(address)
        print(f"   → {result.mensaje}")
        if result.valida:
            break

    print("\n2) Pool de minería:")
    for i, pool in enumerate(POOLS_PREDEFINIDOS, 1):
        print(f"   {i}) {pool['nombre']}  ({pool['url']})")
    print(f"   {len(POOLS_PREDEFINIDOS) + 1}) Otro (escribir la dirección)")
    choice = _ask("   Opción", "1")
    pools = [dict(p) for p in POOLS_PREDEFINIDOS]
    if choice.isdigit() and 1 <= int(choice) <= len(POOLS_PREDEFINIDOS):
        first = pools.pop(int(choice) - 1)
        pools.insert(0, first)
    elif choice.isdigit() and int(choice) == len(POOLS_PREDEFINIDOS) + 1:
        url = _ask("   URL del pool (ej. stratum+tcp://pool.ejemplo.com:3333)")
        pools.insert(0, {"nombre": "Pool personalizado", "url": url, "contrasena": "x"})

    cpus = os.cpu_count() or 1
    threads = _ask(f"\n3) Hilos de CPU a usar (1–{cpus})", str(cfg["hilos"]))
    intensity = _ask("4) Intensidad en % (10–100; menos = PC más fresca y silenciosa)",
                     str(cfg["intensidad"]))
    try:
        cfg = store.update({"direccion": address, "pools": pools, "hilos": threads,
                            "intensidad": intensity})
    except ConfigError as exc:
        print(f"\nNo se pudo guardar: {exc}")
        return 1

    auto = _ask("\n5) ¿Iniciar automáticamente al encender el equipo? (s/n)",
                "s" if autoinicio.is_enabled() else "n")
    if auto.lower().startswith("s"):
        print(f"   Inicio automático activado ({autoinicio.enable()}).")
    elif autoinicio.is_enabled():
        autoinicio.disable()
        print("   Inicio automático desactivado.")

    print(f"\nListo. Configuración guardada en {store.path}")
    print("Ejecuta 'python -m minero' para abrir el panel y empezar.\n")
    return 0


# ============================================================================ calculadora

def cmd_calculadora(args) -> int:
    from .trabajador import benchmark

    store = ConfigStore()
    cfg = store.get()
    hashrate = args.hashrate
    if not hashrate:
        print(f"Midiendo la velocidad de tu equipo con {cfg['hilos']} hilo(s) (5 s)…")
        hashrate = benchmark(cfg["hilos"], 5.0)
    print("Consultando datos actuales de la red de Bitcoin…")
    net = network_data()
    watts = args.watts if args.watts is not None else cfg["consumo_watts"]
    kwh = args.kwh if args.kwh is not None else cfg["precio_kwh"]
    r = calculate(hashrate, watts, kwh, net, cfg["moneda"])
    cur = r["moneda"]
    asic = r["veces_mas_rapido_un_asic"] or 0
    share = r["fraccion_de_la_red"]
    print(f"""
=== ¿Cuánto puedo ganar? ===
Fuente de datos de la red: {net['fuente']}{'  (¡aproximados!)' if net.get('aproximado') else ''}

Tu velocidad:                {format_hashrate(r['hashrate'])}
Velocidad de toda la red:    {format_hashrate(r['hashrate_red'])}
Tu parte de la red:          {f"1 parte de {_es(1 / share)}" if share else "0"}
Un minero ASIC moderno es:   {_es(asic)} veces más rápido que tu equipo

Premio por bloque:           {_es(r['recompensa_bloque_btc'], 4)} BTC ≈ {_es(r['premio_si_encuentras_bloque'])} {cur}
Probabilidad de bloque hoy:  {_probability(r['probabilidad_bloque_dia'])}
Probabilidad en un año:      {_probability(r['probabilidad_bloque_anio'])}
Tiempo promedio por bloque:  {r['tiempo_promedio_texto']}

Ingreso esperado (promedio): {_es(r['ingreso_esperado_mes'], 10)} {cur}/mes
Costo de electricidad:       {_es(r['costo_electricidad_mes'], 2)} {cur}/mes ({_es(watts)} W a {_es(kwh, 2)} {cur}/kWh)
Balance:                     {_es(r['balance_mes'], 2)} {cur}/mes

{r['resumen']}
""")
    return 0


def _es(value: float, decimals: int = 0) -> str:
    """Número con formato español: 1.234.567,89."""
    text = f"{value:,.{decimals}f}"
    return text.replace(",", "X").replace(".", ",").replace("X", ".")


def _probability(p: float) -> str:
    if p <= 0:
        return "0"
    if p >= 0.01:
        return f"{_es(p * 100, 1)} %"
    return f"1 entre {_es(1 / p)}"


# ============================================================================ prueba

def cmd_prueba(args) -> int:
    from .bitcoin import display_hash, dsha256
    from .trabajador import benchmark

    ok = True
    print(f"=== Autodiagnóstico de {APP_NAME} {__version__} ===\n")
    print(f"Python {sys.version.split()[0]} en {sys.platform}, {os.cpu_count()} CPU(s)")
    import struct

    genesis = (struct.pack("<I", 1) + bytes(32)
               + bytes.fromhex("4a5e1e4baab89f3a32518a88c31bc87f618f76673e2cc77ab2127b7afdeda33b")[::-1]
               + struct.pack("<III", 1231006505, 0x1D00FFFF, 2083236893))
    expected = "000000000019d6689c085ae165831e934ff763ae46a2a6c172b3f1b60a8ce26f"
    good = display_hash(dsha256(genesis)) == expected
    ok &= good
    print(f"[{'OK' if good else 'FALLO'}] Hash del bloque génesis de Bitcoin")

    good = validar_direccion("1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNa").valida and not \
        validar_direccion("1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNb").valida
    ok &= good
    print(f"[{'OK' if good else 'FALLO'}] Validación de direcciones")

    cfg = ConfigStore().get()
    print("\nMidiendo velocidad…")
    single = benchmark(1, 3.0)
    print(f"  1 hilo:  {format_hashrate(single)}")
    if cfg["hilos"] > 1:
        multi = benchmark(cfg["hilos"], 4.0)
        print(f"  {cfg['hilos']} hilos: {format_hashrate(multi)}")

    if args.gpu:
        ok &= _gpu_test(cfg)
    else:
        from . import gpu
        if gpu.is_available():
            devs = gpu.list_devices()
            print(f"\nGPU: {len(devs)} dispositivo(s) OpenCL disponible(s) "
                  f"(usa 'prueba --gpu' para probarlos).")
        else:
            print("\nGPU: no disponible (la minería por CPU funciona igual; la GPU es opcional).")

    if args.conexion:
        ok &= _connection_test(cfg)
    print("\nResultado:", "todo correcto ✔" if ok else "hay problemas ✘")
    return 0 if ok else 1


def _gpu_test(cfg: dict) -> bool:
    """Prueba la minería por GPU: lista dispositivos, compila el kernel y verifica
    que los candidatos que reporta la GPU son correctos (recalculándolos con hashlib)."""
    import hashlib
    import struct
    import time as _time

    from . import gpu

    print("\n=== Prueba de GPU (tarjeta gráfica) ===")
    if not gpu.is_available():
        print("GPU: no disponible —", gpu.unavailable_reason())
        print("     La minería por CPU funciona igual; la GPU es opcional, así que esto NO es un fallo.")
        return True

    devices = gpu.list_devices()
    print("Dispositivos OpenCL encontrados:")
    for d in devices:
        print(f"   [{d['indice']}] {d['nombre']} — {d['tipo']}, {d['memoria_mb']} MB, "
              f"{d['unidades']} unidades de cómputo")
    device = gpu.pick_device(devices, cfg.get("gpu_dispositivo"))
    print(f"Usando: {device['nombre']}")

    try:
        miner = gpu.GpuMiner(device)
    except Exception as exc:  # noqa: BLE001
        print(f"[FALLO] No se pudo compilar o iniciar el kernel OpenCL: {exc}")
        return False

    prefix = bytes(range(76))
    miner.set_midstate(gpu.sha256_midstate(prefix[:64]))
    tail = struct.unpack(">3I", prefix[64:76])
    batch = 1 << 20
    target = 1 << 244  # fácil: ~256 candidatos esperados en el lote, para la prueba
    miner.set_target(target)

    began = _time.perf_counter()
    candidates, top64 = miner.run_batch(tail, 0, batch)
    elapsed = max(_time.perf_counter() - began, 1e-6)

    # Soundness: cada candidato de la GPU debe superar la verificación con hashlib.
    bad = 0
    for nonce in candidates:
        digest = hashlib.sha256(hashlib.sha256(prefix + struct.pack("<I", nonce)).digest()).digest()
        if int.from_bytes(digest, "little") > target:
            bad += 1
    good = bad == 0 and len(candidates) > 0
    print(f"[{'OK' if good else 'FALLO'}] El kernel encontró {len(candidates)} candidatos; "
          f"{len(candidates) - bad} verificados correctos con hashlib.")
    from .rentabilidad import format_hashrate
    print(f"   Velocidad de la GPU en la prueba: {format_hashrate(batch / elapsed)} "
          f"(en tu tarjeta real será mucho mayor que en este entorno de prueba).")
    print(f"   Mejor dificultad del lote: {gpu.top64_to_difficulty(top64):.4g}")
    return good


def _connection_test(cfg: dict) -> bool:
    from .configuracion import build_pools
    from .stratum import StratumClient

    address = cfg["direccion"] if validar_direccion(cfg["direccion"]).valida else \
        "bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq"
    cfg = dict(cfg, direccion=address)
    all_ok = True
    for pool in build_pools(cfg):
        got_job = threading.Event()
        client = StratumClient([pool], on_job=lambda job: got_job.set(),
                               on_share_result=lambda *a: None)
        print(f"\nProbando {pool.nombre} ({pool.url})…")
        client.start()
        success = got_job.wait(20)
        client.stop()
        status = "OK" if success else "FALLO"
        detail = f"autorizado, dificultad {client.difficulty:g}" if success else client.state_detail
        print(f"[{status}] {detail}")
        all_ok &= success
    return all_ok


# ============================================================================ autoinicio

def cmd_autoinicio(args) -> int:
    if args.accion == "activar":
        print(f"Inicio automático activado: {autoinicio.enable()}")
    elif args.accion == "desactivar":
        autoinicio.disable()
        print("Inicio automático desactivado.")
    else:
        info = autoinicio.describe()
        print("Inicio automático:", "ACTIVADO" if info["activo"] else "desactivado")
        for path in info["archivos"]:
            print("  ", path)
    return 0


# ============================================================================ main

def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(prog="python -m minero",
                                     description=f"{APP_NAME}: minero de Bitcoin para CPU con panel web.")
    parser.add_argument("--version", action="version", version=f"{APP_NAME} {__version__}")
    sub = parser.add_subparsers(dest="comando")

    p = sub.add_parser("iniciar", help="abrir el panel y minar (opción por defecto)")
    p.add_argument("--puerto", type=int, help="puerto del panel web (por defecto 8547)")
    p.add_argument("--sin-navegador", action="store_true", help="no abrir el navegador")
    p.add_argument("--sin-panel", action="store_true", help="solo terminal, sin panel web")
    p.add_argument("--no-minar", action="store_true", help="abrir el panel sin empezar a minar")
    p.add_argument("--detallado", action="store_true", help="registro detallado (depuración)")

    sub.add_parser("configurar", help="asistente de configuración en la terminal")

    p = sub.add_parser("calculadora", help="estimar ganancias y costos")
    p.add_argument("--hashrate", type=float, help="velocidad en H/s (si no, se mide)")
    p.add_argument("--watts", type=float, help="consumo extra del equipo al minar")
    p.add_argument("--kwh", type=float, help="precio de la electricidad por kWh")

    p = sub.add_parser("prueba", help="autodiagnóstico y prueba de velocidad")
    p.add_argument("--conexion", action="store_true", help="probar también la conexión con los pools")
    p.add_argument("--gpu", action="store_true", help="probar la minería por GPU (tarjeta gráfica)")

    p = sub.add_parser("autoinicio", help="iniciar automáticamente con el equipo")
    p.add_argument("accion", choices=["activar", "desactivar", "estado"])
    return parser


def main(argv=None) -> int:
    mp.freeze_support()
    _ensure_streams()
    parser = build_parser()
    args = parser.parse_args(argv)
    if args.comando is None:
        args = parser.parse_args(["iniciar", *(argv or [])])
    handlers = {
        "iniciar": cmd_iniciar,
        "configurar": cmd_configurar,
        "calculadora": cmd_calculadora,
        "prueba": cmd_prueba,
        "autoinicio": cmd_autoinicio,
    }
    try:
        return handlers[args.comando](args)
    except KeyboardInterrupt:
        return 130
