"""Motor de MineroETC: configura, lanza y supervisa lolMiner; aplica protecciones.

lolMiner mina Ethereum Classic (Etchash) en la GPU. Este motor:
* arma sus argumentos a partir de tus ajustes y lo lanza,
* lo reinicia si se cae,
* lee sus estadísticas por su API HTTP local,
* lo pausa/reanuda (manual y por horario) **deteniendo y relanzando el proceso**
  (lolMiner no tiene API de pausa; la protección por temperatura la hace el propio
  lolMiner con --tstop/--tstart),
* lleva las estadísticas y bloquea la suspensión del equipo.
"""

from __future__ import annotations

import logging
import os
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
from . import lolminer as lol

log = logging.getLogger("etc.motor")

_PROJECT_DIR = Path(__file__).resolve().parent.parent

_RESTART_KEYS = ("direccion", "nombre_equipo", "pools", "modo", "dispositivos",
                 "temperatura_maxima", "lolminer_ruta", "lolminer_version")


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

        self._proc: lol.LolminerProcess | None = None
        self._client: lol.LolminerClient | None = None
        self._args: list[str] = []
        self._api_port = 0
        self._binary: Path | None = None
        self._log_path = data_dir() / "registros" / "lolminer.log"
        self._restarts: deque = deque(maxlen=20)
        self._intentionally_stopped = False

        self.hashrate = 0.0
        self.measured_peak = 0.0
        self.pool_conectado = False
        self.gpus = 0
        self.potencia = 0.0
        self.temperatura = None
        self.gpu_nombre = ""
        self.software = ""
        self.session_started: float | None = None
        self._summary: dict = {}
        self._last = {"aceptadas": 0, "rechazadas": 0}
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
                raise MinerError("Antes de empezar, escribe una dirección de Ethereum Classic válida en Configuración.")
            self.preparando = True
            self.last_error = ""
            self.setup_message = "Preparando lolMiner…"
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
        binary = lol.ensure_binary(cfg, data_dir(), _PROJECT_DIR,
                                   progress=lambda m: setattr(self, "setup_message", m))
        self._binary = binary
        self._api_port = _free_port()
        args = lol.build_args(cfg, cfg["direccion"].strip(), self._api_port, binary)
        proc = lol.LolminerProcess(args, binary.parent, self._log_path)
        client = lol.LolminerClient(self._api_port)
        proc.start()
        with self._lock:
            self._proc = proc
            self._client = client
            self._args = args
            self._last = {"aceptadas": 0, "rechazadas": 0}
            self._last_poll = time.monotonic()
            self._intentionally_stopped = False
            self._summary = {}
            self.hashrate = 0.0
            self.running = True
            self.preparando = False
            self.manual_pause = False
            self.auto_pause_reason = None
            self.session_started = time.time()
        self.stats.start_session()
        if cfg["evitar_suspension"]:
            self.inhibitor.acquire()
        self.setup_message = ""
        self.stats.add_event("Minería iniciada", "ok")
        log.info("Minería de ETC iniciada con lolMiner %s.", binary)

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
            self.gpus = 0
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
        self._apply_pause()
        self.stats.add_event("Pausado manualmente", "info")

    def resume(self) -> None:
        self.manual_pause = False
        self._apply_pause()
        self.stats.add_event("Reanudado", "info")

    def apply_config(self, old: dict, new: dict) -> None:
        if not self.running and not self.preparando:
            return
        if any(old.get(k) != new.get(k) for k in _RESTART_KEYS):
            log.info("La configuración cambió; reiniciando lolMiner para aplicarla.")
            self.stop("Reinicio para aplicar la configuración")
            self.start()
            return
        if new["evitar_suspension"] and not self.inhibitor.active:
            self.inhibitor.acquire()
        elif not new["evitar_suspension"] and self.inhibitor.active:
            self.inhibitor.release()

    # ================================================================== pausa

    @property
    def is_paused(self) -> bool:
        return self.manual_pause or bool(self.auto_pause_reason)

    def _apply_pause(self) -> None:
        """lolMiner no tiene API de pausa: se pausa deteniendo el proceso y se reanuda
        relanzándolo."""
        with self._lock:
            proc = self._proc
            running = self.running
        if proc is None or not running:
            return
        desired = not self.is_paused
        if desired and not proc.is_alive():
            proc.start()
            with self._lock:
                self._last = {"aceptadas": 0, "rechazadas": 0}
                self._intentionally_stopped = False
            log.info("Minería reanudada (lolMiner relanzado).")
        elif not desired and proc.is_alive():
            proc.stop()
            with self._lock:
                self._intentionally_stopped = True
                self.hashrate = 0.0
            log.info("Minería pausada (lolMiner detenido).")

    # ================================================================== supervisión

    def _monitor_loop(self) -> None:
        tick = 0
        while not self._shutdown.wait(1.0):
            tick += 1
            try:
                if self.running:
                    if not self.is_paused:
                        self._poll_stats()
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
            except Exception:  # noqa: BLE001
                log.exception("Error en el supervisor")

    def _poll_stats(self) -> None:
        with self._lock:
            client = self._client
            proc = self._proc
        if not client or not proc or not proc.is_alive():
            return
        try:
            data = client.stats()
        except Exception:  # noqa: BLE001 - lolMiner puede estar generando el DAG
            return
        parsed = lol.parse_stats(data)
        now = time.monotonic()
        elapsed = now - self._last_poll if self._last_poll else 0.0
        self._last_poll = now

        for key, current in (("aceptadas", parsed["aceptadas"]), ("rechazadas", parsed["rechazadas"])):
            prev = self._last[key]
            delta = current - prev if current >= prev else current
            self._last[key] = current
            parsed[f"_delta_{key}"] = max(0, delta)

        mining_now = self.running and not self.is_paused and parsed["conectado"]
        self.stats.add_delta(parsed["_delta_aceptadas"], parsed["_delta_rechazadas"], 0,
                             elapsed if mining_now else 0.0)

        with self._lock:
            self._summary = parsed
            self.hashrate = parsed["hashrate"]
            if self.hashrate > self.measured_peak:
                self.measured_peak = self.hashrate
            self.pool_conectado = parsed["conectado"]
            self.gpus = parsed["gpus"]
            self.potencia = parsed["potencia"]
            self.temperatura = parsed["temperatura"]
            self.gpu_nombre = parsed["gpu_nombre"] or self.gpu_nombre
            self.software = parsed["software"] or self.software

    def _check_process(self) -> None:
        with self._lock:
            proc = self._proc
            running = self.running
            intentional = self._intentionally_stopped
        # Si está pausado a propósito, no es una caída.
        if not running or self.is_paused or intentional or proc is None or proc.is_alive():
            return
        now = time.monotonic()
        recent = [t for t in self._restarts if now - t < 300]
        if len(recent) >= 8:
            self.last_error = "lolMiner se cerró una y otra vez; se detuvo la minería. Revisa el registro."
            log.error(self.last_error)
            threading.Thread(target=self.stop, args=("Detenido por errores repetidos",), daemon=True).start()
            return
        self._restarts.append(now)
        log.warning("lolMiner terminó (código %s); reiniciándolo.", proc.exitcode())
        self.stats.add_event("lolMiner se cerró; reiniciándolo", "warn")
        proc.stop()
        proc.start()
        with self._lock:
            self._last = {"aceptadas": 0, "rechazadas": 0}

    def _update_protection(self, cfg: dict) -> None:
        self.protection.refresh()
        reason = None
        if cfg.get("horario_activo") and not within_schedule(cfg["horario_inicio"], cfg["horario_fin"]):
            reason = f"Fuera del horario de minería ({cfg['horario_inicio']}–{cfg['horario_fin']})"
        if reason != self.auto_pause_reason:
            if reason:
                self.stats.add_event(f"Pausa automática: {reason}", "warn")
            elif self.auto_pause_reason:
                self.stats.add_event("Minería reanudada automáticamente", "ok")
            self.auto_pause_reason = reason
            self._apply_pause()

    def _record_history(self) -> None:
        point = (round(time.time()), round(self.hashrate, 1))
        self.history_fast.append(point)
        self._slow_accumulator.append(self.hashrate)
        if len(self._slow_accumulator) >= 12:
            avg = sum(self._slow_accumulator) / len(self._slow_accumulator)
            self.history_slow.append((round(time.time()), round(avg, 1)))
            self._slow_accumulator = []

    # ================================================================== estado

    def status(self, include_history: bool = False) -> dict:
        cfg = self.config_store.get()
        with self._lock:
            summary = dict(self._summary)
            proc_alive = self._proc.is_alive() if self._proc else False

        if self.preparando:
            state, reason = "preparando", self.setup_message or "Preparando lolMiner"
        elif not self.running:
            state, reason = ("error", self.last_error) if self.last_error else ("detenido", "")
        elif self.manual_pause:
            state, reason = "pausa", "Pausado manualmente"
        elif self.auto_pause_reason:
            state, reason = "pausa", self.auto_pause_reason
        elif not proc_alive:
            state, reason = "conectando", "Iniciando lolMiner (generando el DAG)…"
        elif not self.pool_conectado:
            state, reason = "conectando", "Conectando con el pool…"
        else:
            state, reason = "minando", summary.get("pool", "")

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
            "sesion_inicio": self.session_started if self.running else None,
            "configurado": validar_direccion(cfg["direccion"]).valida,
            "direccion": cfg["direccion"],
            "software": self.software,
            "gpu": {
                "cantidad": self.gpus,
                "nombre": self.gpu_nombre,
                "potencia": round(self.potencia, 1),
                "temperatura": self.temperatura,
                "temperatura_maxima": cfg.get("temperatura_maxima"),
            },
            "pool": {
                "conectado": self.pool_conectado,
                "nombre": summary.get("pool", ""),
                "dispositivos": cfg.get("dispositivos", "ALL"),
                "modo": cfg.get("modo", "eficiencia"),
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
