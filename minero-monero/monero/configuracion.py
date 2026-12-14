"""Configuración persistente de MineroXMR: valores por defecto, validación y guardado seguro."""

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

log = logging.getLogger("monero.config")

APP_DIR_NAME = "MineroXMR"

# Pools de Monero conocidos y no custodios: pagan directamente a tu dirección
# (tú eres el "usuario"), sin cuentas ni retiros. Son PPLNS (reparten el premio
# según el trabajo aportado), así que con una CPU recibes pagos pequeños pero
# constantes, no una lotería.
POOLS_PREDEFINIDOS = [
    {
        "nombre": "SupportXMR (PPLNS, ~0,6 % comisión)",
        "url": "pool.supportxmr.com:3333",
        "tls": False,
        "contrasena": "x",
    },
    {
        "nombre": "HashVault (PPLNS, ~0,9 % comisión)",
        "url": "pool.hashvault.pro:3333",
        "tls": False,
        "contrasena": "x",
    },
]

# Versión de XMRig que la aplicación descarga por defecto (se puede cambiar).
XMRIG_VERSION = "6.22.2"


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
        base = Path(xdg) / "mineroxmr"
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
        "intensidad": 75,          # % de los núcleos lógicos que usará XMRig
        "usar_gpu": False,         # usar también la GPU (OpenCL) — poco eficiente en Monero
        "gpu_plataforma": "NVIDIA",  # NVIDIA, AMD o INTEL
        "prioridad_baja": True,
        "huge_pages": True,        # páginas grandes: gran mejora de velocidad en RandomX
        "donate_level": 1,         # donación interna de XMRig (mínimo 1 %)
        "minar_al_abrir": True,
        "pausar_con_bateria": True,
        "pausar_si_activo": False,  # pausar cuando usas el equipo (XMRig: pause-on-active)
        "segundos_inactividad": 10,
        "temperatura_maxima": 85,
        "horario_activo": False,
        "horario_inicio": "22:00",
        "horario_fin": "07:00",
        "evitar_suspension": True,
        "precio_kwh": 0.15,
        "consumo_watts": 90,
        "moneda": "USD",
        "puerto_panel": 8550,
        "xmrig_ruta": "",           # ruta a un xmrig que ya tengas (vacío = buscar/descargar)
        "permitir_descarga": True,  # permitir descargar XMRig automáticamente (verificado)
        "xmrig_version": XMRIG_VERSION,
    }


_TIME_RE = re.compile(r"^([01]?\d|2[0-3]):([0-5]\d)$")
_VERSION_RE = re.compile(r"^\d+\.\d+\.\d+$")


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


_POOL_URL_RE = re.compile(r"^[A-Za-z0-9.\-]+:\d{2,5}$")


def _normalize_pool_url(url: str) -> str:
    url = url.strip()
    # Acepta que el usuario pegue "stratum+tcp://host:puerto" y lo reduce a host:puerto.
    url = re.sub(r"^[a-zA-Z0-9+]+://", "", url)
    url = url.rstrip("/")
    return url


def normalize(raw: dict, strict: bool = False) -> dict:
    """Completa campos faltantes y ajusta valores fuera de rango.

    Con strict=True lanza ConfigError ante valores que el usuario debe corregir.
    """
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
                    "por ejemplo pool.supportxmr.com:3333."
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
            raise ConfigError("Elige al menos un pool de Monero.")
        pools = copy.deepcopy(POOLS_PREDEFINIDOS)
    cfg["pools"] = pools[:5]

    cfg["intensidad"] = _clamp_number(raw.get("intensidad"), 10, 100, cfg["intensidad"], integer=True)
    cfg["donate_level"] = _clamp_number(raw.get("donate_level"), 1, 100, 1, integer=True)
    cfg["usar_gpu"] = bool(raw.get("usar_gpu", False))
    plataforma = str(raw.get("gpu_plataforma", "NVIDIA")).upper()
    cfg["gpu_plataforma"] = plataforma if plataforma in ("NVIDIA", "AMD", "INTEL") else "NVIDIA"
    cfg["temperatura_maxima"] = _clamp_number(raw.get("temperatura_maxima"), 0, 105, 85, integer=True)
    if 0 < cfg["temperatura_maxima"] < 50:
        cfg["temperatura_maxima"] = 50
    cfg["segundos_inactividad"] = _clamp_number(raw.get("segundos_inactividad"), 2, 600, 10, integer=True)
    cfg["precio_kwh"] = _clamp_number(raw.get("precio_kwh"), 0, 100, cfg["precio_kwh"])
    cfg["consumo_watts"] = _clamp_number(raw.get("consumo_watts"), 1, 5000, cfg["consumo_watts"], integer=True)
    cfg["puerto_panel"] = _clamp_number(raw.get("puerto_panel"), 1024, 65000, 8550, integer=True)
    moneda = str(raw.get("moneda", "USD")).upper()
    cfg["moneda"] = moneda if moneda in ("USD", "EUR") else "USD"

    for key in ("prioridad_baja", "huge_pages", "minar_al_abrir", "pausar_con_bateria",
                "pausar_si_activo", "horario_activo", "evitar_suspension", "permitir_descarga"):
        if key in raw:
            cfg[key] = bool(raw[key])

    for key in ("horario_inicio", "horario_fin"):
        value = str(raw.get(key, cfg[key])).strip()
        match = _TIME_RE.match(value)
        if match:
            cfg[key] = f"{int(match.group(1)):02d}:{match.group(2)}"
        elif strict:
            raise ConfigError(f"La hora «{value}» no es válida; usa el formato HH:MM.")

    ruta = str(raw.get("xmrig_ruta", "") or "").strip()
    cfg["xmrig_ruta"] = ruta
    version = str(raw.get("xmrig_version", XMRIG_VERSION)).strip().lstrip("v")
    cfg["xmrig_version"] = version if _VERSION_RE.match(version) else XMRIG_VERSION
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
            log.error("Configuración dañada (%s). Copia en %s; se usan valores por defecto.",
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
