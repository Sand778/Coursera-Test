"""Validación de direcciones de Ethereum Classic (ETC).

ETC usa el mismo formato de dirección que Ethereum: «0x» seguido de 40 dígitos
hexadecimales (20 bytes). Hay dos comprobaciones:

* **Formato:** 0x + 40 caracteres hex.
* **Suma de comprobación EIP-55 (opcional):** si la dirección viene con mayúsculas
  y minúsculas mezcladas, cada letra codifica un bit del Keccak-256 de la
  dirección en minúsculas. Si está toda en minúsculas (o toda en mayúsculas) no
  lleva suma de comprobación y se acepta igual. Si está mezclada pero la suma no
  cuadra, es que hay un error de copiado y se rechaza.

Keccak-256 es el Keccak original (el de Ethereum), no el SHA3 del estándar NIST.
"""

from __future__ import annotations

import re
from dataclasses import dataclass

# --------------------------------------------------------------------------------------
# Keccak-256 (Keccak original, padding 0x01 — NO es el SHA3 del estándar NIST)
# --------------------------------------------------------------------------------------

_KECCAK_RC = (
    0x0000000000000001, 0x0000000000008082, 0x800000000000808A, 0x8000000080008000,
    0x000000000000808B, 0x0000000080000001, 0x8000000080008081, 0x8000000000008009,
    0x000000000000008A, 0x0000000000000088, 0x0000000080008009, 0x000000008000000A,
    0x000000008000808B, 0x800000000000008B, 0x8000000000008089, 0x8000000000008003,
    0x8000000000008002, 0x8000000000000080, 0x000000000000800A, 0x800000008000000A,
    0x8000000080008081, 0x8000000000008080, 0x0000000080000001, 0x8000000080008008,
)
_KECCAK_ROT = (
    (0, 36, 3, 41, 18), (1, 44, 10, 45, 2), (62, 6, 43, 15, 61),
    (28, 55, 25, 21, 56), (27, 20, 39, 8, 14),
)
_MASK64 = (1 << 64) - 1


def _rotl64(x: int, n: int) -> int:
    return ((x << n) | (x >> (64 - n))) & _MASK64


def _keccak_f(state: list[int]) -> None:
    for rnd in range(24):
        c = [state[x] ^ state[x + 5] ^ state[x + 10] ^ state[x + 15] ^ state[x + 20]
             for x in range(5)]
        d = [c[(x - 1) % 5] ^ _rotl64(c[(x + 1) % 5], 1) for x in range(5)]
        for x in range(5):
            for y in range(0, 25, 5):
                state[x + y] ^= d[x]
        b = [0] * 25
        for x in range(5):
            for y in range(5):
                b[y + ((2 * x + 3 * y) % 5) * 5] = _rotl64(state[x + 5 * y], _KECCAK_ROT[x][y])
        for x in range(5):
            for y in range(0, 25, 5):
                state[x + y] = b[x + y] ^ ((~b[(x + 1) % 5 + y]) & b[(x + 2) % 5 + y])
        state[0] ^= _KECCAK_RC[rnd]


def keccak256(data: bytes) -> bytes:
    """Keccak-256 original (el de Ethereum)."""
    rate = 136
    state = [0] * 25
    padded = bytearray(data)
    padded.append(0x01)
    while len(padded) % rate != 0:
        padded.append(0x00)
    padded[-1] ^= 0x80
    for off in range(0, len(padded), rate):
        block = padded[off:off + rate]
        for i in range(rate // 8):
            state[i] ^= int.from_bytes(block[i * 8:i * 8 + 8], "little")
        _keccak_f(state)
    return b"".join(state[i].to_bytes(8, "little") for i in range(4))[:32]


# --------------------------------------------------------------------------------------
# Validación de direcciones
# --------------------------------------------------------------------------------------

_HEX_RE = re.compile(r"^0x[0-9a-fA-F]{40}$")


@dataclass
class Direccion:
    valida: bool
    mensaje: str
    tipo: str = ""

    def to_dict(self) -> dict:
        return {"valida": self.valida, "mensaje": self.mensaje, "tipo": self.tipo}


def to_checksum_address(address: str) -> str:
    """Devuelve la dirección con la capitalización EIP-55."""
    addr = address.lower().replace("0x", "")
    digest = keccak256(addr.encode("ascii")).hex()
    out = ["0x"]
    for i, ch in enumerate(addr):
        if ch in "0123456789":
            out.append(ch)
        else:
            out.append(ch.upper() if int(digest[i], 16) >= 8 else ch)
    return "".join(out)


def validar_direccion(direccion: str) -> Direccion:
    """Valida una dirección de Ethereum Classic; devuelve el resultado y un mensaje."""
    text = (direccion or "").strip()
    if not text:
        return Direccion(False, "Escribe tu dirección de Ethereum Classic (empieza por 0x).")
    if not text.startswith("0x") and not text.startswith("0X"):
        return Direccion(False, "Una dirección de Ethereum Classic empieza por «0x».")
    if not _HEX_RE.match(text):
        return Direccion(
            False,
            "La dirección debe ser «0x» seguido de 40 caracteres hexadecimales (0-9, a-f). "
            f"La que escribiste tiene {len(text)} caracteres.",
        )
    body = text[2:]
    # Sin mayúsculas/minúsculas mezcladas: no hay suma de comprobación que validar.
    if body == body.lower() or body == body.upper():
        return Direccion(True, "Dirección de Ethereum Classic válida (sin suma de comprobación).",
                         tipo="sin-checksum")
    # Mezclada: comprobar EIP-55.
    if to_checksum_address(text) == "0x" + body:
        return Direccion(True, "Dirección de Ethereum Classic válida · suma de comprobación correcta (EIP-55).",
                         tipo="eip55")
    return Direccion(
        False,
        "La suma de comprobación (mayúsculas/minúsculas) no cuadra: seguramente copiaste la "
        "dirección con un error. Cópiala de nuevo completa.",
    )
