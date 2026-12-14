"""Estadísticas de minería: acciones aceptadas, hashes y tiempo, con guardado en disco.

A diferencia de Bitcoin (una lotería), en Monero con CPU recibes **acciones
aceptadas** de forma constante y el pool te paga en proporción. Por eso aquí lo
importante es el ritmo de acciones aceptadas y el tiempo minando, no una «mejor
dificultad» improbable.
"""

from __future__ import annotations

import logging
import threading
import time
from collections import deque
from pathlib import Path

from .configuracion import write_json_atomic

log = logging.getLogger("monero.stats")

_MAX_EVENTS = 60


class Stats:
    def __init__(self, path: Path):
        self.path = Path(path)
        self._lock = threading.RLock()
        self.totals = {"aceptadas": 0, "rechazadas": 0, "segundos_minando": 0.0, "hashes": 0}
        self.session = {"aceptadas": 0, "rechazadas": 0, "segundos_minando": 0.0, "hashes": 0,
                        "inicio": None, "ultima_aceptada": None}
        self.events: deque = deque(maxlen=_MAX_EVENTS)
        self._load()

    def _load(self) -> None:
        if not self.path.exists():
            return
        try:
            import json
            data = json.loads(self.path.read_text(encoding="utf-8"))
        except (OSError, ValueError):
            return
        if isinstance(data, dict):
            totals = data.get("totales") or {}
            for key in self.totals:
                if isinstance(totals.get(key), (int, float)):
                    self.totals[key] = totals[key]

    def start_session(self) -> None:
        with self._lock:
            self.session = {"aceptadas": 0, "rechazadas": 0, "segundos_minando": 0.0,
                            "hashes": 0, "inicio": time.time(), "ultima_aceptada": None}

    def add_delta(self, aceptadas: int, rechazadas: int, hashes: int, seconds: float) -> None:
        """Suma incrementos (XMRig informa totales acumulados; aquí van las diferencias)."""
        with self._lock:
            if aceptadas > 0:
                self.session["aceptadas"] += aceptadas
                self.totals["aceptadas"] += aceptadas
                self.session["ultima_aceptada"] = time.time()
            if rechazadas > 0:
                self.session["rechazadas"] += rechazadas
                self.totals["rechazadas"] += rechazadas
            if hashes > 0:
                self.session["hashes"] += hashes
                self.totals["hashes"] += hashes
            if seconds > 0:
                self.session["segundos_minando"] += seconds
                self.totals["segundos_minando"] += seconds

    def add_event(self, text: str, tipo: str = "info") -> None:
        with self._lock:
            self.events.appendleft({"hora": time.time(), "texto": text, "tipo": tipo})

    def snapshot(self) -> dict:
        with self._lock:
            session = dict(self.session)
            if session["inicio"]:
                session["segundos_minando"] = round(session["segundos_minando"], 1)
            return {
                "sesion": session,
                "totales": {k: (round(v, 1) if isinstance(v, float) else v)
                            for k, v in self.totals.items()},
                "eventos": list(self.events),
            }

    def save(self) -> None:
        with self._lock:
            data = {"totales": self.totals}
        try:
            write_json_atomic(self.path, data)
        except OSError as exc:
            log.debug("No se pudieron guardar las estadísticas: %s", exc)
