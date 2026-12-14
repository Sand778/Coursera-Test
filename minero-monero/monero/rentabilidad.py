"""Calculadora de rentabilidad de Monero con datos reales de la red.

A diferencia de Bitcoin (una lotería casi imposible con CPU), en Monero tu
procesador recibe pagos **pequeños pero constantes**. Esta calculadora estima
cuánto XMR por día produce tu velocidad, cuánto vale y cuánto cuesta la luz.

Datos de red:
* Dificultad de Monero → la velocidad de toda la red = dificultad / 120 s.
* Recompensa por bloque (≈ 0,6 XMR de emisión de cola + comisiones).
* Precio del XMR en USD/EUR.

Si no hay conexión, usa valores aproximados y lo indica, para que la app siga
funcionando sin internet.
"""

from __future__ import annotations

import json
import logging
import time
import urllib.request

log = logging.getLogger("monero.rentabilidad")

BLOCK_TIME = 120.0          # segundos por bloque en Monero
BLOCKS_PER_DAY = 86400 / BLOCK_TIME
PICONERO = 1_000_000_000_000  # 1 XMR = 1e12 piconero

# Valores de reserva (aproximados) por si no hay conexión.
_FALLBACK = {
    "dificultad": 320_000_000_000,   # ~320 G → ~2,67 GH/s
    "recompensa_xmr": 0.6,
    "precio": {"USD": 160.0, "EUR": 150.0},
    "fuente": "valores aproximados sin conexión",
    "aproximado": True,
}
_CACHE: dict = {}
_CACHE_TTL = 300.0


def _get_json(url: str, timeout: float = 8.0):
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}) if url.startswith("http://127")
                                         else urllib.request.build_opener())
    req = urllib.request.Request(url, headers={"User-Agent": "MineroXMR"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:  # noqa: S310 - URLs fijas y https
        return json.loads(resp.read().decode("utf-8", "replace"))


def _fetch_network() -> dict | None:
    """Dificultad y recompensa de la red de Monero (varias fuentes de respaldo)."""
    for url in ("https://www.supportxmr.com/api/network/stats",
                "https://moneroblocks.info/api/get_stats/"):
        try:
            data = _get_json(url)
            diff = data.get("difficulty") or data.get("difficulty_top64") or 0
            reward = data.get("reward") or data.get("value") or 0
            diff = int(diff)
            if diff <= 0:
                continue
            reward_xmr = (int(reward) / PICONERO) if reward else _FALLBACK["recompensa_xmr"]
            return {"dificultad": diff, "recompensa_xmr": reward_xmr or _FALLBACK["recompensa_xmr"]}
        except Exception as exc:  # noqa: BLE001
            log.debug("Fuente de red %s falló: %s", url, exc)
    return None


def _fetch_price() -> dict | None:
    try:
        data = _get_json("https://api.coingecko.com/api/v3/simple/price"
                         "?ids=monero&vs_currencies=usd,eur")
        xmr = data.get("monero") or {}
        if xmr.get("usd"):
            return {"USD": float(xmr["usd"]), "EUR": float(xmr.get("eur") or xmr["usd"] * 0.93)}
    except Exception as exc:  # noqa: BLE001
        log.debug("Precio de XMR no disponible: %s", exc)
    return None


def network_data(force: bool = False) -> dict:
    """Devuelve datos de la red de Monero, con caché y respaldo sin conexión."""
    now = time.time()
    if not force and _CACHE.get("data") and now - _CACHE.get("time", 0) < _CACHE_TTL:
        return dict(_CACHE["data"])

    net = _fetch_network()
    price = _fetch_price()
    if net is None:
        result = dict(_FALLBACK)
    else:
        result = {
            "dificultad": net["dificultad"],
            "recompensa_xmr": net["recompensa_xmr"],
            "precio": price or dict(_FALLBACK["precio"]),
            "fuente": "supportxmr.com / coingecko.com",
            "aproximado": price is None,
        }
    result["hashrate_red"] = result["dificultad"] / BLOCK_TIME
    _CACHE["data"] = result
    _CACHE["time"] = now
    return dict(result)


def calculate(hashrate: float, watts: float, kwh: float, net: dict, currency: str = "USD",
              pool_fee: float = 0.006) -> dict:
    """Estima ingresos y costos a partir de tu velocidad (H/s)."""
    currency = currency if currency in ("USD", "EUR") else "USD"
    price = (net.get("precio") or {}).get(currency) or _FALLBACK["precio"][currency]
    net_hashrate = net.get("hashrate_red") or (net["dificultad"] / BLOCK_TIME)
    reward = net.get("recompensa_xmr") or _FALLBACK["recompensa_xmr"]

    share = (hashrate / net_hashrate) if net_hashrate else 0.0
    xmr_per_day = BLOCKS_PER_DAY * reward * share * (1 - pool_fee)
    income_day = xmr_per_day * price
    cost_day = (watts * 24 / 1000.0) * kwh

    return {
        "moneda": currency,
        "hashrate": hashrate,
        "hashrate_red": net_hashrate,
        "fraccion_de_la_red": share,
        "precio_xmr": price,
        "recompensa_bloque_xmr": reward,
        "xmr_por_dia": xmr_per_day,
        "xmr_por_mes": xmr_per_day * 30,
        "ingreso_dia": income_day,
        "ingreso_mes": income_day * 30,
        "costo_electricidad_dia": cost_day,
        "costo_electricidad_mes": cost_day * 30,
        "balance_mes": (income_day - cost_day) * 30,
        "fuente": net.get("fuente", ""),
        "aproximado": net.get("aproximado", False),
        "resumen": _resumen((income_day - cost_day) * 30, currency),
    }


def _resumen(balance_mes: float, currency: str) -> str:
    if balance_mes > 1:
        return (f"Con estos datos ganarías alrededor de {balance_mes:.2f} {currency} al mes por "
                "encima del costo de la luz. Monero con CPU suele dar poco, pero constante.")
    if balance_mes >= 0:
        return ("Saldría más o menos a la par con el costo de la electricidad. En Monero con CPU "
                "las ganancias son pequeñas; cuidar el consumo es clave.")
    return (f"La electricidad costaría unos {abs(balance_mes):.2f} {currency} al mes más de lo que "
            "produce. Minar aquí tiene sentido sobre todo si la luz es barata o ya está pagada.")


def format_hashrate(hashrate: float) -> str:
    """Formatea H/s con la unidad adecuada (los de CPU en Monero son pequeños)."""
    if hashrate >= 1_000_000:
        return f"{hashrate / 1_000_000:.2f} MH/s"
    if hashrate >= 1_000:
        return f"{hashrate / 1_000:.2f} kH/s"
    return f"{hashrate:.0f} H/s"
