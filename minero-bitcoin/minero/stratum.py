"""Cliente Stratum V1: la conexión con el pool de minería.

Características de robustez:

* Reconexión automática con espera exponencial y aleatoria (no satura al pool).
* Lista de pools con conmutación al de respaldo y regreso al principal.
* Detección de conexiones "zombis" (sin mensajes durante varios minutos).
* Soporte de TLS (stratum+ssl://), client.reconnect, mining.set_extranonce
  y mining.suggest_difficulty.
* Ningún error del pool puede tumbar el programa: todo queda registrado.
"""

from __future__ import annotations

import itertools
import json
import logging
import random
import socket
import ssl
import threading
import time
from dataclasses import dataclass
from typing import Callable
from urllib.parse import urlsplit

from . import USER_AGENT
from .trabajo import validate_job_fields

log = logging.getLogger("minero.stratum")

_MAX_LINE = 1 << 20
_HANDSHAKE_TIMEOUT = 30.0
_INACTIVITY_TIMEOUT = 300.0
_SUBMIT_TIMEOUT = 90.0
_RETURN_TO_PRIMARY_AFTER = 15 * 60
_MAX_BACKOFF = 60.0


class AuthorizationError(Exception):
    """El pool rechazó la dirección o usuario."""


@dataclass
class Pool:
    nombre: str
    url: str
    usuario: str
    contrasena: str = "x"

    @property
    def endpoint(self) -> tuple[str, int, bool]:
        return parse_pool_url(self.url)


def parse_pool_url(url: str) -> tuple[str, int, bool]:
    """Devuelve (host, puerto, usa_tls) a partir de 'stratum+tcp://host:puerto'."""
    text = (url or "").strip()
    if "://" not in text:
        text = "stratum+tcp://" + text
    parts = urlsplit(text)
    scheme = parts.scheme.lower()
    if scheme not in ("stratum+tcp", "stratum+ssl", "stratum+tls", "tcp", "ssl", "tls", "stratum"):
        raise ValueError(f"esquema no soportado: {parts.scheme}")
    if not parts.hostname:
        raise ValueError("falta el servidor del pool")
    try:
        port = parts.port
    except ValueError as exc:
        raise ValueError("puerto no válido") from exc
    if not port:
        raise ValueError("falta el puerto del pool (por ejemplo :3333)")
    use_tls = scheme.endswith("ssl") or scheme.endswith("tls")
    return parts.hostname, port, use_tls


def _error_text(error) -> str:
    if error is None:
        return ""
    if isinstance(error, list) and len(error) >= 2:
        return str(error[1])
    if isinstance(error, dict):
        return str(error.get("message") or error)
    return str(error)


