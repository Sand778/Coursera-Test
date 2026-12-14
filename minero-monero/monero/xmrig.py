"""Gestión de XMRig: descarga verificada, configuración, proceso y API HTTP.

XMRig es el minero de RandomX (el algoritmo de Monero) más eficiente que existe,
y es de código abierto. En lugar de reinventarlo (sería miles de veces más lento
en Python), MineroXMR lo usa como motor:

* **Descarga** el binario oficial de XMRig desde GitHub y **verifica su firma
  SHA-256** contra el archivo SHA256SUMS de la misma versión, para asegurarse de
  que no esté alterado. (También puedes indicar la ruta de un XMRig que ya tengas.)
* **Genera su configuración** (`config.json`) a partir de tus ajustes: tu
  dirección, el pool, el porcentaje de CPU, páginas grandes, protecciones, etc.
* **Lo lanza y lo supervisa**, y lee sus estadísticas y lo pausa/reanuda por su
  **API HTTP local** (solo accesible desde tu propia computadora).

Seguridad: el binario se verifica por SHA-256; la API HTTP escucha solo en
127.0.0.1 y exige un token secreto generado en cada arranque.
"""

from __future__ import annotations

import hashlib
import json
import logging
import os
import platform
import shutil
import ssl
import subprocess
import sys
import tarfile
import urllib.request
import zipfile
from pathlib import Path

log = logging.getLogger("monero.xmrig")

_RELEASE_BASE = "https://github.com/xmrig/xmrig/releases/download"
_CONNECT_TIMEOUT = 30


class XmrigError(Exception):
    """Error con un mensaje pensado para mostrarse al usuario."""


# --------------------------------------------------------------------------------------
# Plataforma y nombres de archivo
# --------------------------------------------------------------------------------------

def binary_filename() -> str:
    return "xmrig.exe" if sys.platform == "win32" else "xmrig"


def asset_name(version: str) -> str:
    """Nombre del archivo de la release de XMRig para este sistema operativo."""
    version = version.lstrip("v")
    machine = platform.machine().lower()
    if sys.platform == "win32":
        return f"xmrig-{version}-msvc-win64.zip"
    if sys.platform == "darwin":
        arch = "arm64" if machine in ("arm64", "aarch64") else "x64"
        return f"xmrig-{version}-macos-{arch}.tar.gz"
    # Linux: build estático y portable.
    if machine in ("aarch64", "arm64"):
        return f"xmrig-{version}-linux-static-arm64.tar.gz"
    return f"xmrig-{version}-linux-static-x64.tar.gz"


def download_urls(version: str) -> tuple[str, str]:
    """(url del archivo, url de SHA256SUMS) para una versión dada."""
    version = version.lstrip("v")
    asset = asset_name(version)
    return (f"{_RELEASE_BASE}/v{version}/{asset}",
            f"{_RELEASE_BASE}/v{version}/SHA256SUMS")


# --------------------------------------------------------------------------------------
# Localizar / descargar el binario
# --------------------------------------------------------------------------------------

def _candidate_paths(cfg: dict, data_dir: Path, project_dir: Path) -> list[Path]:
    name = binary_filename()
    version = cfg.get("xmrig_version", "")
    paths: list[Path] = []
    custom = str(cfg.get("xmrig_ruta") or "").strip()
    if custom:
        p = Path(custom)
        paths.append(p / name if p.is_dir() else p)
    paths.append(project_dir / "xmrig" / name)
    paths.append(project_dir / name)
    if version:
        paths.append(data_dir / "xmrig" / version / name)
    paths.append(data_dir / "xmrig" / name)
    return paths


def locate_binary(cfg: dict, data_dir: Path, project_dir: Path) -> Path | None:
    """Busca un XMRig ya disponible (ruta configurada, junto a la app, descargado o en PATH)."""
    for path in _candidate_paths(cfg, data_dir, project_dir):
        if path.is_file():
            return path.resolve()
    found = shutil.which("xmrig")
    return Path(found).resolve() if found else None


def parse_sha256sums(text: str, asset: str) -> str | None:
    """Extrae el hash SHA-256 esperado de un archivo SHA256SUMS para un asset dado."""
    for line in text.splitlines():
        parts = line.split()
        if len(parts) >= 2 and parts[1].lstrip("*").endswith(asset):
            return parts[0].lower()
    return None


