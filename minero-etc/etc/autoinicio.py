"""Inicio automático al encender el equipo (Windows, macOS y Linux).

Es la forma real de lograr minería "continua": cada vez que la computadora se
enciende e inicias sesión, el minero arranca solo. Se activa y desactiva desde
el panel o con `python -m minero autoinicio activar|desactivar`.

Todo es visible y reversible: no se instala nada oculto ni con permisos de
administrador.
"""

from __future__ import annotations

import logging
import os
import plistlib
import shutil
import subprocess
import sys
from pathlib import Path

log = logging.getLogger("etc.autoinicio")

APP_ID = "MineroETC"
_PROJECT_DIR = Path(__file__).resolve().parent.parent


def _python_for_background() -> str:
    """En Windows usa pythonw.exe para no dejar una ventana negra abierta."""
    exe = Path(sys.executable)
    if sys.platform == "win32":
        candidate = exe.with_name("pythonw.exe")
        if candidate.exists():
            return str(candidate)
    return str(exe)


def _command() -> list[str]:
    return [_python_for_background(), "-m", "etc", "iniciar", "--sin-navegador"]


# ----------------------------------------------------------------------------- Windows

def _windows_startup_file() -> Path:
    appdata = os.environ.get("APPDATA") or str(Path.home() / "AppData" / "Roaming")
    return Path(appdata) / "Microsoft" / "Windows" / "Start Menu" / "Programs" / "Startup" / f"{APP_ID}.cmd"


def _windows_enable() -> str:
    path = _windows_startup_file()
    path.parent.mkdir(parents=True, exist_ok=True)
    python, *args = _command()
    # chcp 65001 hace que cmd lea el resto del archivo como UTF-8 (rutas con tildes o ñ).
    script = (
        "@echo off\r\n"
        "chcp 65001 >nul\r\n"
        "rem Inicia MineroETC al iniciar sesion. Para desactivarlo borra este archivo\r\n"
        "rem o usa el panel de MineroETC (Configuracion > Inicio automatico).\r\n"
        f'cd /d "{_PROJECT_DIR}"\r\n'
        f'start "MineroETC" /min "{python}" {" ".join(args)}\r\n'
    )
    path.write_text(script, encoding="utf-8")
    return str(path)


# ----------------------------------------------------------------------------- macOS

def _macos_plist() -> Path:
    return Path.home() / "Library" / "LaunchAgents" / "com.mineroetc.plist"


def _macos_enable() -> str:
    path = _macos_plist()
    path.parent.mkdir(parents=True, exist_ok=True)
    data = {
        "Label": "com.mineroetc",
        "ProgramArguments": _command(),
        "WorkingDirectory": str(_PROJECT_DIR),
        "RunAtLoad": True,
        "KeepAlive": {"SuccessfulExit": False},  # reinicia solo si se cierra por un error
        "ProcessType": "Background",
        "StandardOutPath": str(Path.home() / "Library" / "Logs" / "MineroETC.log"),
        "StandardErrorPath": str(Path.home() / "Library" / "Logs" / "MineroETC.log"),
    }
    with open(path, "wb") as handle:
        plistlib.dump(data, handle)
    subprocess.run(["launchctl", "unload", str(path)], capture_output=True)
    subprocess.run(["launchctl", "load", str(path)], capture_output=True)
    return str(path)


# ----------------------------------------------------------------------------- Linux

def _systemd_unit() -> Path:
    config = os.environ.get("XDG_CONFIG_HOME") or str(Path.home() / ".config")
    return Path(config) / "systemd" / "user" / "mineroetc.service"


def _xdg_autostart() -> Path:
    config = os.environ.get("XDG_CONFIG_HOME") or str(Path.home() / ".config")
    return Path(config) / "autostart" / "mineroetc.desktop"


def _quote(arg: str) -> str:
    return '"' + arg.replace("\\", "\\\\").replace('"', '\\"') + '"' if " " in arg else arg


def _linux_enable() -> str:
    command = " ".join(_quote(a) for a in _command())
    if shutil.which("systemctl") and _systemd_user_available():
        path = _systemd_unit()
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(
            "[Unit]\n"
            "Description=MineroETC - minero de Ethereum Classic con panel web\n"
            "After=network-online.target\n\n"
            "[Service]\n"
            f"WorkingDirectory={_PROJECT_DIR}\n"
            f"ExecStart={command}\n"
            "Restart=on-failure\n"
            "RestartSec=15\n"
            "Nice=19\n\n"
            "[Install]\n"
            "WantedBy=default.target\n",
            encoding="utf-8",
        )
        subprocess.run(["systemctl", "--user", "daemon-reload"], capture_output=True)
        subprocess.run(["systemctl", "--user", "enable", "mineroetc.service"], capture_output=True)
        return str(path)
    path = _xdg_autostart()
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(
        "[Desktop Entry]\n"
        "Type=Application\n"
        "Name=MineroETC\n"
        "Comment=Minero de Monero con panel web\n"
        f"Path={_PROJECT_DIR}\n"
        f"Exec={command}\n"
        "X-GNOME-Autostart-enabled=true\n",
        encoding="utf-8",
    )
    return str(path)


def _systemd_user_available() -> bool:
    try:
        result = subprocess.run(["systemctl", "--user", "is-system-running"],
                                capture_output=True, text=True, timeout=5)
        return result.stdout.strip() not in ("", "offline") and "Failed to connect" not in result.stderr
    except (OSError, subprocess.SubprocessError):
        return False


# ----------------------------------------------------------------------------- API

def _paths() -> list[Path]:
    if sys.platform == "win32":
        return [_windows_startup_file()]
    if sys.platform == "darwin":
        return [_macos_plist()]
    return [_systemd_unit(), _xdg_autostart()]


def is_enabled() -> bool:
    return any(path.exists() for path in _paths())


def enable() -> str:
    """Activa el inicio automático. Devuelve la ruta del archivo creado."""
    if sys.platform == "win32":
        path = _windows_enable()
    elif sys.platform == "darwin":
        path = _macos_enable()
    else:
        path = _linux_enable()
    log.info("Inicio automático activado (%s).", path)
    return path


def disable() -> None:
    if sys.platform == "darwin" and _macos_plist().exists():
        subprocess.run(["launchctl", "unload", str(_macos_plist())], capture_output=True)
    if sys.platform.startswith("linux") and _systemd_unit().exists():
        subprocess.run(["systemctl", "--user", "disable", "mineroetc.service"], capture_output=True)
    for path in _paths():
        try:
            path.unlink()
        except FileNotFoundError:
            pass
    log.info("Inicio automático desactivado.")


def describe() -> dict:
    return {
        "activo": is_enabled(),
        "archivos": [str(p) for p in _paths() if p.exists()],
        "sistema": {"win32": "Windows", "darwin": "macOS"}.get(sys.platform, "Linux"),
    }
