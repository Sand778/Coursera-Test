"""Proceso trabajador: el bucle que calcula hashes en un núcleo del procesador.

Cada trabajador es un proceso independiente (no un hilo) para aprovechar todos
los núcleos. Se comunica con el proceso principal mediante:

* una cola de trabajos propia (recibe el trabajo más reciente del pool),
* una cola de resultados compartida (envía acciones/"shares" y mejores hashes),
* memoria compartida para contadores de hashes, pausa e intensidad.

Optimización principal: el "midstate". Los primeros 64 bytes del encabezado no
cambian al variar el nonce, así que su estado SHA-256 se calcula una vez y se
copia para cada nonce, ahorrando casi la mitad del trabajo del primer hash.
"""

from __future__ import annotations

import hashlib
import os
import queue
import random
import struct
import sys
import time

from .bitcoin import NONCE_SPACE, hash_to_difficulty
from .trabajo import build_header_prefix, extranonce2_bytes

_PACK_NONCE = struct.Struct("<I").pack
_TARGET_CHUNK_SECONDS = 0.25
_MIN_CHUNK = 2_000
_MAX_CHUNK = 2_000_000


def set_low_priority() -> None:
    """Baja la prioridad del proceso para que el equipo siga respondiendo."""
    try:
        if sys.platform == "win32":
            import ctypes

            idle_priority_class = 0x00000040
            handle = ctypes.windll.kernel32.GetCurrentProcess()
            ctypes.windll.kernel32.SetPriorityClass(handle, idle_priority_class)
        else:
            os.nice(19)
    except Exception:  # noqa: BLE001 - la prioridad es una mejora opcional
        pass


def scan_nonces(midstate, tail12: bytes, start: int, end: int, threshold_be: bytes):
    """Recorre nonces [start, end) y devuelve los hashes <= umbral.

    El hash se compara invertido (big-endian) contra el umbral, lo que equivale
    a comparar los números y se hace en C dentro de Python, muy rápido.
    """
    found = []
    sha256 = hashlib.sha256
    pack = _PACK_NONCE
    for nonce in range(start, end):
        ctx = midstate.copy()
        ctx.update(tail12 + pack(nonce))
        hash_be = sha256(ctx.digest()).digest()[::-1]
        if hash_be <= threshold_be:
            found.append((nonce, hash_be))
    return found


