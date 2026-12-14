"""Motor de MineroXMR: configura, lanza y supervisa XMRig; aplica protecciones.

Flujo:
    Config del usuario → genera config.json → lanza XMRig → lee su API HTTP
                                              ↑ reinicia si se cae
                                              ↓ pausa/reanuda (temperatura, horario, manual)

XMRig se encarga por sí mismo de lo más eficiente (RandomX, páginas grandes,
reconexión al pool, pausa por batería y por uso del equipo). Este motor añade:
supervisión y reinicio, protección por temperatura y horario, pausa manual,
estadísticas y el bloqueo de suspensión.
"""

from __future__ import annotations

import logging
import os
import secrets
import socket
import threading
import time
from collections import deque
from pathlib import Path

from . import __version__
from .configuracion import ConfigStore, data_dir
from .direcciones import validar_direccion
from .estadisticas import Stats
from .sistema import Protection, SleepInhibitor, within_schedule
from . import xmrig as xmrig_mod

log = logging.getLogger("monero.motor")

_PROJECT_DIR = Path(__file__).resolve().parent.parent

# Cambios que obligan a reiniciar XMRig (afectan a cómo mina o a qué pool).
_RESTART_KEYS = ("direccion", "nombre_equipo", "pools", "intensidad", "prioridad_baja",
                 "huge_pages", "donate_level", "pausar_con_bateria", "pausar_si_activo",
                 "segundos_inactividad", "xmrig_ruta", "xmrig_version",
                 "usar_gpu", "gpu_plataforma")


class MinerError(Exception):
    """Error con un mensaje pensado para mostrarse al usuario."""


