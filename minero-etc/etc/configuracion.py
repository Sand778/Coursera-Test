"""Configuración persistente de MineroETC: valores por defecto, validación y guardado seguro."""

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

log = logging.getLogger("etc.config")

APP_DIR_NAME = "MineroETC"

# Pools de Ethereum Classic no custodios (PPLNS): pagan directamente a tu dirección
# (tú eres el "usuario"), sin cuentas ni retiros. Con una GPU recibes pagos pequeños
# pero constantes.
POOLS_PREDEFINIDOS = [
    {
        "nombre": "2Miners (PPLNS, ~1 % comisión)",
        "url": "etc.2miners.com:1010",
        "tls": False,
        "contrasena": "x",
    },
    {
        "nombre": "WoolyPooly (PPLNS, ~0,9 % comisión)",
        "url": "pool.woolypooly.com:35000",
        "tls": False,
        "contrasena": "x",
    },
]

LOLMINER_VERSION = "1.95"


def data_dir() -> Path:
    override = os.environ.get("MINERO_DATA_DIR")
    if override:
        base = Path(override)
    elif sys.platform == "win32":
        base = Path(os.environ.get("APPDATA") or Path.home() / "AppData" / "Roaming") / APP_DIR_NAME
    elif sys.platform == "darwin":
        base = Path.home() / "Library" / "Application Support" / APP_DIR_NAME
    else:
        xdg = os.environ.get("XDG_DATA_HOME") or str(Path.home() / ".local" / "share")
        base = Path(xdg) / "mineroetc"
    base.mkdir(parents=True, exist_ok=True)
    return base


def _default_worker_name() -> str:
    name = re.sub(r"[^A-Za-z0-9_-]", "", platform.node().split(".")[0])[:20]
    return name or "mi-pc"


def default_config() -> dict:
    return {
        "version": 1,
        "direccion": "",
        "nombre_equipo": _default_worker_name(),
        "pools": copy.deepcopy(POOLS_PREDEFINIDOS),
        "modo": "eficiencia",        # "eficiencia" (lolMiner --mode b) o "rendimiento" (--mode a)
        "dispositivos": "ALL",       # ALL, NVIDIA, AMD
        "temperatura_maxima": 85,    # °C: lolMiner detiene la GPU (--tstop) a esta temperatura
        "horario_activo": False,
        "horario_inicio": "22:00",
        "horario_fin": "07:00",
        "evitar_suspension": True,
        "precio_kwh": 0.15,
        "consumo_watts": 120,
        "moneda": "USD",
        "puerto_panel": 8560,
        "minar_al_abrir": True,
        "lolminer_ruta": "",
        "permitir_descarga": True,
        "lolminer_version": LOLMINER_VERSION,
        "lolminer_sha256": "",       # opcional: firma SHA-256 esperada (verificación estricta)
    }


_TIME_RE = re.compile(r"^([01]?\d|2[0-3]):([0-5]\d)$")
_VERSION_RE = re.compile(r"^\d+\.\d+(\.\d+)?$")
_POOL_URL_RE = re.compile(r"^[A-Za-z0-9.\-]+:\d{2,5}$")


class ConfigError(ValueError):
    """Error de validación con mensaje listo para mostrar al usuario."""


def _clamp_number(value, low, high, default, integer=False):
    try:
        number = float(value)
    except (TypeError, ValueError):
        return default
    if number != number:
        return default
    number = min(high, max(low, number))
    return int(round(number)) if integer else number


def _normalize_pool_url(url: str) -> str:
    url = url.strip()
    url = re.sub(r"^[a-zA-Z0-9+]+://", "", url)
    return url.rstrip("/")


