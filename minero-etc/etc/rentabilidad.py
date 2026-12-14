"""Calculadora de rentabilidad de Ethereum Classic con datos reales de la red.

Con una GPU adecuada, en ETC recibes pagos pequeños pero constantes del pool, en
proporción a tu velocidad. Esta calculadora estima cuánto ETC por día produce tu
velocidad, cuánto vale y cuánto cuesta la electricidad.

Si no hay conexión, usa valores aproximados y lo indica.
"""

from __future__ import annotations

import json
import logging
import time
import urllib.request

log = logging.getLogger("etc.rentabilidad")

BLOCK_TIME = 13.1                 # segundos por bloque (aprox.) en ETC
BLOCKS_PER_DAY = 86400 / BLOCK_TIME
BLOCK_REWARD = 1.6384            # ETC por bloque (emisión base aproximada actual)

_FALLBACK = {
    "hashrate_red": 130e12,      # ~130 TH/s
    "recompensa_etc": BLOCK_REWARD,
    "precio": {"USD": 18.0, "EUR": 16.8},
    "fuente": "valores aproximados sin conexión",
    "aproximado": True,
}
_CACHE: dict = {}
_CACHE_TTL = 300.0


def _get_json(url: str, timeout: float = 8.0):
    req = urllib.request.Request(url, headers={"User-Agent": "MineroETC"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:  # noqa: S310 - URLs fijas https
        return json.loads(resp.read().decode("utf-8", "replace"))


def _fetch_network() -> dict | None:
    """Velocidad de la red y precio de ETC desde minerstat (con respaldo)."""
    try:
        data = _get_json("https://api.minerstat.com/v2/coins?list=ETC")
        row = data[0] if isinstance(data, list) and data else {}
        net = float(row.get("network_hashrate") or 0)
        price = float(row.get("price") or 0)
        if net > 0:
            return {
                "hashrate_red": net,
                "recompensa_etc": float(row.get("reward_block") or BLOCK_REWARD) or BLOCK_REWARD,
                "precio_usd": price or None,
            }
    except Exception as exc:  # noqa: BLE001
        log.debug("minerstat no disponible: %s", exc)
    return None


def _fetch_price() -> dict | None:
    try:
        data = _get_json("https://api.coingecko.com/api/v3/simple/price"
                         "?ids=ethereum-classic&vs_currencies=usd,eur")
        etc = data.get("ethereum-classic") or {}
        if etc.get("usd"):
            return {"USD": float(etc["usd"]), "EUR": float(etc.get("eur") or etc["usd"] * 0.93)}
    except Exception as exc:  # noqa: BLE001
        log.debug("Precio de ETC no disponible: %s", exc)
    return None


def network_data(force: bool = False) -> dict:
    now = time.time()
    if not force and _CACHE.get("data") and now - _CACHE.get("time", 0) < _CACHE_TTL:
        return dict(_CACHE["data"])

    net = _fetch_network()
    price_pair = _fetch_price()
    if net is None:
        result = dict(_FALLBACK)
    else:
        precio = dict(_FALLBACK["precio"])
        if price_pair:
            precio = price_pair
        elif net.get("precio_usd"):
            precio = {"USD": net["precio_usd"], "EUR": net["precio_usd"] * 0.93}
        result = {
            "hashrate_red": net["hashrate_red"],
            "recompensa_etc": net["recompensa_etc"],
            "precio": precio,
            "fuente": "minerstat.com / coingecko.com",
            "aproximado": price_pair is None and not net.get("precio_usd"),
        }
    _CACHE["data"] = result
    _CACHE["time"] = now
    return dict(result)


def calculate(hashrate: float, watts: float, kwh: float, net: dict, currency: str = "USD",
              pool_fee: float = 0.01) -> dict:
    """Estima ingresos y costos a partir de tu velocidad (H/s)."""
    currency = currency if currency in ("USD", "EUR") else "USD"
    price = (net.get("precio") or {}).get(currency) or _FALLBACK["precio"][currency]
    net_hashrate = net.get("hashrate_red") or _FALLBACK["hashrate_red"]
    reward = net.get("recompensa_etc") or BLOCK_REWARD

    share = (hashrate / net_hashrate) if net_hashrate else 0.0
    etc_per_day = BLOCKS_PER_DAY * reward * share * (1 - pool_fee)
    income_day = etc_per_day * price
    cost_day = (watts * 24 / 1000.0) * kwh

    return {
        "moneda": currency,
        "hashrate": hashrate,
        "hashrate_red": net_hashrate,
        "fraccion_de_la_red": share,
        "precio_etc": price,
        "recompensa_bloque_etc": reward,
        "etc_por_dia": etc_per_day,
        "etc_por_mes": etc_per_day * 30,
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
                "encima del costo de la luz. Depende mucho del precio del ETC y de tu electricidad.")
    if balance_mes >= 0:
        return ("Saldría más o menos a la par con el costo de la electricidad. Vigila el consumo y "
                "el precio del ETC.")
    return (f"La electricidad costaría unos {abs(balance_mes):.2f} {currency} al mes más de lo que "
            "produce. Rinde sobre todo con luz barata o si el precio del ETC sube.")


def format_hashrate(hashrate: float) -> str:
    if hashrate >= 1_000_000_000:
        return f"{hashrate / 1_000_000_000:.2f} GH/s"
    if hashrate >= 1_000_000:
        return f"{hashrate / 1_000_000:.2f} MH/s"
    if hashrate >= 1_000:
        return f"{hashrate / 1_000:.2f} kH/s"
    return f"{hashrate:.0f} H/s"
