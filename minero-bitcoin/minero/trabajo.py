"""Construcción del trabajo de minería a partir de los datos del pool (Stratum).

Un "trabajo" (job) de Stratum no trae el encabezado de bloque listo: el minero
debe armar la transacción coinbase con su extranonce, calcular la raíz Merkle
y montar el encabezado con el orden de bytes correcto.
"""

from __future__ import annotations

import struct

from .bitcoin import merkle_root_from_branch, swap_words

_NONCE = struct.Struct("<I")


def extranonce2_bytes(counter: int, size: int) -> bytes:
    """Extranonce2 de 'size' bytes; el contador da la vuelta si se desborda."""
    if size <= 0:
        return b""
    return (counter % (1 << (8 * size))).to_bytes(size, "big")


def build_coinbase(job: dict, extranonce2: bytes) -> bytes:
    return (
        bytes.fromhex(job["coinb1"])
        + bytes.fromhex(job["extranonce1"])
        + extranonce2
        + bytes.fromhex(job["coinb2"])
    )


def build_header_prefix(job: dict, extranonce2: bytes) -> bytes:
    """Primeros 76 bytes del encabezado (todo menos el nonce)."""
    root = merkle_root_from_branch(build_coinbase(job, extranonce2), job["merkle_branch"])
    header = (
        bytes.fromhex(job["version"])[::-1]
        + swap_words(bytes.fromhex(job["prevhash"]))
        + root
        + bytes.fromhex(job["ntime"])[::-1]
        + bytes.fromhex(job["nbits"])[::-1]
    )
    if len(header) != 76:
        raise ValueError("encabezado de longitud incorrecta")
    return header


def header_with_nonce(prefix: bytes, nonce: int) -> bytes:
    return prefix + _NONCE.pack(nonce)


def nonce_to_hex(nonce: int) -> str:
    """Formato del nonce en mining.submit (hex big-endian de 8 caracteres)."""
    return f"{nonce:08x}"


_HEX_FIELDS = {"prevhash": 64, "version": 8, "nbits": 8, "ntime": 8}


def validate_job_fields(job: dict) -> None:
    """Lanza ValueError si el pool mandó un trabajo malformado."""
    for field, length in _HEX_FIELDS.items():
        value = job.get(field, "")
        if not isinstance(value, str) or len(value) != length:
            raise ValueError(f"campo {field} con longitud incorrecta")
        bytes.fromhex(value)
    for field in ("coinb1", "coinb2", "extranonce1"):
        value = job.get(field)
        if not isinstance(value, str):
            raise ValueError(f"campo {field} ausente")
        bytes.fromhex(value)
    branch = job.get("merkle_branch")
    if not isinstance(branch, list):
        raise ValueError("rama Merkle ausente")
    for node in branch:
        if not isinstance(node, str) or len(node) != 64:
            raise ValueError("rama Merkle con nodo incorrecto")
        bytes.fromhex(node)