def _http_get(url: str, binary: bool = False):
    opener = urllib.request.build_opener()
    req = urllib.request.Request(url, headers={"User-Agent": "MineroXMR"})
    with opener.open(req, timeout=_CONNECT_TIMEOUT) as resp:
        data = resp.read()
    return data if binary else data.decode("utf-8", "replace")


def _sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as handle:
        for chunk in iter(lambda: handle.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def _extract(archive: Path, dest_dir: Path) -> Path:
    """Extrae xmrig del archivo descargado y devuelve la ruta al ejecutable."""
    dest_dir.mkdir(parents=True, exist_ok=True)
    name = binary_filename()
    if archive.suffix == ".zip":
        with zipfile.ZipFile(archive) as zf:
            member = next((m for m in zf.namelist() if m.replace("\\", "/").endswith("/" + name)
                           or m == name), None)
            if member is None:
                raise XmrigError("El archivo descargado de XMRig no contiene el ejecutable esperado.")
            with zf.open(member) as src, open(dest_dir / name, "wb") as out:
                shutil.copyfileobj(src, out)
    else:
        with tarfile.open(archive, "r:*") as tf:
            member = next((m for m in tf.getmembers()
                           if m.isfile() and m.name.replace("\\", "/").split("/")[-1] == name), None)
            if member is None:
                raise XmrigError("El archivo descargado de XMRig no contiene el ejecutable esperado.")
            with tf.extractfile(member) as src, open(dest_dir / name, "wb") as out:  # type: ignore[arg-type]
                shutil.copyfileobj(src, out)
    target = dest_dir / name
    if sys.platform != "win32":
        target.chmod(0o755)
    return target


def download_binary(cfg: dict, data_dir: Path, progress=None) -> Path:
    """Descarga XMRig, verifica su SHA-256 y lo extrae. Devuelve la ruta al ejecutable."""
    version = cfg.get("xmrig_version") or ""
    asset = asset_name(version)
    url, sums_url = download_urls(version)

    def say(msg: str) -> None:
        log.info("%s", msg)
        if progress:
            progress(msg)

    say(f"Descargando la lista de firmas de XMRig {version}…")
    try:
        sums = _http_get(sums_url)
    except Exception as exc:  # noqa: BLE001
        raise XmrigError(
            "No se pudo descargar XMRig (sin conexión o GitHub no accesible). "
            "Puedes descargarlo tú de https://xmrig.com/download y poner la ruta del "
            f"ejecutable en Configuración. Detalle: {exc}"
        ) from exc
    expected = parse_sha256sums(sums, asset)
    if not expected:
        raise XmrigError(f"No se encontró la firma de «{asset}» en SHA256SUMS de la versión {version}.")

    dest_root = data_dir / "xmrig" / version
    dest_root.mkdir(parents=True, exist_ok=True)
    archive = dest_root / asset
    say(f"Descargando XMRig {version} ({asset})…")
    try:
        data = _http_get(url, binary=True)
    except Exception as exc:  # noqa: BLE001
        raise XmrigError(f"No se pudo descargar XMRig: {exc}") from exc
    archive.write_bytes(data)

    say("Verificando la firma SHA-256…")
    actual = _sha256_file(archive)
    if actual != expected:
        try:
            archive.unlink()
        except OSError:
            pass
        raise XmrigError(
            "La firma SHA-256 del XMRig descargado NO coincide con la oficial; se descartó "
            "por seguridad. Inténtalo de nuevo o descárgalo manualmente."
        )
    say("Firma correcta. Extrayendo…")
    binary = _extract(archive, dest_root)
    try:
        archive.unlink()
    except OSError:
        pass
    say("XMRig listo.")
    return binary


def ensure_binary(cfg: dict, data_dir: Path, project_dir: Path, progress=None) -> Path:
    """Devuelve la ruta a XMRig; lo descarga (verificado) si hace falta y está permitido."""
    existing = locate_binary(cfg, data_dir, project_dir)
    if existing:
        return existing
    if not cfg.get("permitir_descarga", True):
        raise XmrigError(
            "No se encontró XMRig y la descarga automática está desactivada. Descárgalo de "
            "https://xmrig.com/download y escribe la ruta del ejecutable en Configuración."
        )
    return download_binary(cfg, data_dir, progress)


# --------------------------------------------------------------------------------------
# Generar la configuración de XMRig
# --------------------------------------------------------------------------------------

def build_config(cfg: dict, address: str, http_port: int, http_token: str,
                 log_path: Path) -> dict:
    """Construye el config.json de XMRig a partir de los ajustes del usuario."""
    worker = cfg.get("nombre_equipo") or "mi-pc"
    pools = []
    for pool in cfg.get("pools", []):
        pools.append({
            "url": pool["url"],
            "user": address,
            "pass": pool.get("contrasena") or worker,
            "rig-id": worker,
            "keepalive": True,
            "enabled": True,
            "tls": bool(pool.get("tls", False)),
            "coin": "monero",
        })
    return {
        "autosave": False,
        "background": False,
        "colors": False,
        "title": False,
        "donate-level": int(cfg.get("donate_level", 1)),
        "donate-over-proxy": int(cfg.get("donate_level", 1)),
        "cpu": {
            "enabled": True,
            "huge-pages": bool(cfg.get("huge_pages", True)),
            "huge-pages-jit": bool(cfg.get("huge_pages", True)),
            "priority": 1 if cfg.get("prioridad_baja", True) else None,
            "max-threads-hint": int(cfg.get("intensidad", 75)),
            "yield": True,
        },
        "randomx": {"init": -1, "mode": "auto", "1gb-pages": False},
        # GPU opcional (OpenCL). Para Monero (RandomX) suele rendir peor que la CPU
        # y gastar más electricidad; por eso está desactivada salvo que el usuario la active.
        "opencl": {
            "enabled": bool(cfg.get("usar_gpu", False)),
            "cache": True,
            "loader": None,
            "platform": str(cfg.get("gpu_plataforma", "NVIDIA")),
        },
        "cuda": {"enabled": False},
        "pools": pools,
        "pause-on-battery": bool(cfg.get("pausar_con_bateria", True)),
        "pause-on-active": (int(cfg.get("segundos_inactividad", 10))
                            if cfg.get("pausar_si_activo") else False),
        "api": {"id": None, "worker-id": worker},
        "http": {
            "enabled": True,
            "host": "127.0.0.1",
            "port": int(http_port),
            "access-token": http_token,
            "restricted": False,
        },
        "log-file": str(log_path),
        "print-time": 60,
        "health-print-time": 60,
        "retries": 5,
        "retry-pause": 5,
        "user-agent": None,
        "dns": {"ipv6": False},
    }


def write_config(config: dict, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(config, indent=2), encoding="utf-8")


# --------------------------------------------------------------------------------------
# Proceso de XMRig
# --------------------------------------------------------------------------------------

class XmrigProcess:
    """Lanza y detiene el proceso de XMRig."""

    def __init__(self, binary: Path, config_path: Path, log_path: Path):
        self.binary = Path(binary)
        self.config_path = Path(config_path)
        self.log_path = Path(log_path)
        self.process: subprocess.Popen | None = None

    def start(self) -> None:
        if self.is_alive():
            return
        creationflags = 0
        if sys.platform == "win32":
            creationflags = getattr(subprocess, "CREATE_NO_WINDOW", 0)
        log_handle = open(self.log_path, "ab", buffering=0)  # noqa: SIM115
        self._log_handle = log_handle
        self.process = subprocess.Popen(
            [str(self.binary), "--config", str(self.config_path)],
            cwd=str(self.binary.parent),
            stdout=log_handle,
            stderr=subprocess.STDOUT,
            stdin=subprocess.DEVNULL,
            creationflags=creationflags,
        )
        log.info("XMRig iniciado (PID %s).", self.process.pid)

    def is_alive(self) -> bool:
        return self.process is not None and self.process.poll() is None

    def exitcode(self):
        return self.process.poll() if self.process else None

    def stop(self, timeout: float = 8.0) -> None:
        proc = self.process
        if proc is None:
            return
        if proc.poll() is None:
            proc.terminate()
            try:
                proc.wait(timeout=timeout)
            except subprocess.TimeoutExpired:
                proc.kill()
                try:
                    proc.wait(timeout=3)
                except subprocess.TimeoutExpired:
                    pass
        self.process = None
        handle = getattr(self, "_log_handle", None)
        if handle:
            try:
                handle.close()
            except OSError:
                pass


# --------------------------------------------------------------------------------------
# Cliente de la API HTTP de XMRig
# --------------------------------------------------------------------------------------

class XmrigClient:
    """Lee estadísticas y pausa/reanuda XMRig por su API HTTP local."""

    def __init__(self, port: int, token: str, host: str = "127.0.0.1"):
        self.port = port
        self.token = token
        self.host = host
        # Nunca pasar por un proxy para hablar con 127.0.0.1.
        self._opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))

    def _request(self, path: str, method: str = "GET", body: dict | None = None,
                 timeout: float = 4.0) -> dict:
        url = f"http://{self.host}:{self.port}{path}"
        data = json.dumps(body).encode() if body is not None else None
        headers = {"Authorization": f"Bearer {self.token}"}
        if data is not None:
            headers["Content-Type"] = "application/json"
        req = urllib.request.Request(url, data=data, headers=headers, method=method)
        with self._opener.open(req, timeout=timeout) as resp:
            raw = resp.read().decode("utf-8", "replace")
        return json.loads(raw) if raw else {}

    def summary(self, timeout: float = 4.0) -> dict:
        return self._request("/2/summary", timeout=timeout)

    def backends(self, timeout: float = 4.0):
        return self._request("/2/backends", timeout=timeout)

    def pause(self) -> bool:
        try:
            self._request("/json_rpc", method="POST", body={"method": "pause", "id": 1})
            return True
        except Exception as exc:  # noqa: BLE001
            log.debug("No se pudo pausar XMRig: %s", exc)
            return False

    def resume(self) -> bool:
        try:
            self._request("/json_rpc", method="POST", body={"method": "resume", "id": 1})
            return True
        except Exception as exc:  # noqa: BLE001
            log.debug("No se pudo reanudar XMRig: %s", exc)
            return False


