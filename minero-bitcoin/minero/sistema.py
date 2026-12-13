"""Integración con el sistema operativo: batería, temperatura, inactividad y suspensión.

Todo funciona sin librerías externas. Si una medición no está disponible en el
sistema (por ejemplo, la temperatura en Windows sin permisos de administrador),
se informa como "no disponible" y la protección correspondiente se omite.
"""

from __future__ import annotations

import datetime as _dt
import glob
import logging
import os
import re
import shutil
import subprocess
import sys
import time

log = logging.getLogger("minero.sistema")

_NO_WINDOW = 0x08000000 if sys.platform == "win32" else 0


def _run(cmd: list[str], timeout: float = 3.0) -> str | None:
    try:
        out = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout,
                             creationflags=_NO_WINDOW)
        return out.stdout if out.returncode == 0 else None
    except (OSError, subprocess.SubprocessError):
        return None


# ----------------------------------------------------------------------------- batería

def battery_status() -> dict:
    """{'disponible': bool, 'en_bateria': bool|None, 'porcentaje': int|None}."""
    try:
        if sys.platform == "win32":
            return _battery_windows()
        if sys.platform == "darwin":
            return _battery_macos()
        return _battery_linux()
    except Exception as exc:  # noqa: BLE001
        log.debug("No se pudo leer la batería: %s", exc)
        return {"disponible": False, "en_bateria": None, "porcentaje": None}


def _battery_windows() -> dict:
    import ctypes

    class SystemPowerStatus(ctypes.Structure):
        _fields_ = [("ACLineStatus", ctypes.c_ubyte), ("BatteryFlag", ctypes.c_ubyte),
                    ("BatteryLifePercent", ctypes.c_ubyte), ("SystemStatusFlag", ctypes.c_ubyte),
                    ("BatteryLifeTime", ctypes.c_ulong), ("BatteryFullLifeTime", ctypes.c_ulong)]

    status = SystemPowerStatus()
    if not ctypes.windll.kernel32.GetSystemPowerStatus(ctypes.byref(status)):
        return {"disponible": False, "en_bateria": None, "porcentaje": None}
    has_battery = status.BatteryFlag != 128 and status.BatteryFlag != 255
    percent = status.BatteryLifePercent if status.BatteryLifePercent <= 100 else None
    on_battery = status.ACLineStatus == 0 if status.ACLineStatus in (0, 1) else None
    return {"disponible": has_battery, "en_bateria": on_battery if has_battery else False,
            "porcentaje": percent if has_battery else None}


def _battery_macos() -> dict:
    out = _run(["pmset", "-g", "batt"])
    if not out:
        return {"disponible": False, "en_bateria": None, "porcentaje": None}
    match = re.search(r"(\d+)%", out)
    has_battery = match is not None
    return {"disponible": has_battery, "en_bateria": "Battery Power" in out,
            "porcentaje": int(match.group(1)) if match else None}


def _battery_linux() -> dict:
    supplies = glob.glob("/sys/class/power_supply/*")
    batteries, mains_online = [], None
    for supply in supplies:
        kind = _read(os.path.join(supply, "type"))
        if kind == "Battery":
            batteries.append(supply)
        elif kind in ("Mains", "USB", "USB_C") and _read(os.path.join(supply, "online")) is not None:
            online = _read(os.path.join(supply, "online")) == "1"
            mains_online = online if mains_online is None else (mains_online or online)
    if not batteries:
        return {"disponible": False, "en_bateria": False, "porcentaje": None}
    percent = _read(os.path.join(batteries[0], "capacity"))
    status = _read(os.path.join(batteries[0], "status"))
    if mains_online is not None:
        on_battery = not mains_online
    else:
        on_battery = status == "Discharging"
    return {"disponible": True, "en_bateria": on_battery,
            "porcentaje": int(percent) if percent and percent.isdigit() else None}


def _read(path: str) -> str | None:
    try:
        with open(path, encoding="utf-8") as handle:
            return handle.read().strip()
    except OSError:
        return None


