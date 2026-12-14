"""Pruebas de validación de direcciones de Ethereum Classic (EIP-55) y de Keccak-256."""

import unittest

from etc.direcciones import keccak256, to_checksum_address, validar_direccion

# Vectores canónicos de EIP-55.
VECTORS = [
    "0x5aAeb6053F3E94C9b9A09f33669435E7Ef1BeAed",
    "0xfB6916095ca1df60bB79Ce92cE3Ea74c37c5d359",
    "0xdbF03B407c01E7cD3CBea99509d93f8DDDC8C6FB",
    "0xD1220A0cf47c7B9Be7A2E6BA89F429762e7b9aDb",
]


class TestKeccak(unittest.TestCase):
    def test_vector(self):
        self.assertEqual(keccak256(b"").hex(),
                         "c5d2460186f7233c927e7db2dcc703c0e500b653ca82273b7bfad8045d85a470")


class TestChecksum(unittest.TestCase):
    def test_roundtrip(self):
        for v in VECTORS:
            self.assertEqual(to_checksum_address(v), v)


class TestDirecciones(unittest.TestCase):
    def test_eip55_valida(self):
        r = validar_direccion(VECTORS[0])
        self.assertTrue(r.valida, r.mensaje)
        self.assertEqual(r.tipo, "eip55")

    def test_minusculas_valida(self):
        self.assertTrue(validar_direccion(VECTORS[0].lower()).valida)

    def test_checksum_malo(self):
        bad = "0x5Aaeb6053F3E94C9b9A09f33669435E7Ef1BeAed"  # cambia una mayúscula
        r = validar_direccion(bad)
        self.assertFalse(r.valida)
        self.assertIn("comprobación", r.mensaje.lower())

    def test_longitud_y_formato(self):
        self.assertFalse(validar_direccion("0x1234").valida)
        self.assertFalse(validar_direccion("").valida)
        self.assertFalse(validar_direccion("5aAeb6053F3E94C9b9A09f33669435E7Ef1BeAed").valida)  # sin 0x
        self.assertFalse(validar_direccion("0xZZZZ6053F3E94C9b9A09f33669435E7Ef1BeAed").valida)  # no hex

    def test_direccion_bitcoin_rechazada(self):
        self.assertFalse(validar_direccion("bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq").valida)


if __name__ == "__main__":
    unittest.main()
