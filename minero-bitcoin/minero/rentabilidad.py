"""Calculadora de rentabilidad con datos reales de la red de Bitcoin.

El objetivo es que el usuario vea con números honestos qué puede esperar de
su equipo: probabilidad de encontrar un bloque, ingresos esperados y el costo
de la electricidad.
"""

from __future__ import annotations

import json
import logging
import math
import threading
import time
import urllib.request

from . import USER_AGENT
from .bitcoin import NONCE_SPACE, block_subsidy_btc

log = logging.getLogger("minero.rentabilidad")

_CACHE_SECONDS = 600
_TIMEOUT = 8
SECONDS_PER_DAY = 86_400
UNIVERSE_AGE_YEARS = 13.8e9
ASIC_REFERENCE_HS = 200e12  # un minero ASIC moderno ronda los 200 TH/s

# Valores aproximados para cuando no hay internet (solo para dar un orden de magnitud).
_FALLBACK = {
    "dificultad": 1.5e14,
    "hashrate_red": 1.0e21,
    "altura": 925_000,
    "comisiones_bloque_btc": 0.02,
    "precio": {"USD": 100_000.0, "EUR": 90_000.0},
}

_cache: dict = {}
_cache_lock = threading.Lock()


def _get(url: str):
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=_TIMEOUT) as response:  # noqa: S310 - URL fija
        body = response.read(1_000_000).decode("utf-8")
    try:
        return json.loads(body)
    except ValueError:
        return body.strip()


def _from_mempool() -> dict:
    base = "https://mempool.space/api"
    mining = _get(f"{base}/v1/mining/hashrate/3d")
    height = int(_get(f"{base}/blocks/tip/height"))
    prices = _get(f"{base}/v1/prices")
    data = {
        "dificultad": float(mining["currentDifficulty"]),
        "hashrate_red": float(mining["currentHashrate"]),
        "altura": height,
        "precio": {"USD": float(prices["USD"]), "EUR": float(prices["EUR"])},
        "fuente": "mempool.space",
    }
    try:
        rewards = _get(f"{base}/v1/mining/reward-stats/144")
        blocks = int(rewards["endBlock"]) - int(rewards["startBlock"]) + 1
        data["comisiones_bloque_btc"] = float(rewards["totalFee"]) / max(1, blocks) / 1e8
    except Exception:  # noqa: BLE001 - dato secundario
        data["comisiones_bloque_btc"] = _FALLBACK["comisiones_bloque_btc"]
    return data


def _from_blockchain_info() -> dict:
    difficulty = float(_get("https://blockchain.info/q/getdifficulty"))
    height = int(_get("https://blockchain.info/q/getblockcount"))
    ticker = _get("https://blockchain.info/ticker")
    return {
        "dificultad": difficulty,
        "hashrate_red": difficulty * NONCE_SPACE / 600,
        "altura": height,
        "precio": {"USD": float(ticker["USD"]["last"]), "EUR": float(ticker["EUR"]["last"])},
        "comisiones_bloque_btc": _FALLBACK["comisiones_bloque_btc"],
        "fuente": "blockchain.info",
    }


def network_data(force: bool = False) -> dict:
    """Datos actuales de la red (con caché de 10 minutos y respaldo sin conexión)."""
    with _cache_lock:
        if not force and _cache and time.time() - _cache.get("obtenido", 0) < _CACHE_SECONDS:
            return dict(_cache)
    errors = []
    for source in (_from_mempool, _from_blockchain_info):
        try:
            data = source()
            data["aproximado"] = False
            data["obtenido"] = time.time()
            with _cache_lock:
                _cache.clear()
                _cache.update(data)
            return dict(data)
        except Exception as exc:  # noqa: BLE001
            errors.append(f"{source.__name__}: {exc}")
    log.info("Sin datos de la red en línea (%s); se usan valores aproximados.", "; ".join(errors))
    data = dict(_FALLBACK)
    data.update({"fuente": "valores aproximados (sin conexión)", "aproximado": True,
                 "obtenido": time.time()})
    return data


