"""Motor de minería: coordina el pool, los trabajadores, la protección y las estadísticas.

Flujo:
    Pool (Stratum) --trabajo--> Motor --trabajo--> Trabajadores (1 por núcleo)
    Trabajadores --acción--> Motor (verifica de nuevo) --mining.submit--> Pool

Supervisión (cada segundo):
    * calcula la velocidad (hashrate) y guarda el historial,
    * reinicia trabajadores que se hayan caído,
    * aplica las protecciones (batería, temperatura, horario, inactividad),
    * guarda las estadísticas en disco periódicamente.
"""

from __future__ import annotations

import logging
import multiprocessing as mp
import os
import queue
import threading
import time
from collections import OrderedDict, deque

from . import __version__, gpu
from .bitcoin import (DIFF1_TARGET, NONCE_SPACE, difficulty_to_target, dsha256,
                      nbits_to_target, target_to_difficulty)
from .configuracion import ConfigStore, build_pools
from .direcciones import validar_direccion
from .estadisticas import Stats
from .sistema import Protection, SleepInhibitor
from .stratum import StratumClient
from .trabajador import worker_main
from .trabajo import build_header_prefix, header_with_nonce, nonce_to_hex

log = logging.getLogger("minero.motor")

_RESTART_KEYS = ("direccion", "nombre_equipo", "pools", "hilos", "prioridad_baja",
                 "gpu", "gpu_dispositivo", "gpu_lote_log2")
_MAX_JOBS_KEPT = 16
_ESTIMATED_HASHRATE_PER_THREAD = 1.5e6


class MinerError(Exception):
    """Error con un mensaje pensado para mostrarse al usuario."""


def coinbase_height(coinb1_hex: str) -> int | None:
    """Altura del bloque codificada en la coinbase (BIP-34)."""
    try:
        data = bytes.fromhex(coinb1_hex)
        script_len_pos = 4 + 1 + 32 + 4
        push = data[script_len_pos + 1]
        if not 1 <= push <= 4:
            return None
        start = script_len_pos + 2
        height = int.from_bytes(data[start:start + push], "little")
        # Bloques anteriores a BIP-34 (o pools raros) no codifican la altura: se ignora.
        return height if 0 < height < 20_000_000 else None
    except (ValueError, IndexError):
        return None


class _WorkerHandle:
    def __init__(self, index: int, process, job_queue):
        self.index = index
        self.process = process
        self.job_queue = job_queue