class Miner:
    def __init__(self, config_store: ConfigStore, stats: Stats):
        self.config_store = config_store
        self.stats = stats
        self.protection = Protection()
        self.inhibitor = SleepInhibitor()

        self._transition = threading.Lock()
        self._lock = threading.RLock()
        self._shutdown = threading.Event()
        self.running = False
        self.preparando = False
        self.setup_message = ""
        self.manual_pause = False
        self.auto_pause_reason: str | None = None
        self.last_error = ""

        self._proc: xmrig_mod.XmrigProcess | None = None
        self._client: xmrig_mod.XmrigClient | None = None
        self._http_port = 0
        self._http_token = ""
        self._binary_path: Path | None = None
        self._config_path = data_dir() / "xmrig-config.json"
        self._log_path = data_dir() / "registros" / "xmrig.log"
        self._restarts: deque = deque(maxlen=20)
        self._desired_paused: bool | None = None

        # Estadísticas en vivo
        self.hashrate = 0.0
        self.measured_peak = 0.0
        self.pool_conectado = False
        self.pool_nombre = ""
        self.pool_ping = 0
        self.cpu_nombre = ""
        self.xmrig_version = ""
        self.gpu_activa = False
        self.gpu_hashrate = 0.0
        self.gpu_nombre = ""
        self.session_started: float | None = None
        self._summary: dict = {}
        self._last = {"aceptadas": 0, "rechazadas": 0, "hashes": 0}
        self._last_poll = 0.0
        self.history_fast: deque = deque(maxlen=720)
        self.history_slow: deque = deque(maxlen=1440)
        self._slow_accumulator: list[float] = []

        self._monitor = threading.Thread(target=self._monitor_loop, name="supervisor", daemon=True)
        self._monitor.start()

    # ================================================================== ciclo de vida

    def start(self) -> None:
        with self._transition:
            if self.running or self.preparando:
                return
            cfg = self.config_store.get()
            if not validar_direccion(cfg["direccion"]).valida:
                raise MinerError("Antes de empezar, escribe una dirección de Monero válida en Configuración.")
            self.preparando = True
            self.last_error = ""
            self.setup_message = "Preparando XMRig…"
        try:
            self._prepare_and_launch(cfg)
        except MinerError as exc:
            with self._transition:
                self.preparando = False
                self.last_error = str(exc)
            self.stats.add_event(str(exc), "error")
            raise
        except Exception as exc:  # noqa: BLE001
            with self._transition:
                self.preparando = False
                self.last_error = f"No se pudo iniciar: {exc}"
            log.exception("Error al iniciar")
            raise MinerError(self.last_error) from exc

    def _prepare_and_launch(self, cfg: dict) -> None:
        def progress(msg: str) -> None:
            self.setup_message = msg

        binary = xmrig_mod.ensure_binary(cfg, data_dir(), _PROJECT_DIR, progress=progress)
        self._binary_path = binary

        self._http_port = _free_port()
        self._http_token = secrets.token_urlsafe(24)
        self._log_path.parent.mkdir(parents=True, exist_ok=True)
        config = xmrig_mod.build_config(cfg, cfg["direccion"].strip(), self._http_port,
                                        self._http_token, self._log_path)
        xmrig_mod.write_config(config, self._config_path)

        proc = xmrig_mod.XmrigProcess(binary, self._config_path, self._log_path)
        client = xmrig_mod.XmrigClient(self._http_port, self._http_token)
        proc.start()

        with self._lock:
            self._proc = proc
            self._client = client
            self._last = {"aceptadas": 0, "rechazadas": 0, "hashes": 0}
            self._last_poll = time.monotonic()
            self._desired_paused = None
            self._summary = {}
            self.hashrate = 0.0
            self.running = True
            self.preparando = False
            self.manual_pause = False
            self.session_started = time.time()
        self.stats.start_session()
        if cfg["evitar_suspension"]:
            self.inhibitor.acquire()
        self.setup_message = ""
        self.stats.add_event("Minería iniciada", "ok")
        log.info("Minería de Monero iniciada con XMRig %s.", binary)

    def stop(self, reason: str = "Minería detenida") -> None:
        with self._transition:
            if not self.running and not self.preparando:
                return
            with self._lock:
                self.running = False
                self.preparando = False
                proc, self._proc = self._proc, None
                self._client = None
            if proc:
                proc.stop()
            self.inhibitor.release()
            self.hashrate = 0.0
            self.pool_conectado = False
            self.gpu_activa = False
            self.gpu_hashrate = 0.0
            self.stats.save()
            self.stats.add_event(reason, "info")
            log.info("%s.", reason)

    def shutdown(self) -> None:
        self.stop("Programa cerrado")
        self._shutdown.set()
        self._monitor.join(timeout=3)
        self.stats.save()

    def pause(self) -> None:
        self.manual_pause = True
        self._reconcile_pause(force=True)
        self.stats.add_event("Pausado manualmente", "info")

    def resume(self) -> None:
        self.manual_pause = False
        self._reconcile_pause(force=True)
        self.stats.add_event("Reanudado", "info")

    def apply_config(self, old: dict, new: dict) -> None:
        if not self.running and not self.preparando:
            return
        if any(old.get(k) != new.get(k) for k in _RESTART_KEYS):
            log.info("La configuración cambió; reiniciando XMRig para aplicarla.")
            self.stop("Reinicio para aplicar la configuración")
            self.start()
            return
        if new["evitar_suspension"] and not self.inhibitor.active:
            self.inhibitor.acquire()
        elif not new["evitar_suspension"] and self.inhibitor.active:
            self.inhibitor.release()

    # ================================================================== pausa / protección

    @property
    def is_paused(self) -> bool:
        return self.manual_pause or bool(self.auto_pause_reason)

    def _reconcile_pause(self, force: bool = False) -> None:
        """Hace que XMRig esté pausado o activo según el estado deseado."""
        with self._lock:
            client = self._client
            running = self.running
        if not client or not running:
            return
        desired = self.is_paused
        if not force and desired == self._desired_paused:
            return
        ok = client.pause() if desired else client.resume()
        if ok or force:
            self._desired_paused = desired

    def _auto_pause_reason(self, cfg: dict) -> str | None:
        """Pausa por temperatura u horario (la batería y el uso del equipo los hace XMRig)."""
        limit = cfg.get("temperatura_maxima") or 0
        if limit and self.protection.temperature is not None and self.protection.temperature >= limit:
            return f"Procesador caliente ({self.protection.temperature:.0f} °C, límite {limit} °C)"
        if cfg.get("horario_activo") and not within_schedule(cfg["horario_inicio"], cfg["horario_fin"]):
            return f"Fuera del horario de minería ({cfg['horario_inicio']}–{cfg['horario_fin']})"
        return None

    def _update_protection(self, cfg: dict) -> None:
        self.protection.refresh()
        reason = self._auto_pause_reason(cfg)
        if reason != self.auto_pause_reason:
            if reason:
                self.stats.add_event(f"Pausa automática: {reason}", "warn")
            elif self.auto_pause_reason:
                self.stats.add_event("Minería reanudada automáticamente", "ok")
            self.auto_pause_reason = reason
        self._reconcile_pause()

    # ================================================================== supervisión

    def _monitor_loop(self) -> None:
        tick = 0
        while not self._shutdown.wait(1.0):
            tick += 1
            try:
                if self.running:
                    self._poll_summary()
                    if tick % 4 == 2:
                        self._poll_backends()
                    if tick % 2 == 0:
                        self._check_process()
                    if tick % 5 == 1:
                        self._update_protection(self.config_store.get())
                    if tick % 5 == 0:
                        self._record_history()
                    if tick % 30 == 0 and self.inhibitor.active:
                        self.inhibitor.keepalive()
                    if tick % 60 == 0:
                        self.stats.save()
            except Exception:  # noqa: BLE001 - el supervisor no puede morir
                log.exception("Error en el supervisor")

    def _poll_summary(self) -> None:
        with self._lock:
            client = self._client
        if not client:
            return
        try:
            summary = client.summary()
        except Exception:  # noqa: BLE001 - XMRig puede estar arrancando o reiniciando
            return
        parsed = xmrig_mod.parse_summary(summary)
        now = time.monotonic()
        elapsed = now - self._last_poll if self._last_poll else 0.0
        self._last_poll = now

        # Diferencias de acciones y hashes (XMRig informa totales; si reinició, bajan).
        for key in ("aceptadas", "rechazadas", "hashes"):
            current = parsed["aceptadas"] if key == "aceptadas" else (
                parsed["rechazadas"] if key == "rechazadas" else parsed["hashes_total"])
            previous = self._last[key]
            delta = current - previous if current >= previous else current
            self._last[key] = current
            parsed[f"_delta_{key}"] = max(0, delta)

        mining_now = self.running and not self.is_paused and parsed["conectado"]
        self.stats.add_delta(parsed["_delta_aceptadas"], parsed["_delta_rechazadas"],
                             parsed["_delta_hashes"], elapsed if mining_now else 0.0)

        with self._lock:
            self._summary = parsed
            self.hashrate = parsed["hashrate"]
            if self.hashrate > self.measured_peak:
                self.measured_peak = self.hashrate
            self.pool_conectado = parsed["conectado"]
            self.pool_ping = parsed["ping_ms"]
            self.cpu_nombre = parsed["cpu"] or self.cpu_nombre
            self.xmrig_version = parsed["version"] or self.xmrig_version

    def _poll_backends(self) -> None:
        with self._lock:
            client = self._client
        if not client:
            return
        try:
            data = client.backends()
        except Exception:  # noqa: BLE001
            return
        info = xmrig_mod.parse_backends(data)
        with self._lock:
            self.gpu_activa = info["gpu_activa"]
            self.gpu_hashrate = info["gpu_hashrate"]
            self.gpu_nombre = info["gpu_nombre"] or self.gpu_nombre

    def _check_process(self) -> None:
        with self._lock:
            proc = self._proc
            running = self.running
        if not running or proc is None or proc.is_alive():
            return
        now = time.monotonic()
        recent = [t for t in self._restarts if now - t < 300]
        if len(recent) >= 8:
            self.last_error = "XMRig se cerró una y otra vez; se detuvo la minería. Revisa el registro."
            log.error(self.last_error)
            threading.Thread(target=self.stop, args=("Detenido por errores repetidos",),
                             daemon=True).start()
            return
        self._restarts.append(now)
        log.warning("XMRig terminó (código %s); reiniciándolo.", proc.exitcode())
        self.stats.add_event("XMRig se cerró; reiniciándolo", "warn")
        proc.stop()
        proc.start()
        with self._lock:
            self._last = {"aceptadas": 0, "rechazadas": 0, "hashes": 0}
            self._desired_paused = None

    def _record_history(self) -> None:
        point = (round(time.time()), round(self.hashrate, 1))
        self.history_fast.append(point)
        self._slow_accumulator.append(self.hashrate)
        if len(self._slow_accumulator) >= 12:
            average = sum(self._slow_accumulator) / len(self._slow_accumulator)
            self.history_slow.append((round(time.time()), round(average, 1)))
            self._slow_accumulator = []

    # ================================================================== estado

    def status(self, include_history: bool = False) -> dict:
        cfg = self.config_store.get()
        with self._lock:
            summary = dict(self._summary)
            proc_alive = self._proc.is_alive() if self._proc else False

        if self.preparando:
            state, reason = "preparando", self.setup_message or "Preparando XMRig"
        elif not self.running:
            state, reason = ("error", self.last_error) if self.last_error else ("detenido", "")
        elif self.manual_pause:
            state, reason = "pausa", "Pausado manualmente"
        elif self.auto_pause_reason:
            state, reason = "pausa", self.auto_pause_reason
        elif not proc_alive:
            state, reason = "conectando", "Iniciando XMRig…"
        elif not self.pool_conectado:
            state, reason = "conectando", "Conectando con el pool…"
        else:
            state, reason = "minando", self.pool_nombre or summary.get("pool", "")

        snapshot = self.stats.snapshot()
        data = {
            "version": __version__,
            "estado": state,
            "motivo": reason,
            "minando": self.running,
            "preparando": self.preparando,
            "pausa_manual": self.manual_pause,
            "hashrate": round(self.hashrate, 1),
            "hashrate_maximo": round(self.measured_peak, 1),
            "cpus": os.cpu_count() or 1,
            "intensidad": cfg["intensidad"],
            "sesion_inicio": self.session_started if self.running else None,
            "configurado": validar_direccion(cfg["direccion"]).valida,
            "direccion": cfg["direccion"],
            "xmrig_version": self.xmrig_version,
            "cpu_nombre": self.cpu_nombre,
            "pool": {
                "conectado": self.pool_conectado,
                "nombre": summary.get("pool", ""),
                "ping_ms": self.pool_ping,
                "dificultad": summary.get("dificultad", 0),
                "fallos": summary.get("fallos", 0),
            },
            "gpu": {
                "activada": bool(cfg.get("usar_gpu")),
                "plataforma": cfg.get("gpu_plataforma", ""),
                "funcionando": self.gpu_activa and self.gpu_hashrate > 0,
                "hashrate": round(self.gpu_hashrate, 1),
                "nombre": self.gpu_nombre,
            },
            "proteccion": self.protection.snapshot(cfg),
            "suspension_bloqueada": self.inhibitor.active,
            **snapshot,
        }
        if include_history:
            data["historial"] = {"rapido": list(self.history_fast), "lento": list(self.history_slow)}
        return data


def _free_port() -> int:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]
