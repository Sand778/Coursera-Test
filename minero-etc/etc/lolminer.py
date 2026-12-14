"""Gestión de lolMiner: descarga, configuración (línea de comandos), proceso y API.

lolMiner es un minero de Etchash (el algoritmo de Ethereum Classic) muy eficiente
y mantenido, gratuito, para tarjetas NVIDIA, AMD e Intel. MineroETC lo usa como
motor: lo descarga, arma sus argumentos a partir de tus ajustes, lo lanza, lo
supervisa y lee sus estadísticas por su API HTTP local.

Nota de seguridad: lolMiner es software gratuito de código cerrado. Esta app lo
descarga por HTTPS desde su repositorio oficial de GitHub y muestra su firma
SHA-256; si indicas una firma esperada en la configuración, se verifica de forma
estricta. También puedes descargarlo tú de https://lolminer.site o del GitHub
oficial e indicar la ruta del ejecutable.
"""

from __future__ import annotations

import hashlib
import json
import logging
import shutil
import subprocess
import sys
import tarfile
import urllib.request
import zipfile
from pathlib import Path

log = logging.getLogger("etc.lolminer")

_RELEASE_BASE = "https://github.com/Lolliedieb/lolMiner-releases/releases/download"
_CONNECT_TIMEOUT = 40


class LolminerError(Exception):
    """Error con un mensaje pensado para mostrarse al usuario."""


# --------------------------------------------------------------------------------------
# Plataforma / archivos
# --------------------------------------------------------------------------------------

def binary_filename() -> str:
    return "lolMiner.exe" if sys.platform == "win32" else "lolMiner"


def asset_name(version: str) -> str:
    version = version.lstrip("v")
    if sys.platform == "win32":
        return f"lolMiner_v{version}_Win64.zip"
    if sys.platform == "darwin":
        raise LolminerError(
            "lolMiner no tiene versión para macOS. Para minar Ethereum Classic necesitas "
            "Windows o Linux con una GPU de más de 5 GB de memoria."
        )
    return f"lolMiner_v{version}_Lin64.tar.gz"


def download_url(version: str) -> str:
    version = version.lstrip("v")
    return f"{_RELEASE_BASE}/{version}/{asset_name(version)}"


def _candidate_paths(cfg: dict, data_dir: Path, project_dir: Path) -> list[Path]:
    name = binary_filename()
    version = cfg.get("lolminer_version", "")
    paths: list[Path] = []
    custom = str(cfg.get("lolminer_ruta") or "").strip()
    if custom:
        p = Path(custom)
        paths.append(p / name if p.is_dir() else p)
    paths.append(project_dir / "lolMiner" / name)
    paths.append(project_dir / name)
    if version:
        paths.append(data_dir / "lolminer" / version / name)
    paths.append(data_dir / "lolminer" / name)
    return paths


def locate_binary(cfg: dict, data_dir: Path, project_dir: Path) -> Path | None:
    for path in _candidate_paths(cfg, data_dir, project_dir):
        if path.is_file():
            return path.resolve()
    found = shutil.which("lolMiner")
    return Path(found).resolve() if found else None