# ----------------------------------------------------------------------------- temperatura

def cpu_temperature() -> float | None:
    """Temperatura máxima de CPU en °C, o None si el sistema no la expone."""
    if not sys.platform.startswith("linux"):
        return None
    best = None
    preferred = ("x86_pkg_temp", "cpu", "coretemp", "k10temp", "soc", "acpitz", "zenpower")
    for zone in glob.glob("/sys/class/thermal/thermal_zone*"):
        kind = (_read(os.path.join(zone, "type")) or "").lower()
        raw = _read(os.path.join(zone, "temp"))
        if not raw or not raw.lstrip("-").isdigit():
            continue
        if not any(p in kind for p in preferred):
            continue
        value = int(raw) / 1000.0
        if 0 < value < 130:
            best = value if best is None else max(best, value)
    if best is None:
        for sensor in glob.glob("/sys/class/hwmon/hwmon*"):
            name = (_read(os.path.join(sensor, "name")) or "").lower()
            if name not in ("coretemp", "k10temp", "zenpower", "cpu_thermal"):
                continue
            for temp_file in glob.glob(os.path.join(sensor, "temp*_input")):
                raw = _read(temp_file)
                if raw and raw.isdigit():
                    value = int(raw) / 1000.0
                    if 0 < value < 130:
                        best = value if best is None else max(best, value)
    return best


# ----------------------------------------------------------------------------- inactividad

def idle_seconds() -> float | None:
    """Segundos desde la última vez que se usó el teclado o el ratón."""
    try:
        if sys.platform == "win32":
            import ctypes

            class LastInputInfo(ctypes.Structure):
                _fields_ = [("cbSize", ctypes.c_uint), ("dwTime", ctypes.c_uint)]

            info = LastInputInfo()
            info.cbSize = ctypes.sizeof(info)
            if not ctypes.windll.user32.GetLastInputInfo(ctypes.byref(info)):
                return None
            ticks = ctypes.windll.kernel32.GetTickCount() & 0xFFFFFFFF
            return ((ticks - info.dwTime) & 0xFFFFFFFF) / 1000.0
        if sys.platform == "darwin":
            out = _run(["ioreg", "-c", "IOHIDSystem"])
            match = re.search(r'"HIDIdleTime"\s*=\s*(\d+)', out or "")
            return int(match.group(1)) / 1e9 if match else None
        if shutil.which("xprintidle"):
            out = _run(["xprintidle"])
            if out and out.strip().isdigit():
                return int(out.strip()) / 1000.0
        if shutil.which("gdbus"):
            out = _run(["gdbus", "call", "--session", "--dest", "org.gnome.Mutter.IdleMonitor",
                        "--object-path", "/org/gnome/Mutter/IdleMonitor/Core",
                        "--method", "org.gnome.Mutter.IdleMonitor.GetIdletime"])
            match = re.search(r"(\d+)", out or "")
            if match:
                return int(match.group(1)) / 1000.0
    except Exception as exc:  # noqa: BLE001
        log.debug("No se pudo medir la inactividad: %s", exc)
    return None


# ----------------------------------------------------------------------------- horario

def _parse_hhmm(text: str) -> _dt.time:
    hours, minutes = text.split(":")
    return _dt.time(int(hours), int(minutes))


def within_schedule(start: str, end: str, now: _dt.datetime | None = None) -> bool:
    """True si la hora actual está en la franja [inicio, fin). Admite cruzar medianoche."""
    current = (now or _dt.datetime.now()).time()
    begin, finish = _parse_hhmm(start), _parse_hhmm(end)
    if begin == finish:
        return True
    if begin < finish:
        return begin <= current < finish
    return current >= begin or current < finish


# ----------------------------------------------------------------------------- protección

