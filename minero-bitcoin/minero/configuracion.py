"""Configuración persistente: valores por defecto, validación y guardado seguro."""

from __future__ import annotations

import copy
import json
import logging
import os
import platform
import re
import sys
import tempfile
import threading
import time
from pathlib import Path

from .direcciones import validar_direccion
from .stratum import Pool, parse_pool_url

log = logging.getLogger("minero.config")

APP_DIR_NAME = "MineroBTC"

# Pools que aceptan dificultades muy bajas (aptas para CPU) y pagan
# directamente a tu dirección si tu equipo encuentra un bloque.
POOLS_PREDEFINIDOS = [
    {
        "nombre": "Public Pool (solo, 0 % comisión)",
        "url": "stratum+tcp://public-pool.io:21496",
        "contrasena": "x",
    },
    {
        "nombre": "CKPool Solo (2 % comisión)",
        "url": "stratum+tcp://solo.ckpool.org:3333",
        "contrasena": "x",
    },
]


def data_dir() -> Path:
    """Carpeta de datos del usuario según el sistema operativo."""
    override = os.environ.get("MINERO_DATA_DIR")
    if override:
        base = Path(override)
    elif sys.platform == "win32":
        base = Path(os.environ.get("APPDATA") or Path.home() / "AppData" / "Roaming") / APP_DIR_NAME
    elif sys.platform == "darwin":
        base = Path.home() / "Library" / "Application Support" / APP_DIR_NAME
    else:
        xdg = os.environ.get("XDG_DATA_HOME") or str(Path.home() / ".local" / "share")
        base = Path(xdg) / "minero-btc"
    base.mkdir(parents=True, exist_ok=True)
    return base


def _default_worker_name() -> str:
    name = re.sub(r"[^A-Za-z0-9_-]", "", platform.node().split(".")[0])[:20]
    return name or "mi-pc"


def default_config() -> dict:
    cpus = os.cpu_count() or 2
    return {
        "version": 1,
        "direccion": "",
        "nombre_equipo": _default_worker_name(),
        "pools": copy.deepcopy(POOLS_PREDEFINIDOS),
        "hilos": max(1, cpus - 1),
        "intensidad": 100,
        "prioridad_baja": True,
        "gpu": False,
        "gpu_dispositivo": None,
        "gpu_lote_log2": 0,
        "dificultad_sugerida": 0.0,
        "minar_al_abrir": True,
        "pausar_con_bateria": True,
        "temperatura_maxima": 85,
        "solo_inactivo": False,
        "minutos_inactividad": 5,
        "horario_activo": False,
        "horario_inicio": "22:00",
        "horario_fin": "07:00",
        "evitar_suspension": True,
        "precio_kwh": 0.15,
        "consumo_watts": 45,
        "moneda": "USD",
        "puerto_panel": 8547,
    }


_TIME_RE = re.compile(r"^([01]?\d|2[0-3]):([0-5]\d)$")


class ConfigError(ValueError):
    """Error de validación con mensaje listo para mostrar al usuario."""


def _clamp_number(value, low, high, default, integer=False):
    try:
        number = float(value)
    except (TypeError, ValueError):
        return default
    if number != number:  # NaN
        return default
    number = min(high, max(low, number))
    return int(round(number)) if integer else number


