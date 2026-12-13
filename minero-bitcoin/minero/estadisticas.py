"""Estadísticas de minería: sesión actual y totales históricos persistentes."""

from __future__ import annotations

import json
import logging
import threading
import time
from collections import deque
from pathlib import Path

from .configuracion import write_json_atomic

log = logging.getLogger("minero.stats")

_PERSISTED_KEYS = (
    "hashes_totales", "acciones_aceptadas", "acciones_rechazadas", "acciones_obsoletas",
    "mejor_dificultad", "bloques_encontrados", "segundos_minando", "primera_ejecucion",
)


class Stats:
    def __init__(self, path: Path):
        self.path = path
        self._lock = threading.Lock()
        self.totals = {key: 0 for key in _PERSISTED_KEYS}
        self.totals["mejor_dificultad"] = 0.0
        self.totals["primera_ejecucion"] = time.time()
        self._load()
        self.reset_session()
        self.recent_shares: deque = deque(maxlen=50)
        self.events: deque = deque(maxlen=20)

    def _load(self) -> None:
        if not self.path.exists():
            return
        try:
            data = json.loads(self.path.read_text(encoding="utf-8"))
            for key in _PERSISTED_KEYS:
                if key in data and isinstance(data[key], (int, float)):
                    self.totals[key] = data[key]
        except (OSError, ValueError) as exc:
            log.warning("No se pudieron leer las estadísticas guardadas: %s", exc)

    def reset_session(self) -> None:
        with self._lock:
            self.session = {
                "inicio": None,
                "hashes": 0,
                "aceptadas": 0,
                "rechazadas": 0,
                "obsoletas": 0,
                "mejor_dificultad": 0.0,
                "segundos_minando": 0.0,
                "ultima_aceptada": None,
                "ultimo_rechazo": "",
            }

    def start_session(self) -> None:
        self.reset_session()
        with self._lock:
            self.session["inicio"] = time.time()

    def add_hashes(self, count: int, seconds_mining: float) -> None:
        with self._lock:
            self.session["hashes"] += count
            self.totals["hashes_totales"] += count
            self.session["segundos_minando"] += seconds_mining
            self.totals["segundos_minando"] += seconds_mining

    def record_best(self, difficulty: float) -> bool:
        """Registra la mejor dificultad. Devuelve True si es un récord histórico."""
        with self._lock:
            if difficulty > self.session["mejor_dificultad"]:
                self.session["mejor_dificultad"] = difficulty
            if difficulty > self.totals["mejor_dificultad"]:
                self.totals["mejor_dificultad"] = difficulty
                return True
        return False

    def record_share(self, accepted: bool, difficulty: float, reason: str = "", latency_ms=None) -> None:
        with self._lock:
            if accepted:
                self.session["aceptadas"] += 1
                self.totals["acciones_aceptadas"] += 1
                self.session["ultima_aceptada"] = time.time()
            else:
                self.session["rechazadas"] += 1
                self.totals["acciones_rechazadas"] += 1
                self.session["ultimo_rechazo"] = reason
            self.recent_shares.appendleft({
                "hora": time.time(),
                "aceptada": accepted,
                "dificultad": difficulty,
                "motivo": reason,
                "latencia_ms": round(latency_ms, 1) if latency_ms is not None else None,
            })

    def record_stale(self) -> None:
        with self._lock:
            self.session["obsoletas"] += 1
            self.totals["acciones_obsoletas"] += 1

    def record_block(self) -> None:
        with self._lock:
            self.totals["bloques_encontrados"] += 1

    def add_event(self, text: str, kind: str = "info") -> None:
        with self._lock:
            self.events.appendleft({"hora": time.time(), "texto": text, "tipo": kind})

    def snapshot(self) -> dict:
        with self._lock:
            return {
                "sesion": dict(self.session),
                "totales": dict(self.totals),
                "acciones_recientes": list(self.recent_shares)[:15],
                "eventos": list(self.events),
            }

    def save(self) -> None:
        with self._lock:
            data = dict(self.totals)
        try:
            write_json_atomic(self.path, data)
        except OSError as exc:
            log.warning("No se pudieron guardar las estadísticas: %s", exc)
