"""Panel web local (http://127.0.0.1:8547) para controlar el minero desde el navegador.

Seguridad:
* Solo escucha en 127.0.0.1: nadie desde otra computadora puede conectarse.
* Cada ejecución genera un token secreto que la página incluye en sus peticiones;
  así otra página web abierta en tu navegador no puede controlar el minero (CSRF).
* Se valida la cabecera Host para bloquear ataques de "DNS rebinding".
* Política de seguridad de contenido (CSP) estricta: sin scripts externos.
"""

from __future__ import annotations

import hmac
import json
import logging
import math
import secrets
import threading
from collections import deque
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlsplit

from . import APP_NAME, __version__, autoinicio
from .configuracion import POOLS_PREDEFINIDOS, ConfigError, ConfigStore, data_dir
from .direcciones import validar_direccion
from .motor import Miner, MinerError
from .rentabilidad import calculate, network_data
from .trabajador import benchmark

log = logging.getLogger("minero.panel")

WEB_DIR = Path(__file__).resolve().parent / "web"
_STATIC = {
    "/app.js": ("app.js", "text/javascript; charset=utf-8"),
    "/styles.css": ("styles.css", "text/css; charset=utf-8"),
    "/favicon.svg": ("favicon.svg", "image/svg+xml"),
}
_CSP = ("default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:; "
        "connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'")
_MAX_BODY = 64 * 1024


class MemoryLogHandler(logging.Handler):
    """Guarda las últimas líneas del registro para mostrarlas en el panel."""

    def __init__(self, capacity: int = 400):
        super().__init__()
        self.lines: deque = deque(maxlen=capacity)
        self.setFormatter(logging.Formatter("%(message)s"))

    def emit(self, record: logging.LogRecord) -> None:
        try:
            self.lines.append({"hora": record.created, "nivel": record.levelname,
                               "texto": self.format(record)})
        except Exception:  # noqa: BLE001
            self.handleError(record)