def _http_get(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": "MineroETC"})
    with urllib.request.urlopen(req, timeout=_CONNECT_TIMEOUT) as resp:  # noqa: S310 - URL fija https
        return resp.read()


def _sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as handle:
        for chunk in iter(lambda: handle.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def _extract(archive: Path, dest_dir: Path) -> Path:
    dest_dir.mkdir(parents=True, exist_ok=True)
    name = binary_filename()
    if archive.suffix == ".zip":
        with zipfile.ZipFile(archive) as zf:
            member = next((m for m in zf.namelist()
                           if m.replace("\\", "/").split("/")[-1] == name), None)
            if member is None:
                raise LolminerError("El archivo descargado de lolMiner no contiene el ejecutable.")
            with zf.open(member) as src, open(dest_dir / name, "wb") as out:
                shutil.copyfileobj(src, out)
    else:
        with tarfile.open(archive, "r:*") as tf:
            member = next((m for m in tf.getmembers()
                           if m.isfile() and m.name.replace("\\", "/").split("/")[-1] == name), None)
            if member is None:
                raise LolminerError("El archivo descargado de lolMiner no contiene el ejecutable.")
            with tf.extractfile(member) as src, open(dest_dir / name, "wb") as out:  # type: ignore[arg-type]
                shutil.copyfileobj(src, out)
    target = dest_dir / name
    if sys.platform != "win32":
        target.chmod(0o755)
    return target


def download_binary(cfg: dict, data_dir: Path, progress=None) -> Path:
    version = cfg.get("lolminer_version") or ""
    url = download_url(version)
    asset = asset_name(version)

    def say(msg: str) -> None:
        log.info("%s", msg)
        if progress:
            progress(msg)

    dest_root = data_dir / "lolminer" / version
    dest_root.mkdir(parents=True, exist_ok=True)
    archive = dest_root / asset
    say(f"Descargando lolMiner {version} ({asset}) desde GitHub…")
    try:
        data = _http_get(url)
    except Exception as exc:  # noqa: BLE001
        raise LolminerError(
            "No se pudo descargar lolMiner (sin conexión, o la versión no existe en GitHub). "
            "Descárgalo tú de https://lolminer.site o de "
            "https://github.com/Lolliedieb/lolMiner-releases/releases y escribe la ruta del "
            f"ejecutable en Configuración. Detalle: {exc}"
        ) from exc
    archive.write_bytes(data)

    digest = _sha256_file(archive)
    expected = str(cfg.get("lolminer_sha256") or "").strip().lower()
    if expected:
        if digest != expected:
            try:
                archive.unlink()
            except OSError:
                pass
            raise LolminerError(
                "La firma SHA-256 de lolMiner NO coincide con la que indicaste; se descartó por "
                "seguridad. Revisa la firma o descarga lolMiner manualmente."
            )
        say("Firma SHA-256 verificada correctamente.")
    else:
        say(f"lolMiner descargado. Firma SHA-256: {digest}")
        say("(Consejo: compárala con la publicada en el sitio oficial de lolMiner.)")

    binary = _extract(archive, dest_root)
    try:
        archive.unlink()
    except OSError:
        pass
    say("lolMiner listo.")
    return binary


def ensure_binary(cfg: dict, data_dir: Path, project_dir: Path, progress=None) -> Path:
    existing = locate_binary(cfg, data_dir, project_dir)
    if existing:
        return existing
    if not cfg.get("permitir_descarga", True):
        raise LolminerError(
            "No se encontró lolMiner y la descarga automática está desactivada. Descárgalo de "
            "https://lolminer.site y escribe la ruta del ejecutable en Configuración."
        )
    return download_binary(cfg, data_dir, progress)


# --------------------------------------------------------------------------------------
# Línea de comandos
# --------------------------------------------------------------------------------------

def build_args(cfg: dict, address: str, api_port: int, binary: Path) -> list[str]:
    """Construye los argumentos de lolMiner a partir de los ajustes del usuario."""
    worker = cfg.get("nombre_equipo") or "mi-pc"
    pools = cfg.get("pools") or []
    pool_urls = ",".join(p["url"] for p in pools) or "etc.2miners.com:1010"
    users = ",".join(address for _ in pools) or address
    tls = ",".join("on" if p.get("tls") else "off" for p in pools) or "off"
    passwords = ",".join(p.get("contrasena") or "x" for p in pools) or "x"
    mode = "a" if cfg.get("modo") == "rendimiento" else "b"

    args = [
        str(binary),
        "--algo", "ETCHASH",
        "--pool", pool_urls,
        "--user", users,
        "--pass", passwords,
        "--tls", tls,
        "--worker", worker,
        "--ethstratum", "ETHPROXY",
        "--mode", mode,
        "--devices", str(cfg.get("dispositivos", "ALL")),
        "--apiport", str(api_port),
        "--apihost", "127.0.0.1",
        "--nocolor",
        "--shortstats", "15",
        "--longstats", "60",
    ]
    tmax = int(cfg.get("temperatura_maxima") or 0)
    if tmax:
        args += ["--tstop", str(tmax), "--tstart", str(max(40, tmax - 8))]
    return args


# --------------------------------------------------------------------------------------
# Proceso
# --------------------------------------------------------------------------------------

class LolminerProcess:
    def __init__(self, args: list[str], cwd: Path, log_path: Path):
        self.args = args
        self.cwd = Path(cwd)
        self.log_path = Path(log_path)
        self.process: subprocess.Popen | None = None
        self._log_handle = None

    def start(self) -> None:
        if self.is_alive():
            return
        creationflags = 0
        if sys.platform == "win32":
            creationflags = getattr(subprocess, "CREATE_NO_WINDOW", 0)
        self.log_path.parent.mkdir(parents=True, exist_ok=True)
        self._log_handle = open(self.log_path, "ab", buffering=0)  # noqa: SIM115
        self.process = subprocess.Popen(
            self.args, cwd=str(self.cwd),
            stdout=self._log_handle, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL,
            creationflags=creationflags,
        )
        log.info("lolMiner iniciado (PID %s).", self.process.pid)

    def is_alive(self) -> bool:
        return self.process is not None and self.process.poll() is None

    def exitcode(self):
        return self.process.poll() if self.process else None

    def stop(self, timeout: float = 8.0) -> None:
        proc = self.process
        if proc is not None and proc.poll() is None:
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
        if self._log_handle:
            try:
                self._log_handle.close()
            except OSError:
                pass
            self._log_handle = None


# --------------------------------------------------------------------------------------
# Cliente de la API HTTP de lolMiner
# --------------------------------------------------------------------------------------

class LolminerClient:
    def __init__(self, port: int, host: str = "127.0.0.1"):
        self.port = port
        self.host = host
        self._opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))

    def stats(self, timeout: float = 4.0) -> dict:
        url = f"http://{self.host}:{self.port}/"
        with self._opener.open(url, timeout=timeout) as resp:
            raw = resp.read().decode("utf-8", "replace")
        return json.loads(raw) if raw else {}


def parse_stats(data: dict) -> dict:
    """Extrae de la API de lolMiner los datos que muestra el panel, de forma tolerante."""
    session = data.get("Session") or {}
    stratum = data.get("Stratum") or {}
    workers = data.get("Workers") or []

    unit = str(session.get("Performance_Unit") or "mh/s").lower()
    factor = 1e9 if "gh" in unit else (1e6 if "mh" in unit else (1e3 if "kh" in unit else 1.0))
    perf = float(session.get("Performance_Summary") or 0.0)

    temps = [w.get("Temp") for w in workers if isinstance(w, dict) and w.get("Temp") is not None]
    accepted = int(session.get("Accepted") or 0)
    submitted = int(session.get("Submitted") or session.get("Submit") or accepted)
    return {
        "hashrate": round(perf * factor, 1),
        "aceptadas": accepted,
        "rechazadas": max(0, submitted - accepted),
        "gpus": int(session.get("Active_GPUs") or len(workers)),
        "potencia": round(float(session.get("TotalPower") or 0.0), 1),
        "uptime": int(session.get("Uptime") or 0),
        "pool": stratum.get("Current_Pool") or "",
        "conectado": bool(stratum.get("Current_Pool")),
        "temperatura": max(temps) if temps else None,
        "gpu_nombre": (workers[0].get("Name") if workers and isinstance(workers[0], dict) else "") or "",
        "software": data.get("Software") or "",
    }