class StratumClient(threading.Thread):
    """Hilo que mantiene la conexión con el pool y entrega trabajos."""

    def __init__(
        self,
        pools: list[Pool],
        on_job: Callable[[dict], None],
        on_share_result: Callable[[dict, bool, str], None],
        on_state: Callable[[str, str], None] | None = None,
        suggest_difficulty: Callable[[], float] | None = None,
    ):
        super().__init__(name="stratum", daemon=True)
        if not pools:
            raise ValueError("se necesita al menos un pool")
        self.pools = pools
        self.on_job = on_job
        self.on_share_result = on_share_result
        self.on_state = on_state or (lambda state, detail: None)
        self.suggest_difficulty = suggest_difficulty

        self._stop_event = threading.Event()
        self._send_lock = threading.Lock()
        self._ids = itertools.count(1)
        self._sock: socket.socket | None = None
        self._pending: dict[int, tuple[str, float, dict]] = {}
        self._reconnect_to: tuple[str, int] | None = None

        self.pool_index = 0
        self.session = 0
        self.state = "desconectado"
        self.state_detail = ""
        self.extranonce1: str | None = None
        self.extranonce2_size = 4
        self.difficulty = 1.0
        self.authorized = False
        self.connected_since: float | None = None
        self.last_message_at = 0.0
        self.last_job_at: float | None = None
        self.latency_ms: float | None = None
        self.auth_failed = False

    # ------------------------------------------------------------------ API pública

    @property
    def current_pool(self) -> Pool:
        return self.pools[self.pool_index]

    def stop(self) -> None:
        self._stop_event.set()
        self._close_socket()

    def submit(self, job: dict, extranonce2_hex: str, nonce_hex: str, context: dict) -> bool:
        """Envía una acción (share). Devuelve False si no se pudo enviar."""
        if job.get("session") != self.session or not self._sock:
            return False
        params = [self.current_pool.usuario, job["pool_job_id"], extranonce2_hex, job["ntime"], nonce_hex]
        return self._call("mining.submit", params, context) is not None

    # ------------------------------------------------------------------ bucle principal

    def run(self) -> None:
        failures = 0
        primary_left_at: float | None = None
        while not self._stop_event.is_set():
            pool = self.current_pool
            started = time.monotonic()
            self.auth_failed = False
            auth_error = ""
            try:
                self._session(pool)
            except AuthorizationError as exc:
                auth_error = f"El pool «{pool.nombre}» rechazó la dirección o el usuario ({exc})"
                self._set_state("error", auth_error)
                log.error("Autorización rechazada por %s: %s", pool.nombre, exc)
            except (OSError, ssl.SSLError, ValueError, ConnectionError) as exc:
                if not self._stop_event.is_set():
                    log.warning("Conexión con %s perdida: %s", pool.nombre, exc)
            except Exception:  # noqa: BLE001 - nunca dejar morir el hilo
                log.exception("Error inesperado en la conexión con el pool")
            finally:
                self._close_socket()
                self._fail_pending("conexión cerrada")
            if self._stop_event.is_set():
                break

            healthy = self.authorized and time.monotonic() - started > 60
            failures = 0 if healthy else failures + 1
            if self._reconnect_to:
                delay = 1.0
            else:
                if failures >= 3 and len(self.pools) > 1:
                    self.pool_index = (self.pool_index + 1) % len(self.pools)
                    failures = 0
                    primary_left_at = primary_left_at or time.monotonic()
                    log.info("Cambiando al pool de respaldo: %s", self.current_pool.nombre)
                elif (self.pool_index != 0 and primary_left_at
                      and time.monotonic() - primary_left_at > _RETURN_TO_PRIMARY_AFTER):
                    self.pool_index = 0
                    primary_left_at = None
                    log.info("Intentando volver al pool principal: %s", self.current_pool.nombre)
                if self.pool_index == 0:
                    primary_left_at = None
                base = 60.0 if self.auth_failed else min(_MAX_BACKOFF, 2.0 ** min(failures, 6))
                delay = base * random.uniform(0.75, 1.25)
            if auth_error:
                # Se mantiene el estado de error visible mientras se espera para reintentar.
                self.state_detail = f"{auth_error}. Nuevo intento en {delay:.0f} s."
            else:
                self._set_state("reconectando", f"Reintentando en {delay:.0f} s")
            self._stop_event.wait(delay)
        self._set_state("desconectado", "")

    def _session(self, pool: Pool) -> None:
        host, port, use_tls = pool.endpoint
        if self._reconnect_to:
            host, port = self._reconnect_to
            self._reconnect_to = None
        self.session += 1
        self.authorized = False
        self.extranonce1 = None
        self.connected_since = None
        self.last_job_at = None
        self._set_state("conectando", f"{pool.nombre} ({host}:{port})")
        log.info("Conectando a %s (%s:%s%s)", pool.nombre, host, port, ", TLS" if use_tls else "")

        began = time.monotonic()
        sock = socket.create_connection((host, port), timeout=15)
        self.latency_ms = (time.monotonic() - began) * 1000
        sock.setsockopt(socket.SOL_SOCKET, socket.SO_KEEPALIVE, 1)
        if use_tls:
            context = ssl.create_default_context()
            sock = context.wrap_socket(sock, server_hostname=host)
        sock.settimeout(1.0)
        self._sock = sock
        self.last_message_at = time.monotonic()
        handshake_deadline = time.monotonic() + _HANDSHAKE_TIMEOUT

        self._call("mining.subscribe", [USER_AGENT])

        buffer = b""
        while not self._stop_event.is_set():
            try:
                chunk = sock.recv(65536)
            except socket.timeout:
                chunk = None
            if chunk == b"":
                raise ConnectionError("el pool cerró la conexión")
            if chunk:
                buffer += chunk
                if len(buffer) > _MAX_LINE and b"\n" not in buffer:
                    raise ConnectionError("mensaje del pool demasiado grande")
                *lines, buffer = buffer.split(b"\n")
                for line in lines:
                    line = line.strip()
                    if line:
                        self.last_message_at = time.monotonic()
                        self._handle_line(line)
            now = time.monotonic()
            if self.auth_failed:
                raise AuthorizationError(self.state_detail or "usuario no autorizado")
            if self._reconnect_to:
                raise ConnectionError("el pool pidió reconectar")
            if not self.authorized and now > handshake_deadline:
                raise ConnectionError("el pool no respondió al saludo inicial")
            if now - self.last_message_at > _INACTIVITY_TIMEOUT:
                raise ConnectionError("sin mensajes del pool durante 5 minutos")
            self._expire_pending(now)

    # ------------------------------------------------------------------ mensajes

    def _call(self, method: str, params: list, context: dict | None = None) -> int | None:
        msg_id = next(self._ids)
        payload = json.dumps({"id": msg_id, "method": method, "params": params}) + "\n"
        self._pending[msg_id] = (method, time.monotonic(), context or {})
        if not self._send(payload):
            self._pending.pop(msg_id, None)
            return None
        return msg_id

    def _send(self, payload: str) -> bool:
        with self._send_lock:
            sock = self._sock
            if sock is None:
                return False
            try:
                sock.sendall(payload.encode())
                return True
            except OSError as exc:
                log.warning("No se pudo enviar al pool: %s", exc)
                return False

    def _handle_line(self, line: bytes) -> None:
        try:
            msg = json.loads(line)
        except ValueError:
            log.debug("Línea no JSON del pool ignorada: %r", line[:200])
            return
        if not isinstance(msg, dict):
            return
        method = msg.get("method")
        if method:
            self._handle_notification(method, msg.get("params") or [], msg.get("id"))
        elif msg.get("id") is not None:
            self._handle_response(msg)

    def _handle_response(self, msg: dict) -> None:
        try:
            msg_id = int(msg["id"])
        except (TypeError, ValueError):
            return
        pending = self._pending.pop(msg_id, None)
        if not pending:
            return
        method, sent_at, context = pending
        result, error = msg.get("result"), msg.get("error")

        if method == "mining.subscribe":
            if error or not isinstance(result, list) or len(result) < 3:
                raise ConnectionError(f"suscripción rechazada: {_error_text(error) or result}")
            self.extranonce1 = str(result[1])
            self.extranonce2_size = int(result[2])
            bytes.fromhex(self.extranonce1)
            self.latency_ms = (time.monotonic() - sent_at) * 1000
            pool = self.current_pool
            self._call("mining.authorize", [pool.usuario, pool.contrasena])
            if self.suggest_difficulty:
                suggested = self.suggest_difficulty()
                if suggested and suggested > 0:
                    self._call("mining.suggest_difficulty", [round(suggested, 8)])
        elif method == "mining.authorize":
            if result is True and not error:
                self.authorized = True
                self.connected_since = time.time()
                self._set_state("conectado", self.current_pool.nombre)
                log.info("Conectado y autorizado en %s", self.current_pool.nombre)
            else:
                self.auth_failed = True
                self.state_detail = _error_text(error) or "usuario no autorizado"
        elif method == "mining.submit":
            accepted = result is True and not error
            context["latency_ms"] = (time.monotonic() - sent_at) * 1000
            self._safe_callback(self.on_share_result, context, accepted, _error_text(error))
        elif method == "mining.suggest_difficulty" and error:
            log.debug("El pool ignoró la dificultad sugerida: %s", _error_text(error))

    def _handle_notification(self, method: str, params: list, msg_id) -> None:
        if method == "mining.notify":
            self._handle_notify(params)
        elif method == "mining.set_difficulty":
            try:
                value = float(params[0])
                if value > 0:
                    if value != self.difficulty:
                        log.info("El pool fijó la dificultad de acciones en %s", _fmt(value))
                    self.difficulty = value
            except (IndexError, TypeError, ValueError):
                log.warning("Dificultad inválida del pool: %r", params)
        elif method == "mining.set_extranonce":
            try:
                bytes.fromhex(str(params[0]))
                self.extranonce1 = str(params[0])
                self.extranonce2_size = int(params[1])
            except (IndexError, TypeError, ValueError):
                log.warning("set_extranonce inválido: %r", params)
        elif method == "client.reconnect":
            host = params[0] if len(params) > 0 and params[0] else self.current_pool.endpoint[0]
            port = int(params[1]) if len(params) > 1 and params[1] else self.current_pool.endpoint[1]
            log.info("El pool pidió reconectar a %s:%s", host, port)
            self._reconnect_to = (str(host), port)
        elif method == "client.show_message":
            log.info("Mensaje del pool: %s", params[0] if params else "")
        elif method == "client.get_version" and msg_id is not None:
            self._send(json.dumps({"id": msg_id, "result": USER_AGENT, "error": None}) + "\n")
        elif msg_id is not None:
            self._send(json.dumps({"id": msg_id, "result": None,
                                   "error": [20, "método no soportado", None]}) + "\n")

    def _handle_notify(self, params: list) -> None:
        if self.extranonce1 is None:
            log.debug("Trabajo recibido antes de la suscripción; se ignora")
            return
        try:
            job = {
                "pool_job_id": str(params[0]),
                "prevhash": params[1],
                "coinb1": params[2],
                "coinb2": params[3],
                "merkle_branch": list(params[4]),
                "version": params[5],
                "nbits": params[6],
                "ntime": params[7],
                "clean": bool(params[8]) if len(params) > 8 else False,
                "extranonce1": self.extranonce1,
                "extranonce2_size": self.extranonce2_size,
                "difficulty": self.difficulty,
                "session": self.session,
                "pool": self.current_pool.nombre,
                "received_at": time.time(),
            }
            validate_job_fields(job)
        except (IndexError, TypeError, ValueError) as exc:
            log.warning("Trabajo malformado del pool ignorado: %s", exc)
            return
        self.last_job_at = time.time()
        self._safe_callback(self.on_job, job)

    # ------------------------------------------------------------------ utilidades

    def _expire_pending(self, now: float) -> None:
        for msg_id, (method, sent_at, context) in list(self._pending.items()):
            if now - sent_at > _SUBMIT_TIMEOUT:
                self._pending.pop(msg_id, None)
                if method == "mining.submit":
                    self._safe_callback(self.on_share_result, context, False, "sin respuesta del pool")

    def _fail_pending(self, reason: str) -> None:
        pending, self._pending = self._pending, {}
        for method, _sent, context in pending.values():
            if method == "mining.submit":
                self._safe_callback(self.on_share_result, context, False, reason)

    def _close_socket(self) -> None:
        with self._send_lock:
            sock, self._sock = self._sock, None
        if sock is not None:
            try:
                sock.close()
            except OSError:
                pass

    def _set_state(self, state: str, detail: str) -> None:
        self.state, self.state_detail = state, detail
        self._safe_callback(self.on_state, state, detail)

    @staticmethod
    def _safe_callback(callback, *args) -> None:
        try:
            callback(*args)
        except Exception:  # noqa: BLE001
            log.exception("Error procesando un evento del pool")


def _fmt(value: float) -> str:
    return f"{value:.6g}"
