"""Funciones del protocolo Bitcoin: hashes, objetivos (targets) y dificultad.

Convenciones de orden de bytes (la parte más delicada de un minero):

* El encabezado de bloque (80 bytes) se serializa en "little-endian":
  versión, hash previo, raíz Merkle, ntime, nbits y nonce.
* El resultado de doble SHA-256 de ese encabezado, interpretado como un número
  little-endian, debe ser <= objetivo para que el trabajo sea válido.
* El hash "para mostrar" (el que ves en exploradores de bloques) es el digest
  con los bytes invertidos.
"""

from __future__ import annotations

import hashlib
from fractions import Fraction

# Objetivo de dificultad 1 en los pools (el "pdiff 1" de Stratum).
DIFF1_TARGET = 0x00000000FFFF0000000000000000000000000000000000000000000000000000
MAX_TARGET = (1 << 256) - 1
NONCE_SPACE = 1 << 32
SATOSHIS_PER_BTC = 100_000_000
HALVING_INTERVAL = 210_000


def dsha256(data: bytes) -> bytes:
    """Doble SHA-256, la función de prueba de trabajo de Bitcoin."""
    return hashlib.sha256(hashlib.sha256(data).digest()).digest()


def swap_words(data: bytes) -> bytes:
    """Invierte el orden de bytes dentro de cada palabra de 4 bytes."""
    if len(data) % 4:
        raise ValueError("la longitud debe ser múltiplo de 4")
    return b"".join(data[i:i + 4][::-1] for i in range(0, len(data), 4))


def merkle_root_from_branch(coinbase: bytes, branch_hex: list[str]) -> bytes:
    """Calcula la raíz Merkle a partir de la coinbase y la rama que envía el pool."""
    root = dsha256(coinbase)
    for node in branch_hex:
        root = dsha256(root + bytes.fromhex(node))
    return root


def nbits_to_target(nbits: int) -> int:
    """Convierte el campo compacto 'nbits' del encabezado al objetivo completo."""
    exponent = nbits >> 24
    mantissa = nbits & 0x007FFFFF
    if nbits & 0x00800000:  # bit de signo: objetivo negativo, inválido
        return 0
    if exponent <= 3:
        return mantissa >> (8 * (3 - exponent))
    return mantissa << (8 * (exponent - 3))


def difficulty_to_target(difficulty) -> int:
    """Objetivo correspondiente a una dificultad de pool (acepta decimales)."""
    diff = Fraction(str(difficulty))
    if diff <= 0:
        raise ValueError("la dificultad debe ser positiva")
    return min(int(Fraction(DIFF1_TARGET) / diff), MAX_TARGET)


def target_to_difficulty(target: int) -> float:
    if target <= 0:
        return float("inf")
    return DIFF1_TARGET / target


def hash_to_difficulty(digest: bytes) -> float:
    """Dificultad que "alcanza" un hash (digest crudo, little-endian)."""
    value = int.from_bytes(digest, "little")
    if value == 0:
        return float("inf")
    return DIFF1_TARGET / value


def network_difficulty_from_nbits(nbits_hex: str) -> float:
    return target_to_difficulty(nbits_to_target(int(nbits_hex, 16)))


def block_subsidy_btc(height: int) -> float:
    """Recompensa base de un bloque (sin comisiones) a una altura dada."""
    halvings = height // HALVING_INTERVAL
    if halvings >= 64:
        return 0.0
    return ((50 * SATOSHIS_PER_BTC) >> halvings) / SATOSHIS_PER_BTC


def display_hash(digest: bytes) -> str:
    """Hash en el formato que usan los exploradores de bloques."""
    return digest[::-1].hex()