class Miner:
    def __init__(self, config_store: ConfigStore, stats: Stats):
        self.config_store = config_store
        self.stats = stats
        self.ctx = mp.get_context("spawn")
        self.protection = Protection()
        self.inhibitor = SleepInhibitor()

        self._lock = threading.RLock()
        self._transition = threading.Lock()
        self._shutdown = threading.Event()
        self.running = False
        self.manual_pause = False
        self.auto_pause_reason: str | None = None
        self.last_error = ""

        self._client: StratumClient | None = None
        self._workers: list[_WorkerHandle] = []
        self._gpu: _WorkerHandle | None = None
        self._shared: dict | None = None
        self._results_thread: threading.Thread | None = None
        self._worker_restarts: deque = deque(maxlen=20)
        self._gpu_restarts: deque = deque(maxlen=20)
        self._gpu_failed = False

        # Disponibilidad de GPU (se calcula una vez; no cambia durante la sesión).
        self.gpu_available = gpu.is_available()
        self.gpu_devices = gpu.list_devices()
        self.gpu_unavailable_reason = "" if self.gpu_available else gpu.unavailable_reason()
        self.gpu_name = ""
        self.gpu_error = ""
        self.gpu_hashrate = 0.0
        self._gpu_samples: deque = deque(maxlen=60)

        self._jobs: OrderedDict[int, dict] = OrderedDict()
        self._seq = 0
        self._current_job: dict | None = None
        self.network_difficulty: float | None = None
        self.block_height: int | None = None

        self._samples: deque = deque(maxlen=60)
        self._last_counter_total = 0
        self.hashrate = 0.0
        self.measured_peak = 0.0
        self.history_fast: deque = deque(maxlen=720)    # cada 5 s → 1 hora
        self.history_slow: deque = deque(maxlen=1440)   # cada minuto → 24 horas
        self._slow_accumulator: list[float] = []
        self.session_started: float | None = None

        self._monitor = threading.Thread(target=self._monitor_loop, name="supervisor", daemon=True)
        self._monitor.start()

    # ================================================================== ciclo de vida

    def start(self) -> None:
        with self._transition:
            if self.running:
                return
            cfg = self.config_store.get()
            address = validar_direccion(cfg["direccion"])
            if not address.valida:
                raise MinerError("Antes de empezar, escribe una dirección de Bitcoin válida en Configuración.")
            log.info("Iniciando minería con %d hilo(s), intensidad %d %%.", cfg["hilos"], cfg["intensidad"])
            self.last_error = ""
            self.manual_pause = False
            self._spawn_workers(cfg)
            with self._lock:
                self.running = True
                self._jobs.clear()
                self._current_job = None
            self._results_thread = threading.Thread(target=self._results_loop, name="resultados",
                                                    daemon=True)
            self._results_thread.start()
            self._start_client(cfg)
            self.stats.start_session()
            self.session_started = time.time()
            if cfg["evitar_suspension"]:
                self.inhibitor.acquire()
            self.stats.add_event("Minería iniciada", "ok")

    def stop(self, reason: str = "Minería detenida") -> None:
        with self._transition:
            if not self.running:
                return
            log.info("Deteniendo minería…")
            with self._lock:
                self.running = False
                client, self._client = self._client, None
                workers, self._workers = self._workers, []
                gpu_handle, self._gpu = self._gpu, None
                shared, self._shared = self._shared, None
                self._jobs.clear()
                self._current_job = None
            if client:
                client.stop()
                client.join(timeout=5)
            all_workers = workers + ([gpu_handle] if gpu_handle else [])
            self._stop_workers(all_workers, shared)
            if self._results_thread:
                self._results_thread.join(timeout=3)
            self.inhibitor.release()
            self.hashrate = 0.0
            self.gpu_hashrate = 0.0
            self._samples.clear()
            self._gpu_samples.clear()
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
        """Aplica una configuración nueva sin cerrar el programa."""
        if not self.running:
            return
        if any(old.get(key) != new.get(key) for key in _RESTART_KEYS):
            log.info("La configuración cambió; reiniciando la minería para aplicarla.")
            self.stop("Reinicio para aplicar la configuración")
            self.start()
            return
        with self._lock:
            if self._shared:
                self._shared["intensity"].value = new["intensidad"] / 100.0
        if new["evitar_suspension"] and not self.inhibitor.active:
            self.inhibitor.acquire()
        elif not new["evitar_suspension"] and self.inhibitor.active:
            self.inhibitor.release()

    # ================================================================== trabajadores

    def _spawn_workers(self, cfg: dict) -> None:
        threads = cfg["hilos"]
        gpu_on = bool(cfg.get("gpu")) and self.gpu_available
        # Un trabajador más (la GPU) comparte el mismo reparto de extranonce2 que los
        # hilos de CPU: cada uno usa un "índice" distinto dentro del mismo "stride",
        # así nunca repiten trabajo entre sí.
        slots = threads + (1 if gpu_on else 0)
        shared = {
            "result_q": self.ctx.Queue(),
            "counters": self.ctx.Array("Q", slots, lock=False),
            "paused": self.ctx.Value("b", 0, lock=False),
            "intensity": self.ctx.Value("d", cfg["intensidad"] / 100.0, lock=False),
            "stop": self.ctx.Event(),
            "threads": threads,
            "slots": slots,
            "stride": slots,
            "gpu": gpu_on,
            "gpu_device": cfg.get("gpu_dispositivo"),
            "gpu_batch_log2": int(cfg.get("gpu_lote_log2") or 0),
            "low_priority": cfg["prioridad_baja"],
        }
        self._last_counter_total = 0
        self._gpu_failed = False
        self._gpu_restarts.clear()
        self._gpu_samples.clear()
        self.gpu_name = ""
        self.gpu_error = ""
        self.gpu_hashrate = 0.0
        with self._lock:
            self._shared = shared
            self._workers = [self._start_worker(i, shared) for i in range(threads)]
            self._gpu = self._start_gpu_worker(threads, shared) if gpu_on else None

    def _start_worker(self, index: int, shared: dict) -> _WorkerHandle:
        job_queue = self.ctx.Queue()
        process = self.ctx.Process(
            target=worker_main,
            name=f"MineroBTC-hilo-{index + 1}",
            args=(index, shared["stride"], job_queue, shared["result_q"], shared["counters"],
                  shared["paused"], shared["intensity"], shared["stop"], shared["low_priority"]),
            daemon=True,
        )
        process.start()
        if self._current_job is not None:
            job_queue.put(self._current_job)
        return _WorkerHandle(index, process, job_queue)

    def _start_gpu_worker(self, index: int, shared: dict) -> _WorkerHandle:
        job_queue = self.ctx.Queue()
        process = self.ctx.Process(
            target=gpu.gpu_worker_main,
            name="MineroBTC-GPU",
            args=(index, shared["stride"], job_queue, shared["result_q"], shared["counters"],
                  shared["paused"], shared["intensity"], shared["stop"],
                  shared["gpu_device"], shared["gpu_batch_log2"]),
            daemon=True,
        )
        process.start()
        if self._current_job is not None:
            job_queue.put(self._current_job)
        return _WorkerHandle(index, process, job_queue)

    @staticmethod
    def _stop_workers(workers: list[_WorkerHandle], shared: dict | None) -> None:
        if shared:
            shared["stop"].set()
        deadline = time.monotonic() + 4
        for worker in workers:
            worker.process.join(timeout=max(0.1, deadline - time.monotonic()))
            if worker.process.is_alive():
                worker.process.terminate()
                worker.process.join(timeout=2)
            worker.job_queue.cancel_join_thread()
            worker.job_queue.close()
        if shared:
            shared["result_q"].cancel_join_thread()
            shared["result_q"].close()

    def _check_workers(self) -> None:
        with self._lock:
            if not self.running or not self._shared:
                return
            for pos, worker in enumerate(self._workers):
                if worker.process.is_alive():
                    continue
                code = worker.process.exitcode
                now = time.monotonic()
                recent = [t for t in self._worker_restarts if now - t < 300]
                if len(recent) >= 10:
                    self.last_error = "Los hilos de minería fallan una y otra vez; se detuvo la minería."
                    log.error(self.last_error)
                    threading.Thread(target=self.stop, args=("Detenido por errores repetidos",),
                                     daemon=True).start()
                    return
                self._worker_restarts.append(now)
                log.warning("El hilo %d terminó inesperadamente (código %s); reiniciándolo.",
                            worker.index + 1, code)
                worker.job_queue.cancel_join_thread()
                worker.job_queue.close()
                self._workers[pos] = self._start_worker(worker.index, self._shared)
            self._check_gpu_worker()

    def _check_gpu_worker(self) -> None:
        gpu_handle = self._gpu
        if gpu_handle is None or gpu_handle.process.is_alive():
            return
        # Si la GPU ya reportó un error grave (sin dispositivo, kernel, etc.) no se
        # reintenta: la CPU sigue minando sola.
        if self._gpu_failed:
            self._gpu = None
            return
        now = time.monotonic()
        recent = [t for t in self._gpu_restarts if now - t < 300]
        if len(recent) >= 5:
            self._gpu_failed = True
            self.gpu_error = ("La minería por GPU falló varias veces; se desactivó. "
                              "La CPU sigue minando.")
            log.error(self.gpu_error)
            self.stats.add_event("GPU desactivada tras fallos repetidos", "warn")
            self._gpu = None
            return
        self._gpu_restarts.append(now)
        log.warning("El proceso de la GPU terminó (código %s); reiniciándolo.",
                    gpu_handle.process.exitcode)
        gpu_handle.job_queue.cancel_join_thread()
        gpu_handle.job_queue.close()
        self._gpu = self._start_gpu_worker(gpu_handle.index, self._shared)

    def _broadcast(self, job: dict) -> None:
        workers = list(self._workers)
        if self._gpu is not None:
            workers.append(self._gpu)
        for worker in workers:
            try:
                worker.job_queue.put(job)
            except (OSError, ValueError) as exc:
                log.debug("No se pudo enviar el trabajo al trabajador %s: %s", worker.index, exc)

    def _apply_pause(self) -> None:
        with self._lock:
            if self._shared:
                self._shared["paused"].value = 1 if self.is_paused else 0

    @property
    def is_paused(self) -> bool:
        return self.manual_pause or bool(self.auto_pause_reason)

    # ================================================================== pool

    def _start_client(self, cfg: dict) -> None:
        client = StratumClient(
            build_pools(cfg),
            on_job=self._on_job,
            on_share_result=self._on_share_result,
            on_state=self._on_pool_state,
            suggest_difficulty=lambda: self._suggested_difficulty(cfg),
        )
        with self._lock:
            self._client = client
        client.start()

    def _suggested_difficulty(self, cfg: dict) -> float:
        if cfg.get("dificultad_sugerida"):
            return float(cfg["dificultad_sugerida"])
        rate = self.measured_peak or cfg["hilos"] * _ESTIMATED_HASHRATE_PER_THREAD
        rate *= cfg["intensidad"] / 100.0
        # Una acción cada ~15 segundos para que el progreso sea visible.
        return max(0.0001, rate * 15 / NONCE_SPACE)

    def _on_job(self, job: dict) -> None:
        with self._lock:
            if not self.running:
                return
            self._seq += 1
            job["seq"] = self._seq
            job["share_target"] = difficulty_to_target(job["difficulty"])
            job["network_target"] = nbits_to_target(int(job["nbits"], 16))
            if job["clean"] or (self._current_job and self._current_job["session"] != job["session"]):
                self._jobs.clear()
            self._jobs[job["seq"]] = job
            while len(self._jobs) > _MAX_JOBS_KEPT:
                self._jobs.popitem(last=False)
            self._current_job = job
            self.network_difficulty = target_to_difficulty(job["network_target"])
            height = coinbase_height(job["coinb1"])
            if height:
                self.block_height = height
            self._broadcast(job)

    def _on_pool_state(self, state: str, detail: str) -> None:
        if state == "conectado":
            self.stats.add_event(f"Conectado a {detail}", "ok")
        elif state == "error":
            self.stats.add_event(detail, "error")
        if state != "conectado":
            with self._lock:
                if self._current_job is not None:
                    # Sin conexión, el trabajo anterior ya no sirve: los hilos esperan.
                    self._current_job = None
                    self._jobs.clear()
                    self._broadcast({"seq": None})

    def _on_share_result(self, context: dict, accepted: bool, reason: str) -> None:
        difficulty = context.get("dificultad", 0.0)
        self.stats.record_share(accepted, difficulty, reason, context.get("latency_ms"))
        if accepted:
            log.info("Acción aceptada por el pool (dificultad %.4g).", difficulty)
        else:
            log.warning("Acción rechazada (dificultad %.4g): %s", difficulty, reason or "sin motivo")

    # ================================================================== resultados

    def _results_loop(self) -> None:
        shared = self._shared
        if not shared:
            return
        result_q = shared["result_q"]
        while self.running and not self._shutdown.is_set():
            try:
                message = result_q.get(timeout=0.5)
            except queue.Empty:
                continue
            except (EOFError, OSError, ValueError):
                break
            try:
                kind = message[0]
                if kind == "share":
                    self._handle_share(*message[1:])
                elif kind == "best":
                    if self.stats.record_best(message[2]):
                        log.info("Nuevo récord personal de dificultad: %.4g", message[2])
                elif kind == "error":
                    log.error("Error en el hilo %d: %s", message[1] + 1, message[2])
                elif kind == "gpu_ready":
                    self.gpu_name = message[2]
                    self.gpu_error = ""
                    log.info("GPU lista para minar: %s", message[2])
                    self.stats.add_event(f"GPU activa: {message[2]}", "ok")
                elif kind == "gpu_error":
                    self.gpu_error = message[2]
                    self._gpu_failed = True
                    log.error("Error de la GPU: %s", message[2])
                    self.stats.add_event(f"Error de la GPU: {message[2]}", "error")
            except Exception:  # noqa: BLE001
                log.exception("Error procesando un resultado de minería")

    def _handle_share(self, index: int, seq: int, en2_hex: str, nonce: int, hash_hex: str) -> None:
        with self._lock:
            job = self._jobs.get(seq)
            client = self._client
        if job is None or client is None:
            self.stats.record_stale()
            log.debug("Acción de un trabajo ya caducado; se descarta.")
            return

        # Verificación independiente: nunca enviar al pool algo incorrecto.
        header = header_with_nonce(build_header_prefix(job, bytes.fromhex(en2_hex)), nonce)
        digest = dsha256(header)
        value = int.from_bytes(digest, "little")
        if digest[::-1].hex() != hash_hex or value > job["share_target"]:
            log.error("Una acción no superó la verificación interna y no se envió.")
            return

        difficulty = DIFF1_TARGET / value if value else float("inf")
        is_block = value <= job["network_target"]
        if is_block:
            self.stats.record_block()
            self.stats.add_event("¡BLOQUE ENCONTRADO! Enviándolo al pool…", "ok")
            log.critical("¡¡BLOQUE ENCONTRADO!! hash %s", hash_hex)

        context = {"seq": seq, "dificultad": difficulty, "hash": hash_hex, "bloque": is_block}
        if not client.submit(job, en2_hex, nonce_to_hex(nonce), context):
            self.stats.record_stale()

    # ================================================================== supervisión

    def _monitor_loop(self) -> None:
        tick = 0
        last = time.monotonic()
        while not self._shutdown.wait(1.0):
            now = time.monotonic()
            elapsed, last = now - last, now
            tick += 1
            try:
                self._update_hashrate(now, elapsed)
                if tick % 5 == 1:
                    self._update_protection()
                if tick % 5 == 0:
                    self._record_history()
                if tick % 30 == 0 and self.inhibitor.active:
                    self.inhibitor.keepalive()
                if tick % 3 == 0:
                    self._check_workers()
                if tick % 60 == 0:
                    self.stats.save()
            except Exception:  # noqa: BLE001 - el supervisor no puede morir
                log.exception("Error en el supervisor")

    def _update_hashrate(self, now: float, elapsed: float) -> None:
        with self._lock:
            shared = self._shared if self.running else None
            mining_now = self.running and not self.is_paused and self._current_job is not None
        if not shared:
            self.hashrate = 0.0
            return
        counters = shared["counters"]
        slots = shared["slots"]
        total = sum(counters[i] for i in range(slots))
        delta = max(0, total - self._last_counter_total)
        self._last_counter_total = total
        self.stats.add_hashes(delta, elapsed if mining_now else 0.0)
        self._samples.append((now, total))
        window = [s for s in self._samples if now - s[0] <= 10.5]
        if len(window) >= 2 and window[-1][0] > window[0][0]:
            self.hashrate = (window[-1][1] - window[0][1]) / (window[-1][0] - window[0][0])
        else:
            self.hashrate = 0.0
        if self.hashrate > self.measured_peak:
            self.measured_peak = self.hashrate

        # Velocidad propia de la GPU (su contador es el que sigue a los hilos de CPU).
        if shared.get("gpu"):
            gpu_total = counters[shared["threads"]]
            self._gpu_samples.append((now, gpu_total))
            gwin = [s for s in self._gpu_samples if now - s[0] <= 10.5]
            if len(gwin) >= 2 and gwin[-1][0] > gwin[0][0]:
                self.gpu_hashrate = (gwin[-1][1] - gwin[0][1]) / (gwin[-1][0] - gwin[0][0])
            else:
                self.gpu_hashrate = 0.0
        else:
            self.gpu_hashrate = 0.0

    def _update_protection(self) -> None:
        cfg = self.config_store.get()
        self.protection.refresh()
        reason = self.protection.evaluate(cfg)
        if reason != self.auto_pause_reason:
            if reason:
                log.info("Pausa automática: %s.", reason)
                self.stats.add_event(f"Pausa automática: {reason}", "warn")
            elif self.auto_pause_reason:
                log.info("Se reanuda la minería (%s ya no aplica).", self.auto_pause_reason.lower())
                self.stats.add_event("Minería reanudada automáticamente", "ok")
            self.auto_pause_reason = reason
            self._apply_pause()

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
            client = self._client
            job = self._current_job
            threads = len(self._workers)
            alive = sum(1 for w in self._workers if w.process.is_alive())

        pool_state = client.state if client else "desconectado"
        if not self.running:
            state, reason = ("error", self.last_error) if self.last_error else ("detenido", "")
        elif self.manual_pause:
            state, reason = "pausa", "Pausado manualmente"
        elif self.auto_pause_reason:
            state, reason = "pausa", self.auto_pause_reason
        elif pool_state != "conectado":
            detail = client.state_detail if client else ""
            if pool_state == "error":
                state, reason = "error", detail
            else:
                state, reason = "conectando", detail or "Conectando con el pool"
        elif job is None:
            state, reason = "conectando", "Esperando el primer trabajo del pool"
        else:
            state, reason = "minando", job["pool"]

        snapshot = self.stats.snapshot()
        data = {
            "version": __version__,
            "estado": state,
            "motivo": reason,
            "minando": self.running,
            "pausa_manual": self.manual_pause,
            "hashrate": round(self.hashrate, 1),
            "hashrate_maximo": round(self.measured_peak, 1),
            "hilos_activos": alive,
            "hilos": threads or cfg["hilos"],
            "cpus": os.cpu_count() or 1,
            "intensidad": cfg["intensidad"],
            "sesion_inicio": self.session_started if self.running else None,
            "configurado": validar_direccion(cfg["direccion"]).valida,
            "direccion": cfg["direccion"],
            "pool": {
                "estado": pool_state,
                "detalle": client.state_detail if client else "",
                "nombre": client.current_pool.nombre if client else "",
                "url": client.current_pool.url if client else "",
                "dificultad": client.difficulty if client else None,
                "conectado_desde": client.connected_since if client else None,
                "latencia_ms": round(client.latency_ms, 1) if client and client.latency_ms else None,
                "ultimo_trabajo": client.last_job_at if client else None,
            },
            "red": {
                "dificultad": self.network_difficulty,
                "altura": self.block_height,
            },
            "gpu": {
                "disponible": self.gpu_available,
                "activada": bool(cfg.get("gpu")),
                "funcionando": bool(self.running and self._gpu is not None
                                    and self._gpu.process.is_alive()),
                "nombre": self.gpu_name or (self.gpu_devices[0]["nombre"] if self.gpu_devices else ""),
                "error": self.gpu_error or (self.gpu_unavailable_reason
                                            if not self.gpu_available else ""),
                "hashrate": round(self.gpu_hashrate, 1),
                "dispositivos": self.gpu_devices,
            },
            "proteccion": self.protection.snapshot(cfg),
            "suspension_bloqueada": self.inhibitor.active,
            **snapshot,
        }
        if include_history:
            data["historial"] = {
                "rapido": list(self.history_fast),
                "lento": list(self.history_slow),
            }
        return data
