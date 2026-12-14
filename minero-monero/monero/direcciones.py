"""Validación de direcciones de Monero (XMR).

Una dirección de Monero no es como la de Bitcoin. Usa:

* **Base58 por bloques** (el formato de CryptoNote): los datos se parten en
  bloques de 8 bytes y cada bloque se codifica en 11 caracteres (los bloques
  parciales usan menos, según una tabla fija). No es el Base58Check de Bitcoin.
* **Keccak-256** (el Keccak original, el mismo de Ethereum, *no* el SHA3 del
  estándar NIST) para la suma de comprobación: los últimos 4 bytes deben ser los
  primeros 4 del Keccak-256 de todo lo anterior.

Estructura decodificada:

    [etiqueta de red (1 byte)] [clave de gasto (32)] [clave de vista (32)]
    [id de pago (8, solo integradas)] [suma de comprobación (4)]

Etiquetas de red (mainnet):
    18 → dirección estándar (empieza por «4», 95 caracteres)
    19 → dirección integrada (empieza por «4», 106 caracteres)
    42 → subdirección       (empieza por «8», 95 caracteres)

Todo esto se valida sin librerías externas: Keccak y Base58 van aquí mismo.
"""

from __future__ import annotations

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
        # θ
        c = [state[x] ^ state[x + 5] ^ state[x + 10] ^ state[x + 15] ^ state[x + 20]
             for x in range(5)]
        d = [c[(x - 1) % 5] ^ _rotl64(c[(x + 1) % 5], 1) for x in range(5)]
        for x in range(5):
            for y in range(0, 25, 5):
                state[x + y] ^= d[x]
        # ρ y π
        b = [0] * 25
        for x in range(5):
            for y in range(5):
                b[y + ((2 * x + 3 * y) % 5) * 5] = _rotl64(state[x + 5 * y], _KECCAK_ROT[x][y])
        # χ
        for x in range(5):
            for y in range(0, 25, 5):
                state[x + y] = b[x + y] ^ ((~b[(x + 1) % 5 + y]) & b[(x + 2) % 5 + y])
        # ι
        state[0] ^= _KECCAK_RC[rnd]


def keccak256(data: bytes) -> bytes:
    """Keccak-256 original (el de Monero/Ethereum). Suficientemente rápido aquí."""
    rate = 136  # 1088 bits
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
    out = b"".join(state[i].to_bytes(8, "little") for i in range(4))
    return out[:32]


# --------------------------------------------------------------------------------------
# Base58 por bloques (CryptoNote)
# --------------------------------------------------------------------------------------

_ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
_INDEX = {c: i for i, c in enumerate(_ALPHABET)}
# Cuántos bytes corresponden a cada longitud de bloque codificado (0..11 caracteres).
_BLOCK_SIZES = {0: 0, 2: 1, 3: 2, 5: 3, 6: 4, 7: 5, 9: 6, 10: 7, 11: 8}
_FULL_BLOCK_CHARS = 11
_FULL_BLOCK_BYTES = 8


class _Base58Error(ValueError):
    pass


def _decode_block(block: str, size: int) -> bytes:
    num = 0
    for ch in block:
        digit = _INDEX.get(ch)
        if digit is None:
            raise _Base58Error(f"carácter no válido «{ch}»")
        num = num * 58 + digit
    if num >> (8 * size):
        raise _Base58Error("bloque fuera de rango")
    return num.to_bytes(size, "big")


def base58_decode(text: str) -> bytes:
    """Decodifica Base58 por bloques de CryptoNote. Lanza _Base58Error si es inválido."""
    if not text:
        raise _Base58Error("cadena vacía")
    out = bytearray()
    full = len(text) // _FULL_BLOCK_CHARS
    rest = len(text) % _FULL_BLOCK_CHARS
    for i in range(full):
        out += _decode_block(text[i * 11:i * 11 + 11], _FULL_BLOCK_BYTES)
    if rest:
        size = _BLOCK_SIZES.get(rest)
        if size is None:
            raise _Base58Error("longitud de bloque final no válida")
        out += _decode_block(text[full * 11:], size)
    return bytes(out)


# --------------------------------------------------------------------------------------
# Validación de direcciones
# --------------------------------------------------------------------------------------

# etiqueta de red → (nombre legible, longitud total decodificada en bytes)
_MAINNET = {
    18: ("estándar", 69),
    19: ("integrada (con ID de pago)", 77),
    42: ("subdirección", 69),
}
_OTHER_NETS = {
    53: "red de pruebas (testnet)", 54: "red de pruebas (testnet)",
    63: "red de pruebas (testnet)", 24: "red de ensayo (stagenet)",
    25: "red de ensayo (stagenet)", 36: "red de ensayo (stagenet)",
}


@dataclass
class Direccion:
    valida: bool
    mensaje: str
    tipo: str = ""
    red: str = "mainnet"

    def to_dict(self) -> dict:
        return {"valida": self.valida, "mensaje": self.mensaje, "tipo": self.tipo, "red": self.red}


def _read_varint(data: bytes) -> tuple[int, int]:
    """Lee un varint estilo CryptoNote. Devuelve (valor, bytes_leídos)."""
    result = 0
    shift = 0
    for i, byte in enumerate(data):
        result |= (byte & 0x7F) << shift
        if not byte & 0x80:
            return result, i + 1
        shift += 7
        if shift > 63:
            break
    raise _Base58Error("varint de etiqueta no válido")


def validar_direccion(direccion: str) -> Direccion:
    """Valida una dirección de Monero; devuelve un objeto con el resultado y un mensaje."""
    text = (direccion or "").strip()
    if not text:
        return Direccion(False, "Escribe tu dirección de Monero.")
    if len(text) not in (95, 106):
        return Direccion(
            False,
            "Una dirección de Monero tiene 95 caracteres (o 106 si es integrada). "
            f"La que escribiste tiene {len(text)}.",
        )
    try:
        raw = base58_decode(text)
    except _Base58Error:
        return Direccion(False, "La dirección contiene caracteres o un formato no válidos.")

    try:
        tag, tag_len = _read_varint(raw)
    except _Base58Error:
        return Direccion(False, "La dirección no tiene una etiqueta de red válida.")

    body = raw[:-4]
    checksum = raw[-4:]
    if keccak256(body)[:4] != checksum:
        return Direccion(
            False,
            "La suma de comprobación no coincide: seguramente copiaste la dirección con "
            "un error. Cópiala de nuevo completa.",
        )

    if tag in _MAINNET:
        nombre, expected_len = _MAINNET[tag]
        if len(raw) != expected_len:
            return Direccion(False, "La dirección tiene un tamaño incorrecto para su tipo.")
        # Comprobación de coherencia del prefijo visible.
        first = text[0]
        if tag in (18, 19) and first != "4":
            return Direccion(False, "Una dirección estándar de Monero debería empezar por «4».")
        if tag == 42 and first != "8":
            return Direccion(False, "Una subdirección de Monero debería empezar por «8».")
        return Direccion(True, f"Dirección de Monero válida · {nombre}", tipo=nombre)

    if tag in _OTHER_NETS:
        red = _OTHER_NETS[tag]
        return Direccion(
            True,
            f"Dirección válida, pero es de la {red}, no de la red principal. "
            "Para minar de verdad necesitas una dirección de la red principal (mainnet).",
            tipo="otra red",
            red=red,
        )

    return Direccion(False, "La etiqueta de red no corresponde a una dirección de Monero conocida.")