def normalize(raw: dict, strict: bool = False) -> dict:
    """Completa campos faltantes y ajusta valores fuera de rango.

    Con strict=True lanza ConfigError ante valores que el usuario debe corregir.
    """
    cfg = default_config()
    if not isinstance(raw, dict):
        return cfg
    cpus = os.cpu_count() or 2

    address = str(raw.get("direccion", "") or "").strip()
    if address:
        result = validar_direccion(address)
        if result.valida:
            if address.lower().startswith("bc1"):
                address = address.lower()
        elif strict:
            raise ConfigError(result.mensaje)
    cfg["direccion"] = address

    worker = re.sub(r"[^A-Za-z0-9_-]", "", str(raw.get("nombre_equipo", cfg["nombre_equipo"])))[:32]
    cfg["nombre_equipo"] = worker or cfg["nombre_equipo"]

    pools = []
    for item in raw.get("pools", cfg["pools"]) or []:
        if not isinstance(item, dict):
            continue
        url = str(item.get("url", "")).strip()
        if not url:
            continue
        try:
            parse_pool_url(url)
        except ValueError as exc:
            if strict:
                raise ConfigError(f"La dirección del pool «{url}» no es válida: {exc}.") from exc
            continue
        pools.append({
            "nombre": str(item.get("nombre") or url)[:60],
            "url": url,
            "contrasena": str(item.get("contrasena") or "x")[:120],
        })
    if not pools:
        if strict:
            raise ConfigError("Elige al menos un pool.")
        pools = copy.deepcopy(POOLS_PREDEFINIDOS)
    cfg["pools"] = pools[:5]

    cfg["hilos"] = _clamp_number(raw.get("hilos"), 1, cpus, cfg["hilos"], integer=True)
    cfg["intensidad"] = _clamp_number(raw.get("intensidad"), 10, 100, 100, integer=True)

    # GPU (tarjeta gráfica): opcional y desactivada por defecto.
    cfg["gpu"] = bool(raw.get("gpu", False))
    device = raw.get("gpu_dispositivo")
    if device is None or (isinstance(device, str) and not device.strip()):
        cfg["gpu_dispositivo"] = None
    else:
        cfg["gpu_dispositivo"] = _clamp_number(device, 0, 64, 0, integer=True)
    # Tamaño del lote de la GPU como potencia de dos (0 = automático). Límite 18–24.
    lote = _clamp_number(raw.get("gpu_lote_log2", 0), 0, 24, 0, integer=True)
    cfg["gpu_lote_log2"] = lote if lote == 0 or lote >= 18 else 18
    cfg["dificultad_sugerida"] = _clamp_number(raw.get("dificultad_sugerida"), 0, 1e12, 0.0)
    cfg["temperatura_maxima"] = _clamp_number(raw.get("temperatura_maxima"), 0, 105, 85, integer=True)
    if 0 < cfg["temperatura_maxima"] < 50:
        cfg["temperatura_maxima"] = 50
    cfg["minutos_inactividad"] = _clamp_number(raw.get("minutos_inactividad"), 1, 240, 5, integer=True)
    cfg["precio_kwh"] = _clamp_number(raw.get("precio_kwh"), 0, 100, cfg["precio_kwh"])
    cfg["consumo_watts"] = _clamp_number(raw.get("consumo_watts"), 1, 5000, cfg["consumo_watts"], integer=True)
    cfg["puerto_panel"] = _clamp_number(raw.get("puerto_panel"), 1024, 65000, 8547, integer=True)
    moneda = str(raw.get("moneda", "USD")).upper()
    cfg["moneda"] = moneda if moneda in ("USD", "EUR") else "USD"

    for key in ("prioridad_baja", "minar_al_abrir", "pausar_con_bateria", "solo_inactivo",
                "horario_activo", "evitar_suspension"):
        if key in raw:
            cfg[key] = bool(raw[key])

    for key in ("horario_inicio", "horario_fin"):
        value = str(raw.get(key, cfg[key])).strip()
        match = _TIME_RE.match(value)
        if match:
            cfg[key] = f"{int(match.group(1)):02d}:{match.group(2)}"
        elif strict:
            raise ConfigError(f"La hora «{value}» no es válida; usa el formato HH:MM.")
    return cfg


class ConfigStore:
    """Acceso seguro (con bloqueo y escritura atómica) al archivo de configuración."""

    def __init__(self, path: Path | None = None):
        self.path = path or data_dir() / "config.json"
        self._lock = threading.RLock()
        self._config = self._load()

    def _load(self) -> dict:
        if not self.path.exists():
            cfg = default_config()
            self._write(cfg)
            return cfg
        try:
            raw = json.loads(self.path.read_text(encoding="utf-8"))
        except (OSError, ValueError) as exc:
            backup = self.path.with_name(f"config.corrupto-{int(time.time())}.json")
            log.error("Configuración dañada (%s). Copia guardada en %s; se usan valores por defecto.",
                      exc, backup)
            try:
                self.path.replace(backup)
            except OSError:
                pass
            raw = {}
        cfg = normalize(raw)
        self._write(cfg)
        return cfg

    def get(self) -> dict:
        with self._lock:
            return copy.deepcopy(self._config)

    def update(self, changes: dict) -> dict:
        """Aplica cambios validados; lanza ConfigError si algo no es válido."""
        with self._lock:
            merged = {**self._config, **(changes or {})}
            cfg = normalize(merged, strict=True)
            self._write(cfg)
            self._config = cfg
            return copy.deepcopy(cfg)

    def _write(self, cfg: dict) -> None:
        write_json_atomic(self.path, cfg)


def write_json_atomic(path: Path, data) -> None:
    """Escribe JSON sin riesgo de dejar el archivo a medias si se corta la luz."""
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, tmp = tempfile.mkstemp(prefix=path.name, suffix=".tmp", dir=str(path.parent))
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as handle:
            json.dump(data, handle, ensure_ascii=False, indent=2)
            handle.flush()
            os.fsync(handle.fileno())
        os.replace(tmp, path)
    except BaseException:
        try:
            os.unlink(tmp)
        except OSError:
            pass
        raise


def build_pools(cfg: dict) -> list[Pool]:
    user = cfg["direccion"]
    if cfg.get("nombre_equipo"):
        user = f"{user}.{cfg['nombre_equipo']}"
    return [Pool(p["nombre"], p["url"], user, p.get("contrasena") or "x") for p in cfg["pools"]]
