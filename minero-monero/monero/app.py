"""Punto de entrada: comandos de MineroXMR.

    python -m monero                     abre el panel y empieza a minar
    python -m monero iniciar             igual que el anterior (con opciones)
    python -m monero configurar          asistente de configuración en la terminal
    python -m monero calculadora         ¿cuánto puedo ganar con mi equipo?
    python -m monero prueba              autodiagnóstico (dirección, XMRig)
    python -m monero prueba --descargar  descarga y verifica XMRig
    python -m monero autoinicio activar  arrancar solo al encender el equipo
"""

from __future__ import annotations

import argparse
import logging
import logging.handlers
import os
import signal
import sys
import threading
import time
import webbrowser

from . import APP_NAME, __version__, autoinicio
from .configuracion import ConfigError, ConfigStore, POOLS_PREDEFINIDOS, data_dir
from .direcciones import validar_direccion
from .estadisticas import Stats
from .rentabilidad import calculate, format_hashrate, network_data

log = logging.getLogger("monero")

_EST_HASHRATE_POR_HILO = 400.0  # H/s por hilo, estimación conservadora para RandomX


def _ensure_streams() -> None:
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

    root = logging.getLogger("monero")
    root.setLevel(logging.DEBUG if verbose else logging.INFO)
    root.handlers.clear()
    log_dir = data_dir() / "registros"
    log_dir.mkdir(parents=True, exist_ok=True)
    file_handler = logging.handlers.RotatingFileHandler(
        log_dir / "mineroxmr.log", maxBytes=1_000_000, backupCount=5, encoding="utf-8")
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
        threading.Thread(target=_safe_start, args=(miner,), daemon=True).start()
    elif not validar_direccion(cfg["direccion"]).valida:
        log.info("Falta tu dirección de Monero: complétala en el panel para empezar a minar.")
        if args.sin_panel:
            log.error("Usa 'python -m monero configurar' para indicar tu dirección.")
            return 2

    last_print = 0.0
    try:
        while not quit_event.wait(1.0):
            if args.sin_panel and time.time() - last_print >= 15:
                last_print = time.time()
                status = miner.status()
                sesion = status["sesion"]
                print(f"[{status['estado']}] {format_hashrate(status['hashrate'])} · "
                      f"aceptadas {sesion['aceptadas']} · {status['motivo']}")
    finally:
        log.info("Cerrando %s…", APP_NAME)
        miner.shutdown()
        if server:
            server.stop()
    return 0


def _safe_start(miner) -> None:
    from .motor import MinerError
    try:
        miner.start()
    except MinerError as exc:
        log.error("%s", exc)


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
    print(f"\n=== Configuración de {APP_NAME} (minero de Monero) ===\n")
    print("1) Tu dirección de Monero (empieza por 4… y tiene 95 caracteres).")
    while True:
        address = _ask("   Dirección", cfg["direccion"])
        result = validar_direccion(address)
        print(f"   → {result.mensaje}")
        if result.valida:
            break
        if not address:
            break

    print("\n2) Pool de Monero:")
    for i, pool in enumerate(POOLS_PREDEFINIDOS, 1):
        print(f"   {i}) {pool['nombre']}  ({pool['url']})")
    print(f"   {len(POOLS_PREDEFINIDOS) + 1}) Otro (escribir servidor:puerto)")
    choice = _ask("   Opción", "1")
    pools = [dict(p) for p in POOLS_PREDEFINIDOS]
    if choice.isdigit() and 1 <= int(choice) <= len(POOLS_PREDEFINIDOS):
        first = pools.pop(int(choice) - 1)
        pools.insert(0, first)
    elif choice.isdigit() and int(choice) == len(POOLS_PREDEFINIDOS) + 1:
        url = _ask("   Servidor del pool (ej. pool.supportxmr.com:3333)")
        pools.insert(0, {"nombre": "Pool personalizado", "url": url, "tls": False, "contrasena": "x"})

    intensity = _ask("\n3) Intensidad en % de la CPU (10–100; menos = más fresca)", str(cfg["intensidad"]))
    try:
        cfg = store.update({"direccion": address, "pools": pools, "intensidad": intensity})
    except ConfigError as exc:
        print(f"\nNo se pudo guardar: {exc}")
        return 1

    auto = _ask("\n4) ¿Iniciar automáticamente al encender el equipo? (s/n)",
                "s" if autoinicio.is_enabled() else "n")
    if auto.lower().startswith("s"):
        print(f"   Inicio automático activado ({autoinicio.enable()}).")
    elif autoinicio.is_enabled():
        autoinicio.disable()
        print("   Inicio automático desactivado.")

    print(f"\nListo. Configuración guardada en {store.path}")
    print("Ejecuta 'python -m monero' para abrir el panel y empezar.\n")
    return 0


# ============================================================================ calculadora

