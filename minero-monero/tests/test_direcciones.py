"""Pruebas de validación de direcciones de Monero y de Keccak-256."""

import unittest

from monero.direcciones import base58_decode, keccak256, validar_direccion

# Dirección de donación oficial del proyecto Monero (estándar, red principal).
DONACION = "44AFFq5kSiGBoZ4NMDwYtN18obc8AemS33DBLWs3H7otXft3XjrpDtQGv7SqSsaBYBb98uNbr2VBBEt7f2wfn3RVGQBEP3A"


class TestKeccak(unittest.TestCase):
    def test_vectores(self):
        self.assertEqual(keccak256(b"").hex(),
                         "c5d2460186f7233c927e7db2dcc703c0e500b653ca82273b7bfad8045d85a470")
        self.assertEqual(keccak256(b"abc").hex(),
                         "4e03657aea45a94fc7d47ba826c8d667c0d1e6e33a64a036ec44f58fa12d6c45")


class TestBase58(unittest.TestCase):
    def test_decodifica_longitud(self):
        self.assertEqual(len(base58_decode(DONACION)), 69)


class TestDirecciones(unittest.TestCase):
    def test_valida(self):
        r = validar_direccion(DONACION)
        self.assertTrue(r.valida, r.mensaje)
        self.assertEqual(r.tipo, "estándar")

    def test_checksum_malo(self):
        bad = DONACION[:40] + ("A" if DONACION[40] != "A" else "B") + DONACION[41:]
        r = validar_direccion(bad)
        self.assertFalse(r.valida)
        self.assertIn("comprobación", r.mensaje.lower())

    def test_longitud_incorrecta(self):
        self.assertFalse(validar_direccion("44AFFq5kSiGBoZ4").valida)
        self.assertFalse(validar_direccion("").valida)

    def test_caracter_invalido(self):
        # El 0, la O, la I y la l no existen en el alfabeto Base58.
        bad = "0" + DONACION[1:]
        self.assertFalse(validar_direccion(bad).valida)

    def test_prefijo_bitcoin_rechazado(self):
        # Una dirección de Bitcoin no debe validar como Monero.
        self.assertFalse(validar_direccion("bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq").valida)
        self.assertFalse(validar_direccion("1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNa").valida)


if __name__ == "__main__":
    unittest.main()