def parse_summary(summary: dict) -> dict:
    """Extrae de /2/summary los datos que muestra el panel, de forma tolerante."""
    hashrate = (summary.get("hashrate") or {}).get("total") or []
    current = hashrate[0] if hashrate and hashrate[0] is not None else 0.0
    results = summary.get("results") or {}
    connection = summary.get("connection") or {}
    shares_good = results.get("shares_good") or 0
    shares_total = results.get("shares_total") or 0
    cpu = summary.get("cpu") or {}
    return {
        "hashrate": round(float(current or 0.0), 1),
        "hashrate_10s": round(float(hashrate[0] or 0.0), 1) if len(hashrate) > 0 else 0.0,
        "hashrate_60s": round(float(hashrate[1] or 0.0), 1) if len(hashrate) > 1 else 0.0,
        "hashrate_15m": round(float(hashrate[2] or 0.0), 1) if len(hashrate) > 2 else 0.0,
        "hashrate_max": round(float((summary.get("hashrate") or {}).get("highest") or 0.0), 1),
        "aceptadas": int(shares_good),
        "rechazadas": int(max(0, shares_total - shares_good)),
        "dificultad": results.get("diff_current") or 0,
        "hashes_total": results.get("hashes_total") or 0,
        "pausado": bool(summary.get("paused", False)),
        "pool": connection.get("pool") or "",
        "ping_ms": connection.get("ping") or 0,
        "conectado": bool(connection.get("uptime")),
        "fallos": connection.get("failures") or 0,
        "cpu": cpu.get("brand") or "",
        "version": summary.get("version") or "",
        "uptime": summary.get("uptime") or connection.get("uptime") or 0,
    }


def parse_backends(backends) -> dict:
    """Extrae de /2/backends la velocidad por backend (CPU y GPU/OpenCL)."""
    result = {"cpu_hashrate": 0.0, "gpu_activa": False, "gpu_hashrate": 0.0, "gpu_nombre": ""}
    if not isinstance(backends, list):
        return result

    def rate(backend):
        total = (backend.get("hashrate") or {}).get("total") or []
        return round(float(total[0] or 0.0), 1) if total and total[0] is not None else 0.0

    for backend in backends:
        if not isinstance(backend, dict):
            continue
        kind = backend.get("type")
        if kind == "cpu":
            result["cpu_hashrate"] = rate(backend)
        elif kind in ("opencl", "cuda"):
            result["gpu_activa"] = bool(backend.get("enabled"))
            if backend.get("enabled"):
                result["gpu_hashrate"] = rate(backend)
                threads = backend.get("threads") or []
                if threads and isinstance(threads[0], dict):
                    result["gpu_nombre"] = (threads[0].get("name")
                                            or threads[0].get("board") or "")
    return result