class _Scanner:
    """Estado de búsqueda de un trabajo concreto dentro de un trabajador."""

    def __init__(self, job: dict, index: int, stride: int):
        self.job = job
        self.seq = job["seq"]
        self.share_target = job["share_target"]
        self.en2_size = job["extranonce2_size"]
        self.index = index
        self.stride = max(1, stride)
        # Cada hilo usa extranonce2 = índice + hilos × k, así nunca repiten trabajo
        # entre sí. k empieza en un valor aleatorio para que un hilo reiniciado no
        # repita acciones ya enviadas (el pool las rechazaría como duplicadas).
        space = 1 << (8 * self.en2_size) if self.en2_size > 0 else 1
        self.slots = max(1, space // self.stride)
        self.k = random.randrange(self.slots)
        self.nonce = NONCE_SPACE  # fuerza preparar el primer extranonce2
        self.en2 = b""
        self.midstate = None
        self.tail12 = b""

    def update_target(self, job: dict) -> None:
        self.share_target = job["share_target"]

    def _next_extranonce(self) -> None:
        counter = self.index + self.stride * (self.k % self.slots)
        self.k += 1
        self.en2 = extranonce2_bytes(counter, self.en2_size)
        prefix = build_header_prefix(self.job, self.en2)
        self.midstate = hashlib.sha256(prefix[:64])
        self.tail12 = prefix[64:76]
        self.nonce = 0

    def chunk(self, size: int):
        if self.nonce >= NONCE_SPACE:
            self._next_extranonce()
        start = self.nonce
        end = min(start + size, NONCE_SPACE)
        self.nonce = end
        return start, end


def worker_main(index, stride, job_queue, result_queue, counters, paused, intensity, stop_event,
                low_priority=True):
    """Punto de entrada del proceso trabajador."""
    if low_priority:
        set_low_priority()

    scanner: _Scanner | None = None
    best_be = b"\xff" * 32
    chunk_size = 20_000

    def drain_jobs(block: bool) -> dict | None:
        latest = None
        try:
            latest = job_queue.get(timeout=0.5) if block else job_queue.get_nowait()
            while True:
                latest = job_queue.get_nowait()
        except queue.Empty:
            pass
        except (EOFError, OSError):
            stop_event.set()
        return latest

    try:
        while not stop_event.is_set():
            new_job = drain_jobs(block=scanner is None)
            if new_job is not None:
                if new_job.get("seq") is None:  # mensaje de "sin trabajo"
                    scanner = None
                    continue
                if scanner is not None and new_job["seq"] == scanner.seq:
                    scanner.update_target(new_job)
                else:
                    scanner = _Scanner(new_job, index, stride)
            if scanner is None:
                continue
            if paused.value:
                time.sleep(0.25)
                continue

            start, end = scanner.chunk(chunk_size)
            threshold = max(scanner.share_target.to_bytes(32, "big"), best_be)
            began = time.perf_counter()
            hits = scan_nonces(scanner.midstate, scanner.tail12, start, end, threshold)
            elapsed = max(time.perf_counter() - began, 1e-6)
            counters[index] += end - start

            for nonce, hash_be in hits:
                hash_value = int.from_bytes(hash_be, "big")
                if hash_be < best_be:
                    best_be = hash_be
                    result_queue.put(("best", index, hash_to_difficulty(hash_be[::-1])))
                if hash_value <= scanner.share_target:
                    result_queue.put((
                        "share", index, scanner.seq, scanner.en2.hex(), nonce, hash_be.hex(),
                    ))

            # Ajusta el tamaño del bloque para revisar trabajos nuevos ~4 veces por segundo.
            rate = (end - start) / elapsed
            chunk_size = int(min(_MAX_CHUNK, max(_MIN_CHUNK, rate * _TARGET_CHUNK_SECONDS)))

            # Control de intensidad: trabaja una fracción del tiempo y descansa el resto.
            level = min(1.0, max(0.05, float(intensity.value)))
            if level < 0.999:
                stop_event.wait(elapsed * (1.0 - level) / level)
    except KeyboardInterrupt:
        pass
    except Exception as exc:  # noqa: BLE001 - se informa al proceso principal
        try:
            result_queue.put(("error", index, f"{type(exc).__name__}: {exc}"))
        except Exception:  # noqa: BLE001
            pass
        raise


# --------------------------------------------------------------------------------------
# Prueba de rendimiento
# --------------------------------------------------------------------------------------

def _benchmark_one(seconds: float) -> int:
    prefix = bytes(range(76))
    midstate = hashlib.sha256(prefix[:64])
    tail = prefix[64:76]
    impossible = b"\x00" * 32
    done = 0
    deadline = time.perf_counter() + seconds
    while time.perf_counter() < deadline:
        scan_nonces(midstate, tail, done, done + 20_000, impossible)
        done += 20_000
    return done


def _benchmark_entry(seconds, out_queue):
    set_low_priority()
    out_queue.put(_benchmark_one(seconds))


def benchmark(threads: int = 1, seconds: float = 5.0) -> float:
    """Mide la velocidad real (hashes por segundo) con el número de hilos indicado."""
    if threads <= 1:
        began = time.perf_counter()
        hashes = _benchmark_one(seconds)
        return hashes / (time.perf_counter() - began)
    import multiprocessing as mp

    ctx = mp.get_context("spawn")
    out = ctx.Queue()
    procs = [ctx.Process(target=_benchmark_entry, args=(seconds, out), daemon=True)
             for _ in range(threads)]
    for proc in procs:
        proc.start()
    total = 0
    for _ in procs:
        total += out.get(timeout=seconds + 60)
    for proc in procs:
        proc.join(timeout=5)
    return total / seconds