def describe_years(years: float) -> str:
    if years == math.inf:
        return "nunca"
    if years < 1 / 365:
        return f"{years * 365 * 24:.1f} horas"
    if years < 1:
        return f"{years * 365:.0f} días"
    if years < 1_000:
        return f"{years:,.0f} años".replace(",", ".")
    if years < 1e6:
        return f"{years / 1e3:,.0f} mil años".replace(",", ".")
    if years < 1e9:
        return f"{years / 1e6:,.1f} millones de años".replace(",", "X").replace(".", ",").replace("X", ".")
    if years < 1e12:
        return f"{years / 1e9:,.1f} mil millones de años".replace(",", "X").replace(".", ",").replace("X", ".")
    return f"{years / 1e12:,.1f} billones de años".replace(",", "X").replace(".", ",").replace("X", ".")


def calculate(hashrate: float, watts: float, price_kwh: float, network: dict,
              currency: str = "USD") -> dict:
    """Calcula probabilidades, ingresos esperados y costos para un hashrate dado."""
    hashrate = max(0.0, float(hashrate))
    difficulty = float(network["dificultad"])
    price = float(network["precio"].get(currency, network["precio"]["USD"]))
    subsidy = block_subsidy_btc(int(network["altura"]))
    block_reward = subsidy + float(network.get("comisiones_bloque_btc", 0.0))
    network_hashrate = float(network.get("hashrate_red") or difficulty * NONCE_SPACE / 600)

    blocks_per_day = hashrate * SECONDS_PER_DAY / (difficulty * NONCE_SPACE)
    btc_per_day = blocks_per_day * block_reward
    income_per_day = btc_per_day * price
    kwh_per_day = watts * 24 / 1000
    cost_per_day = kwh_per_day * price_kwh
    probability_day = -math.expm1(-blocks_per_day)
    probability_year = -math.expm1(-blocks_per_day * 365)
    years_to_block = math.inf if blocks_per_day == 0 else 1 / (blocks_per_day * 365)

    summary = (
        f"Con {format_hashrate(hashrate)} tardarías en promedio {describe_years(years_to_block)} "
        f"en encontrar un bloque en solitario."
    )
    if years_to_block > UNIVERSE_AGE_YEARS:
        summary += " Eso es más que la edad del universo (13.800 millones de años)."
    if cost_per_day > income_per_day:
        summary += (f" La electricidad te costaría unas {cost_per_day / max(income_per_day, 1e-18):,.0f} "
                    "veces más que lo que ganarías en promedio.").replace(",", ".")

    return {
        "hashrate": hashrate,
        "moneda": currency,
        "precio_btc": price,
        "recompensa_bloque_btc": block_reward,
        "subsidio_btc": subsidy,
        "dificultad_red": difficulty,
        "hashrate_red": network_hashrate,
        "fraccion_de_la_red": hashrate / network_hashrate if network_hashrate else 0.0,
        "bloques_por_dia": blocks_per_day,
        "probabilidad_bloque_dia": probability_day,
        "probabilidad_bloque_anio": probability_year,
        "anios_promedio_por_bloque": years_to_block if math.isfinite(years_to_block) else None,
        "tiempo_promedio_texto": describe_years(years_to_block),
        "btc_esperados_dia": btc_per_day,
        "satoshis_esperados_dia": btc_per_day * 1e8,
        "ingreso_esperado_dia": income_per_day,
        "ingreso_esperado_mes": income_per_day * 30,
        "kwh_dia": kwh_per_day,
        "costo_electricidad_dia": cost_per_day,
        "costo_electricidad_mes": cost_per_day * 30,
        "balance_mes": (income_per_day - cost_per_day) * 30,
        "veces_mas_rapido_un_asic": ASIC_REFERENCE_HS / hashrate if hashrate else None,
        "premio_si_encuentras_bloque": block_reward * price,
        "resumen": summary,
        "red": {k: network[k] for k in ("fuente", "aproximado", "altura", "obtenido") if k in network},
    }


def format_hashrate(value: float) -> str:
    units = ["H/s", "kH/s", "MH/s", "GH/s", "TH/s", "PH/s", "EH/s", "ZH/s"]
    index = 0
    while value >= 1000 and index < len(units) - 1:
        value /= 1000
        index += 1
    return f"{value:.2f} {units[index]}".replace(".", ",")