class PanelServer:
    def __init__(self, miner: Miner, config_store: ConfigStore, port: int,
                 log_buffer: MemoryLogHandler, on_quit=None):
        self.miner = miner
        self.config_store = config_store
        self.log_buffer = log_buffer
        self.on_quit = on_quit or (lambda: None)
        self.token = secrets.token_urlsafe(24)
        self.port = port
        self._benchmark_lock = threading.Lock()
        self.httpd = ThreadingHTTPServer(("127.0.0.1", port), self._handler_class())
        self.httpd.daemon_threads = True
        self.port = self.httpd.server_address[1]
        self._thread = threading.Thread(target=self.httpd.serve_forever, name="panel", daemon=True)

    @property
    def url(self) -> str:
        return f"http://127.0.0.1:{self.port}/"

    def start(self) -> None:
        self._thread.start()
        log.info("Panel disponible en %s", self.url)

    def stop(self) -> None:
        self.httpd.shutdown()
        self.httpd.server_close()

    # ------------------------------------------------------------------ manejador HTTP

    def _handler_class(self):
        panel = self

        class Handler(BaseHTTPRequestHandler):
            server_version = f"{APP_NAME}/{__version__}"
            sys_version = ""

            def log_message(self, fmt, *args):  # silencia el registro por petición
                log.debug("panel: " + fmt, *args)

            # ---------------------------------------------------------- utilidades
            def _host_ok(self) -> bool:
                host = (self.headers.get("Host") or "").lower()
                allowed = {f"127.0.0.1:{panel.port}", f"localhost:{panel.port}", f"[::1]:{panel.port}"}
                return host in allowed

            def _token_ok(self) -> bool:
                sent = self.headers.get("X-Minero-Token") or ""
                return hmac.compare_digest(sent.encode(), panel.token.encode())

            def _send(self, status: int, body: bytes, content_type: str, extra: dict | None = None):
                self.send_response(status)
                self.send_header("Content-Type", content_type)
                self.send_header("Content-Length", str(len(body)))
                self.send_header("Cache-Control", "no-store")
                self.send_header("X-Content-Type-Options", "nosniff")
                self.send_header("Referrer-Policy", "no-referrer")
                self.send_header("Content-Security-Policy", _CSP)
                for key, value in (extra or {}).items():
                    self.send_header(key, value)
                self.end_headers()
                if self.command != "HEAD":
                    self.wfile.write(body)

            def _json(self, data, status: int = 200):
                body = json.dumps(_finite(data), ensure_ascii=False, allow_nan=False,
                                  default=_json_default)
                self._send(status, body.encode("utf-8"), "application/json; charset=utf-8")

            def _error(self, message: str, status: int = 400):
                self._json({"ok": False, "error": message}, status)

            def _body(self) -> dict:
                length = int(self.headers.get("Content-Length") or 0)
                if length > _MAX_BODY:
                    raise ValueError("petición demasiado grande")
                raw = self.rfile.read(length) if length else b"{}"
                data = json.loads(raw.decode("utf-8") or "{}")
                if not isinstance(data, dict):
                    raise ValueError("se esperaba un objeto JSON")
                return data

            # ---------------------------------------------------------- GET
            def do_GET(self):  # noqa: N802
                if not self._host_ok():
                    return self._send(HTTPStatus.FORBIDDEN, b"Host no permitido", "text/plain")
                parts = urlsplit(self.path)
                path, query = parts.path, parse_qs(parts.query)
                try:
                    if path in ("/", "/index.html"):
                        html = (WEB_DIR / "index.html").read_text(encoding="utf-8")
                        html = html.replace("{{TOKEN}}", panel.token).replace("{{VERSION}}", __version__)
                        return self._send(200, html.encode("utf-8"), "text/html; charset=utf-8")
                    if path in _STATIC:
                        name, ctype = _STATIC[path]
                        return self._send(200, (WEB_DIR / name).read_bytes(), ctype)
                    if path == "/api/ping":
                        return self._json({"app": APP_NAME, "version": __version__})
                    if not path.startswith("/api/"):
                        return self._send(404, b"No encontrado", "text/plain; charset=utf-8")
                    if not self._token_ok():
                        return self._error("token no válido; recarga la página", 403)
                    return self._api_get(path, query)
                except Exception as exc:  # noqa: BLE001
                    log.exception("Error en el panel")
                    return self._error(f"error interno: {exc}", 500)

            def _api_get(self, path: str, query: dict):
                if path == "/api/estado":
                    history = query.get("historial", ["0"])[0] == "1"
                    return self._json(panel.miner.status(include_history=history))
                if path == "/api/config":
                    return self._json({
                        "config": panel.config_store.get(),
                        "pools_predefinidos": POOLS_PREDEFINIDOS,
                        "autoinicio": autoinicio.describe(),
                        "carpeta_datos": str(data_dir()),
                        "gpu": {
                            "disponible": panel.miner.gpu_available,
                            "dispositivos": panel.miner.gpu_devices,
                            "motivo": panel.miner.gpu_unavailable_reason,
                        },
                    })
                if path == "/api/registro":
                    return self._json({"lineas": list(panel.log_buffer.lines)[-250:]})
                if path == "/api/calculadora":
                    return self._calculator(query)
                return self._error("ruta desconocida", 404)

            def _calculator(self, query: dict):
                cfg = panel.config_store.get()

                def number(key, default):
                    try:
                        return float(query.get(key, [default])[0])
                    except (TypeError, ValueError):
                        return float(default)

                measured = panel.miner.measured_peak or panel.miner.hashrate
                hashrate = number("hashrate", measured or 0)
                network = network_data(force=query.get("forzar", ["0"])[0] == "1")
                if "dificultad" in query:
                    network["dificultad"] = max(1.0, number("dificultad", network["dificultad"]))
                    network["hashrate_red"] = None
                currency = (query.get("moneda", [cfg["moneda"]])[0] or "USD").upper()
                if currency not in ("USD", "EUR"):
                    currency = "USD"
                if "precio" in query:
                    network["precio"] = dict(network["precio"])
                    network["precio"][currency] = max(0.0, number("precio", 0))
                result = calculate(hashrate, number("watts", cfg["consumo_watts"]),
                                   number("kwh", cfg["precio_kwh"]), network, currency)
                result["hashrate_medido"] = measured
                return self._json(result)

            # ---------------------------------------------------------- POST
            def do_POST(self):  # noqa: N802
                if not self._host_ok():
                    return self._send(HTTPStatus.FORBIDDEN, b"Host no permitido", "text/plain")
                if not self._token_ok():
                    return self._error("token no válido; recarga la página", 403)
                path = urlsplit(self.path).path
                try:
                    body = self._body()
                except ValueError as exc:
                    return self._error(f"petición no válida: {exc}")
                try:
                    return self._api_post(path, body)
                except MinerError as exc:
                    return self._error(str(exc), 409)
                except ConfigError as exc:
                    return self._error(str(exc), 422)
                except Exception as exc:  # noqa: BLE001
                    log.exception("Error en el panel")
                    return self._error(f"error interno: {exc}", 500)

            def _api_post(self, path: str, body: dict):
                miner = panel.miner
                if path == "/api/iniciar":
                    miner.start()
                    return self._json({"ok": True})
                if path == "/api/detener":
                    miner.stop()
                    return self._json({"ok": True})
                if path == "/api/pausar":
                    miner.pause()
                    return self._json({"ok": True})
                if path == "/api/reanudar":
                    miner.resume()
                    return self._json({"ok": True})
                if path == "/api/config":
                    old = panel.config_store.get()
                    new = panel.config_store.update(body.get("config") or {})
                    log.info("Configuración guardada.")
                    threading.Thread(target=_safe_apply, args=(miner, old, new), daemon=True).start()
                    return self._json({"ok": True, "config": new})
                if path == "/api/validar-direccion":
                    return self._json(validar_direccion(str(body.get("direccion", ""))).to_dict())
                if path == "/api/autoinicio":
                    if body.get("activar"):
                        autoinicio.enable()
                    else:
                        autoinicio.disable()
                    return self._json({"ok": True, "autoinicio": autoinicio.describe()})
                if path == "/api/medir":
                    if miner.running:
                        raise MinerError("Detén la minería antes de medir la velocidad.")
                    if not panel._benchmark_lock.acquire(blocking=False):
                        raise MinerError("Ya hay una medición en curso.")
                    try:
                        threads = panel.config_store.get()["hilos"]
                        rate = benchmark(threads, 4.0)
                        miner.measured_peak = max(miner.measured_peak, rate)
                        log.info("Velocidad medida: %.0f H/s con %d hilo(s).", rate, threads)
                        return self._json({"ok": True, "hashrate": rate, "hilos": threads})
                    finally:
                        panel._benchmark_lock.release()
                if path == "/api/salir":
                    self._json({"ok": True})
                    threading.Thread(target=panel.on_quit, daemon=True).start()
                    return None
                return self._error("ruta desconocida", 404)

            do_HEAD = do_GET

        return Handler


def _safe_apply(miner: Miner, old: dict, new: dict) -> None:
    try:
        miner.apply_config(old, new)
    except MinerError as exc:
        miner.last_error = str(exc)
        log.error("%s", exc)
    except Exception:  # noqa: BLE001
        log.exception("No se pudo aplicar la configuración")


def _finite(value):
    """JSON no admite infinito ni NaN: se convierten en null."""
    if isinstance(value, float):
        return value if math.isfinite(value) else None
    if isinstance(value, dict):
        return {key: _finite(item) for key, item in value.items()}
    if isinstance(value, (list, tuple, deque)):
        return [_finite(item) for item in value]
    return value


def _json_default(value):
    if isinstance(value, set):
        return list(value)
    return str(value)


def wait_for_ping(port: int, timeout: float = 1.5) -> bool:
    """True si en ese puerto ya hay un MineroBTC respondiendo."""
    import urllib.request

    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))  # nunca usar proxy
    try:
        with opener.open(f"http://127.0.0.1:{port}/api/ping", timeout=timeout) as resp:
            return json.loads(resp.read().decode()).get("app") == APP_NAME
    except Exception:  # noqa: BLE001
        return False