def cmd_calculadora(args) -> int:
    store = ConfigStore()
    cfg = store.get()
    hashrate = args.hashrate
    estimado = False
    if not hashrate:
        hashrate = (os.cpu_count() or 2) * _EST_HASHRATE_POR_HILO * cfg["intensidad"] / 100.0
        estimado = True
    print("Consultando datos actuales de la red de Monero…")
    net = network_data()
    watts = args.watts if args.watts is not None else cfg["consumo_watts"]
    kwh = args.kwh if args.kwh is not None else cfg["precio_kwh"]
    r = calculate(hashrate, watts, kwh, net, cfg["moneda"])
    cur = r["moneda"]
    print(f"""
=== ¿Cuánto puedo ganar con Monero? ===
Fuente de datos: {net['fuente']}{'  (¡aproximados!)' if net.get('aproximado') else ''}

Tu velocidad:                {format_hashrate(r['hashrate'])}{'  (estimada; mídela minando)' if estimado else ''}
Velocidad de toda la red:    {format_hashrate(r['hashrate_red'])}
Precio del XMR:              {r['precio_xmr']:.2f} {cur}
Recompensa por bloque:       {r['recompensa_bloque_xmr']:.3f} XMR

Producción estimada:         {r['xmr_por_dia']:.6f} XMR/día  ≈ {r['ingreso_dia']:.4f} {cur}/día
                             {r['xmr_por_mes']:.5f} XMR/mes ≈ {r['ingreso_mes']:.2f} {cur}/mes
Costo de electricidad:       {r['costo_electricidad_mes']:.2f} {cur}/mes ({watts:.0f} W a {kwh:.2f} {cur}/kWh)
Balance:                     {r['balance_mes']:.2f} {cur}/mes

{r['resumen']}
""")
    return 0


# ============================================================================ prueba

def cmd_prueba(args) -> int:
    from . import xmrig as xmrig_mod
    from .direcciones import keccak256
    from .motor import _PROJECT_DIR

    ok = True
    print(f"=== Autodiagnóstico de {APP_NAME} {__version__} ===\n")
    print(f"Python {sys.version.split()[0]} en {sys.platform}, {os.cpu_count()} CPU(s)")

    good = keccak256(b"").hex() == "c5d2460186f7233c927e7db2dcc703c0e500b653ca82273b7bfad8045d85a470"
    ok &= good
    print(f"[{'OK' if good else 'FALLO'}] Keccak-256 (para validar direcciones)")

    donacion = ("44AFFq5kSiGBoZ4NMDwYtN18obc8AemS33DBLWs3H7otXft3XjrpDtQGv7SqSsaBYBb98"
                "uNbr2VBBEt7f2wfn3RVGQBEP3A")
    manipulada = donacion[:50] + ("B" if donacion[50] != "B" else "C") + donacion[51:]
    good = validar_direccion(donacion).valida and not validar_direccion(manipulada).valida
    ok &= good
    print(f"[{'OK' if good else 'FALLO'}] Validación de direcciones de Monero")

    cfg = ConfigStore().get()
    binary = xmrig_mod.locate_binary(cfg, data_dir(), _PROJECT_DIR)
    if binary:
        print(f"[OK] XMRig encontrado: {binary}")
    elif args.descargar:
        print(f"\nDescargando XMRig {cfg['xmrig_version']} (se verifica su firma SHA-256)…")
        try:
            path = xmrig_mod.download_binary(cfg, data_dir(), progress=lambda m: print("  ", m))
            print(f"[OK] XMRig instalado en {path}")
        except xmrig_mod.XmrigError as exc:
            ok = False
            print(f"[FALLO] {exc}")
    else:
        print("[info] XMRig aún no está instalado. Se descargará (verificado) al empezar a minar, "
              "o usa 'python -m monero prueba --descargar' para instalarlo ahora.")

    print("\nResultado:", "todo correcto ✔" if ok else "hay problemas ✘")
    return 0 if ok else 1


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
    parser = argparse.ArgumentParser(prog="python -m monero",
                                     description=f"{APP_NAME}: minero de Monero (XMR) para CPU con panel web.")
    parser.add_argument("--version", action="version", version=f"{APP_NAME} {__version__}")
    sub = parser.add_subparsers(dest="comando")

    p = sub.add_parser("iniciar", help="abrir el panel y minar (opción por defecto)")
    p.add_argument("--puerto", type=int, help="puerto del panel web (por defecto 8550)")
    p.add_argument("--sin-navegador", action="store_true", help="no abrir el navegador")
    p.add_argument("--sin-panel", action="store_true", help="solo terminal, sin panel web")
    p.add_argument("--no-minar", action="store_true", help="abrir el panel sin empezar a minar")
    p.add_argument("--detallado", action="store_true", help="registro detallado (depuración)")

    sub.add_parser("configurar", help="asistente de configuración en la terminal")

    p = sub.add_parser("calculadora", help="estimar ganancias y costos")
    p.add_argument("--hashrate", type=float, help="velocidad en H/s (si no, se estima)")
    p.add_argument("--watts", type=float, help="consumo extra del equipo al minar")
    p.add_argument("--kwh", type=float, help="precio de la electricidad por kWh")

    p = sub.add_parser("prueba", help="autodiagnóstico")
    p.add_argument("--descargar", action="store_true", help="descargar y verificar XMRig ahora")

    p = sub.add_parser("autoinicio", help="iniciar automáticamente con el equipo")
    p.add_argument("accion", choices=["activar", "desactivar", "estado"])
    return parser


def main(argv=None) -> int:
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