def normalize(raw: dict, strict: bool = False) -> dict:
    cfg = default_config()
    if not isinstance(raw, dict):
        return cfg

    address = str(raw.get("direccion", "") or "").strip()
    if address:
        result = validar_direccion(address)
        if not result.valida and strict:
            raise ConfigError(result.mensaje)
    cfg["direccion"] = address

    worker = re.sub(r"[^A-Za-z0-9_-]", "", str(raw.get("nombre_equipo", cfg["nombre_equipo"])))[:32]
    cfg["nombre_equipo"] = worker or cfg["nombre_equipo"]

    pools = []
    for item in raw.get("pools", cfg["pools"]) or []:
        if not isinstance(item, dict):
            continue
        url = _normalize_pool_url(str(item.get("url", "")))
        if not url:
            continue
        if not _POOL_URL_RE.match(url):
            if strict:
                raise ConfigError(
                    f"La dirección del pool «{url}» no es válida. Usa el formato servidor:puerto, "
                    "por ejemplo etc.2miners.com:1010."
                )
            continue
        pools.append({
            "nombre": str(item.get("nombre") or url)[:60],
            "url": url,
            "tls": bool(item.get("tls", False)),
            "contrasena": str(item.get("contrasena") or "x")[:120],
        })
    if not pools:
        if strict:
            raise ConfigError("Elige al menos un pool de Ethereum Classic.")
        pools = copy.deepcopy(POOLS_PREDEFINIDOS)
    cfg["pools"] = pools[:5]

    modo = str(raw.get("modo", "eficiencia")).lower()
    cfg["modo"] = modo if modo in ("eficiencia", "rendimiento") else "eficiencia"
    disp = str(raw.get("dispositivos", "ALL")).upper()
    cfg["dispositivos"] = disp if disp in ("ALL", "NVIDIA", "AMD") else "ALL"

    cfg["temperatura_maxima"] = _clamp_number(raw.get("temperatura_maxima"), 0, 110, 85, integer=True)
    if 0 < cfg["temperatura_maxima"] < 50:
        cfg["temperatura_maxima"] = 50
    cfg["precio_kwh"] = _clamp_number(raw.get("precio_kwh"), 0, 100, cfg["precio_kwh"])
    cfg["consumo_watts"] = _clamp_number(raw.get("consumo_watts"), 1, 5000, cfg["consumo_watts"], integer=True)
    cfg["puerto_panel"] = _clamp_number(raw.get("puerto_panel"), 1024, 65000, 8560, integer=True)
    moneda = str(raw.get("moneda", "USD")).upper()
    cfg["moneda"] = moneda if moneda in ("USD", "EUR") else "USD"

    for key in ("minar_al_abrir", "horario_activo", "evitar_suspension", "permitir_descarga"):
        if key in raw:
            cfg[key] = bool(raw[key])

    for key in ("horario_inicio", "horario_fin"):
        value = str(raw.get(key, cfg[key])).strip()
        match = _TIME_RE.match(value)
        if match:
            cfg[key] = f"{int(match.group(1)):02d}:{match.group(2)}"
        elif strict:
            raise ConfigError(f"La hora «{value}» no es válida; usa el formato HH:MM.")

    cfg["lolminer_ruta"] = str(raw.get("lolminer_ruta", "") or "").strip()
    version = str(raw.get("lolminer_version", LOLMINER_VERSION)).strip().lstrip("v")
    cfg["lolminer_version"] = version if _VERSION_RE.match(version) else LOLMINER_VERSION
    sha = str(raw.get("lolminer_sha256", "") or "").strip().lower()
    cfg["lolminer_sha256"] = sha if re.fullmatch(r"[0-9a-f]{64}", sha) else ""
    return cfg


class ConfigStore:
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
            log.error("Configuración dañada (%s). Copia en %s; se usan valores por defecto.", exc, backup)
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
        with self._lock:
            merged = {**self._config, **(changes or {})}
            cfg = normalize(merged, strict=True)
            self._write(cfg)
            self._config = cfg
            return copy.deepcopy(cfg)

    def _write(self, cfg: dict) -> None:
        write_json_atomic(self.path, cfg)


def write_json_atomic(path: Path, data) -> None:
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
