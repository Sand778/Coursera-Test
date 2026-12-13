"""Validación de direcciones de Bitcoin (Legacy, P2SH, SegWit y Taproot).

Implementa Base58Check y Bech32/Bech32m (BIP-173 y BIP-350) para detectar
errores de copiado antes de mandar la dirección al pool. Una dirección con un
solo carácter equivocado haría que cualquier recompensa se perdiera.
"""

from __future__ import annotations

from dataclasses import asdict, dataclass

from .bitcoin import dsha256

_B58_ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
_B58_INDEX = {c: i for i, c in enumerate(_B58_ALPHABET)}

_BECH32_CHARSET = "qpzry9x8gf2tvdw0s3jn54khce6mua7l"
_BECH32M_CONST = 0x2BC830A3

_BASE58_VERSIONS = {
    0x00: ("mainnet", "Legacy (P2PKH)"),
    0x05: ("mainnet", "Script (P2SH)"),
    0x6F: ("testnet", "Legacy (P2PKH)"),
    0xC4: ("testnet", "Script (P2SH)"),
}
_SEGWIT_HRPS = {"bc": "mainnet", "tb": "testnet", "bcrt": "regtest"}


@dataclass
class ResultadoDireccion:
    valida: bool
    mensaje: str
    tipo: str = ""
    red: str = ""

    def to_dict(self) -> dict:
        return asdict(self)


def _b58decode_check(text: str) -> bytes:
    number = 0
    for char in text:
        if char not in _B58_INDEX:
            raise ValueError(f"el carácter «{char}» no es válido en una dirección")
        number = number * 58 + _B58_INDEX[char]
    body = number.to_bytes((number.bit_length() + 7) // 8, "big")
    leading_zeros = len(text) - len(text.lstrip("1"))
    raw = b"\x00" * leading_zeros + body
    if len(raw) < 5:
        raise ValueError("la dirección es demasiado corta")
    payload, checksum = raw[:-4], raw[-4:]
    if dsha256(payload)[:4] != checksum:
        raise ValueError("la suma de verificación no coincide (¿un carácter mal copiado?)")
    return payload


def _bech32_polymod(values: list[int]) -> int:
    generator = (0x3B6A57B2, 0x26508E6D, 0x1EA119FA, 0x3D4233DD, 0x2A1462B3)
    chk = 1
    for value in values:
        top = chk >> 25
        chk = ((chk & 0x1FFFFFF) << 5) ^ value
        for i in range(5):
            if (top >> i) & 1:
                chk ^= generator[i]
    return chk


def _bech32_hrp_expand(hrp: str) -> list[int]:
    return [ord(c) >> 5 for c in hrp] + [0] + [ord(c) & 31 for c in hrp]


def _bech32_decode(text: str) -> tuple[str, list[int], str]:
    if any(ord(c) < 33 or ord(c) > 126 for c in text):
        raise ValueError("contiene caracteres no válidos")
    if text.lower() != text and text.upper() != text:
        raise ValueError("mezcla mayúsculas y minúsculas")
    text = text.lower()
    pos = text.rfind("1")
    if pos < 1 or pos + 7 > len(text) or len(text) > 90:
        raise ValueError("formato bech32 incorrecto")
    if any(c not in _BECH32_CHARSET for c in text[pos + 1:]):
        raise ValueError("contiene caracteres que no existen en bech32 (b, i, o o 1)")
    hrp = text[:pos]
    data = [_BECH32_CHARSET.find(c) for c in text[pos + 1:]]
    const = _bech32_polymod(_bech32_hrp_expand(hrp) + data)
    if const == 1:
        encoding = "bech32"
    elif const == _BECH32M_CONST:
        encoding = "bech32m"
    else:
        raise ValueError("la suma de verificación no coincide (¿un carácter mal copiado?)")
    return hrp, data[:-6], encoding


def _convertbits(data: list[int], frombits: int, tobits: int, pad: bool) -> list[int] | None:
    acc = 0
    bits = 0
    out: list[int] = []
    maxv = (1 << tobits) - 1
    max_acc = (1 << (frombits + tobits - 1)) - 1
    for value in data:
        if value < 0 or value >> frombits:
            return None
        acc = ((acc << frombits) | value) & max_acc
        bits += frombits
        while bits >= tobits:
            bits -= tobits
            out.append((acc >> bits) & maxv)
    if pad:
        if bits:
            out.append((acc << (tobits - bits)) & maxv)
    elif bits >= frombits or ((acc << (tobits - bits)) & maxv):
        return None
    return out


def _segwit_type(version: int, program_len: int) -> str:
    if version == 0 and program_len == 20:
        return "SegWit nativa (P2WPKH)"
    if version == 0 and program_len == 32:
        return "SegWit nativa (P2WSH)"
    if version == 1 and program_len == 32:
        return "Taproot (P2TR)"
    return f"SegWit versión {version}"


def validar_direccion(text: str) -> ResultadoDireccion:
    """Valida una dirección y explica el problema en lenguaje sencillo."""
    address = (text or "").strip()
    if not address:
        return ResultadoDireccion(False, "Escribe o pega tu dirección de Bitcoin.")
    if len(address) < 14 or len(address) > 90:
        return ResultadoDireccion(False, "La longitud no corresponde a una dirección de Bitcoin.")

    lowered = address.lower()
    prefix = lowered.split("1", 1)[0] if "1" in lowered else ""
    if prefix in _SEGWIT_HRPS:
        try:
            hrp, data, encoding = _bech32_decode(address)
            if not data:
                raise ValueError("la dirección está vacía")
            version = data[0]
            program = _convertbits(data[1:], 5, 8, False)
            if program is None or not 2 <= len(program) <= 40 or version > 16:
                raise ValueError("el contenido de la dirección no es válido")
            if version == 0 and len(program) not in (20, 32):
                raise ValueError("longitud de programa SegWit incorrecta")
            if (version == 0) != (encoding == "bech32"):
                raise ValueError("codificación incorrecta para esta versión de SegWit")
        except ValueError as exc:
            return ResultadoDireccion(False, f"Dirección no válida: {exc}.")
        red = _SEGWIT_HRPS[hrp]
        tipo = _segwit_type(version, len(program))
    else:
        try:
            payload = _b58decode_check(address)
        except ValueError as exc:
            return ResultadoDireccion(False, f"Dirección no válida: {exc}.")
        if len(payload) != 21 or payload[0] not in _BASE58_VERSIONS:
            return ResultadoDireccion(False, "Dirección no válida: no es una dirección de Bitcoin.")
        red, tipo = _BASE58_VERSIONS[payload[0]]

    if red != "mainnet":
        return ResultadoDireccion(
            False,
            f"Es una dirección de {red} (red de pruebas). Usa una dirección de la red principal "
            "que empiece por 1, 3 o bc1.",
            tipo,
            red,
        )
    return ResultadoDireccion(True, f"Dirección válida · {tipo}", tipo, red)