class Protection:
    """Decide si se debe pausar la minería y explica el motivo."""

    TEMP_HYSTERESIS = 5.0

    def __init__(self):
        self.battery = {"disponible": False, "en_bateria": None, "porcentaje": None}
        self.temperature: float | None = None
        self.idle: float | None = None
        self._overheated = False
        self._last_check = 0.0

    def refresh(self) -> None:
        self.battery = battery_status()
        self.temperature = cpu_temperature()
        self.idle = idle_seconds()
        self._last_check = time.time()

    def evaluate(self, cfg: dict) -> str | None:
        """Devuelve el motivo de pausa, o None si se puede minar."""
        if cfg.get("pausar_con_bateria") and self.battery.get("en_bateria"):
            return "El portátil está usando la batería"

        limit = cfg.get("temperatura_maxima") or 0
        if limit and self.temperature is not None:
            if self.temperature >= limit:
                self._overheated = True
            elif self.temperature < limit - self.TEMP_HYSTERESIS:
                self._overheated = False
            if self._overheated:
                return f"Procesador caliente ({self.temperature:.0f} °C, límite {limit} °C)"
        else:
            self._overheated = False

        if cfg.get("horario_activo") and not within_schedule(cfg["horario_inicio"], cfg["horario_fin"]):
            return f"Fuera del horario de minería ({cfg['horario_inicio']}–{cfg['horario_fin']})"

        if cfg.get("solo_inactivo") and self.idle is not None:
            needed = cfg.get("minutos_inactividad", 5) * 60
            if self.idle < needed:
                return "Estás usando el equipo (se mina solo cuando está inactivo)"
        return None

    def snapshot(self, cfg: dict) -> dict:
        return {
            "bateria": self.battery,
            "temperatura": None if self.temperature is None else round(self.temperature, 1),
            "temperatura_maxima": cfg.get("temperatura_maxima"),
            "inactividad_segundos": None if self.idle is None else round(self.idle),
            "inactividad_disponible": self.idle is not None,
        }


# ----------------------------------------------------------------------------- suspensión

class SleepInhibitor:
    """Evita que el equipo se suspenda por inactividad mientras se mina.

    Ojo: no impide que se apague si cierras la tapa del portátil o lo apagas a
    mano; eso depende de la configuración de energía del sistema.
    """

    def __init__(self):
        self._proc: subprocess.Popen | None = None
        self.active = False
        self.method = ""

    def acquire(self) -> None:
        if self.active:
            return
        try:
            if sys.platform == "win32":
                self.method = "SetThreadExecutionState"
                self.keepalive()
            elif sys.platform == "darwin" and shutil.which("caffeinate"):
                self.method = "caffeinate"
                self._proc = subprocess.Popen(["caffeinate", "-i", "-w", str(os.getpid())])
            elif shutil.which("systemd-inhibit"):
                self.method = "systemd-inhibit"
                self._proc = subprocess.Popen(
                    ["systemd-inhibit", "--what=sleep:idle", "--who=MineroBTC",
                     "--why=Minería de Bitcoin en curso", "--mode=block", "sleep", "infinity"],
                    stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            else:
                self.method = ""
                log.info("Este sistema no permite evitar la suspensión automáticamente.")
                return
            self.active = True
            log.info("Suspensión automática bloqueada mientras se mina (%s).", self.method)
        except Exception as exc:  # noqa: BLE001
            log.warning("No se pudo evitar la suspensión: %s", exc)

    def keepalive(self) -> None:
        """En Windows hay que renovar la petición periódicamente."""
        if sys.platform == "win32":
            try:
                import ctypes

                es_system_required = 0x00000001
                ctypes.windll.kernel32.SetThreadExecutionState(es_system_required)
            except Exception:  # noqa: BLE001
                pass

    def release(self) -> None:
        if self._proc is not None:
            try:
                self._proc.terminate()
                self._proc.wait(timeout=3)
            except Exception:  # noqa: BLE001
                try:
                    self._proc.kill()
                except Exception:  # noqa: BLE001
                    pass
            self._proc = None
        if self.active:
            log.info("La suspensión automática vuelve a estar permitida.")
        self.active = False
