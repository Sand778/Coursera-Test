"""Pruebas de configuración, protección, calculadora y seguridad del panel web."""

import datetime as dt
import http.client
import json
import os
import shutil
import tempfile
import unittest
from pathlib import Path

from minero.configuracion import ConfigError, ConfigStore, default_config, normalize
from minero.direcciones import validar_direccion
from minero.rentabilidad import calculate, describe_years
from minero.sistema import Protection, within_schedule
from minero.stratum import parse_pool_url

ADDRESS = "bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq"


class TempDirTestCase(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp(prefix="minero-test-")
        os.environ["MINERO_DATA_DIR"] = self.tmp

    def tearDown(self):
        shutil.rmtree(self.tmp, ignore_errors=True)
        os.environ.pop("MINERO_DATA_DIR", None)


class TestAddresses(unittest.TestCase):
    def test_valid_and_invalid(self):
        valid = ["1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNa", "3J98t1WpEZ73CNmQviecrnyiWrnqRhWNLy", ADDRESS,
                 "bc1p0xlxvlhemja6c4dqv22uapctqupfhlxm9h8z3k2e72q4k9hcz7vqzk5jj0",
                 "bc1qrp33g0q5c5txsp9arysrx4k6zdkfs4nce4xj0gdcccefvpysxf3qccfmv3"]
        for address in valid:
            with self.subTest(address=address):
                self.assertTrue(validar_direccion(address).valida)
        invalid = ["", "hola", "1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNb",
                   "bc1qw508d6qejxtdg4y5r3zarvary0c5xw7kv8f3t5",       # suma incorrecta
                   "tb1qw508d6qejxtdg4y5r3zarvary0c5xw7kxpjzsx",       # testnet
                   "bc1Qw508d6qejxtdg4y5r3zarvary0c5xw7kv8f3t4",       # mayúsculas mezcladas
                   "bc1pw508d6qejxtdg4y5r3zarvary0c5xw7kw508d6qejxtdg4y5r3zarvary0c5xw7k7grplx"]  # bech32 en v1
        for address in invalid:
            with self.subTest(address=address):
                self.assertFalse(validar_direccion(address).valida)


class TestConfig(TempDirTestCase):
    def test_defaults_and_clamping(self):
        cfg = normalize({"hilos": 999, "intensidad": 3, "temperatura_maxima": 20,
                         "horario_inicio": "7:5", "moneda": "btc", "pools": "basura"})
        self.assertEqual(cfg["hilos"], os.cpu_count())
        self.assertEqual(cfg["intensidad"], 10)
        self.assertEqual(cfg["temperatura_maxima"], 50)
        self.assertEqual(cfg["horario_inicio"], default_config()["horario_inicio"])
        self.assertEqual(cfg["moneda"], "USD")
        self.assertTrue(cfg["pools"])

    def test_strict_rejects_bad_values(self):
        store = ConfigStore()
        with self.assertRaises(ConfigError):
            store.update({"direccion": "1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNb"})
        with self.assertRaises(ConfigError):
            store.update({"pools": [{"url": "http://sin-puerto"}]})
        with self.assertRaises(ConfigError):
            store.update({"horario_fin": "25:00"})
        cfg = store.update({"direccion": ADDRESS.upper(), "nombre_equipo": "mi pc!"})
        self.assertEqual(cfg["direccion"], ADDRESS)
        self.assertEqual(cfg["nombre_equipo"], "mipc")

    def test_corrupt_file_is_recovered(self):
        path = Path(self.tmp) / "config.json"
        path.write_text("{esto no es json", encoding="utf-8")
        store = ConfigStore(path)
        self.assertEqual(store.get()["intensidad"], 100)
        self.assertTrue(list(Path(self.tmp).glob("config.corrupto-*.json")))
        self.assertEqual(json.loads(path.read_text(encoding="utf-8"))["intensidad"], 100)

    def test_pool_urls(self):
        self.assertEqual(parse_pool_url("stratum+tcp://public-pool.io:21496"), ("public-pool.io", 21496, False))
        self.assertEqual(parse_pool_url("stratum+ssl://pool.ejemplo.com:443"), ("pool.ejemplo.com", 443, True))
        self.assertEqual(parse_pool_url("solo.ckpool.org:3333"), ("solo.ckpool.org", 3333, False))
        for bad in ("http://x.com:80", "stratum+tcp://sinpuerto.com", "stratum+tcp://:3333"):
            with self.subTest(url=bad), self.assertRaises(ValueError):
                parse_pool_url(bad)


class TestProtection(unittest.TestCase):
    def test_schedule(self):
        at = lambda h, m: dt.datetime(2026, 1, 1, h, m)  # noqa: E731
        self.assertTrue(within_schedule("22:00", "07:00", at(23, 30)))
        self.assertTrue(within_schedule("22:00", "07:00", at(3, 0)))
        self.assertFalse(within_schedule("22:00", "07:00", at(12, 0)))
        self.assertTrue(within_schedule("09:00", "17:00", at(9, 0)))
        self.assertFalse(within_schedule("09:00", "17:00", at(17, 0)))
        self.assertTrue(within_schedule("08:00", "08:00", at(1, 0)))

    def test_rules(self):
        cfg = default_config()
        prot = Protection()
        prot.battery = {"disponible": True, "en_bateria": True, "porcentaje": 50}
        self.assertIn("batería", prot.evaluate(cfg))
        cfg["pausar_con_bateria"] = False
        self.assertIsNone(prot.evaluate(cfg))
        # Temperatura con histéresis: pausa a 85 °C y reanuda por debajo de 80 °C.
        prot.temperature = 86
        self.assertIn("caliente", prot.evaluate(cfg))
        prot.temperature = 82
        self.assertIn("caliente", prot.evaluate(cfg))
        prot.temperature = 79
        self.assertIsNone(prot.evaluate(cfg))
        cfg["solo_inactivo"] = True
        prot.idle = 10
        self.assertIn("usando", prot.evaluate(cfg))
        prot.idle = 3600
        self.assertIsNone(prot.evaluate(cfg))


class TestProfitability(unittest.TestCase):
    NETWORK = {"dificultad": 1e14, "hashrate_red": 7e20, "altura": 900_000,
               "comisiones_bloque_btc": 0.0, "precio": {"USD": 100_000.0, "EUR": 90_000.0}}

    def test_expected_values(self):
        r = calculate(5e6, 50, 0.2, self.NETWORK)
        blocks_per_day = 5e6 * 86400 / (1e14 * 2 ** 32)
        self.assertAlmostEqual(r["bloques_por_dia"], blocks_per_day)
        self.assertAlmostEqual(r["btc_esperados_dia"], blocks_per_day * 3.125)
        self.assertAlmostEqual(r["costo_electricidad_dia"], 50 * 24 / 1000 * 0.2)
        self.assertLess(r["balance_mes"], 0)
        self.assertNotIn("edad del universo", r["resumen"])  # 2.700 millones de años
        self.assertIn("edad del universo", calculate(5e5, 50, 0.2, self.NETWORK)["resumen"])
        self.assertEqual(r["moneda"], "USD")

    def test_zero_hashrate(self):
        r = calculate(0, 50, 0.2, self.NETWORK, "EUR")
        self.assertEqual(r["tiempo_promedio_texto"], "nunca")
        self.assertIsNone(r["anios_promedio_por_bloque"])
        self.assertEqual(r["precio_btc"], 90_000.0)

    def test_describe_years(self):
        self.assertEqual(describe_years(0.5 / 365), "12.0 horas")
        self.assertEqual(describe_years(10 / 365), "10 días")
        self.assertEqual(describe_years(3.9e9), "3,9 mil millones de años")


class TestPanelSecurity(TempDirTestCase):
    def setUp(self):
        super().setUp()
        from minero.estadisticas import Stats
        from minero.motor import Miner
        from minero.panel import MemoryLogHandler, PanelServer

        self.store = ConfigStore()
        self.miner = Miner(self.store, Stats(Path(self.tmp) / "estadisticas.json"))
        self.server = PanelServer(self.miner, self.store, 0, MemoryLogHandler())
        self.server.start()
        self.port = self.server.port

    def tearDown(self):
        self.server.stop()
        self.miner.shutdown()
        super().tearDown()

    def request(self, method, path, body=None, token=True, host=None):
        conn = http.client.HTTPConnection("127.0.0.1", self.port, timeout=10)
        headers = {"Host": host or f"127.0.0.1:{self.port}"}
        if token:
            headers["X-Minero-Token"] = self.server.token
        payload = None
        if body is not None:
            payload = json.dumps(body)
            headers["Content-Type"] = "application/json"
        conn.request(method, path, body=payload, headers=headers)
        response = conn.getresponse()
        data = response.read()
        conn.close()
        return response.status, data

    def test_index_includes_token_and_csp(self):
        status, body = self.request("GET", "/", token=False)
        self.assertEqual(status, 200)
        self.assertIn(self.server.token.encode(), body)

    def test_api_requires_token(self):
        self.assertEqual(self.request("GET", "/api/estado", token=False)[0], 403)
        self.assertEqual(self.request("POST", "/api/iniciar", {}, token=False)[0], 403)
        self.assertEqual(self.request("GET", "/api/ping", token=False)[0], 200)

    def test_foreign_host_is_rejected(self):
        self.assertEqual(self.request("GET", "/", host="atacante.com")[0], 403)
        self.assertEqual(self.request("GET", "/api/estado", host=f"evil.com:{self.port}")[0], 403)

    def test_status_and_config_roundtrip(self):
        status, body = self.request("GET", "/api/estado?historial=1")
        self.assertEqual(status, 200)
        data = json.loads(body)
        self.assertEqual(data["estado"], "detenido")
        self.assertFalse(data["configurado"])
        self.assertIn("historial", data)

        status, body = self.request("POST", "/api/config", {"config": {"direccion": "malísima"}})
        self.assertEqual(status, 422)
        status, body = self.request("POST", "/api/config", {"config": {"direccion": ADDRESS, "intensidad": 60}})
        self.assertEqual(status, 200)
        self.assertEqual(self.store.get()["intensidad"], 60)

        status, body = self.request("POST", "/api/validar-direccion", {"direccion": ADDRESS})
        self.assertTrue(json.loads(body)["valida"])

    def test_start_without_address_gives_friendly_error(self):
        status, body = self.request("POST", "/api/iniciar", {})
        self.assertEqual(status, 409)
        self.assertIn("dirección", json.loads(body)["error"])

    def test_bad_json_and_unknown_route(self):
        conn = http.client.HTTPConnection("127.0.0.1", self.port, timeout=10)
        conn.request("POST", "/api/config", body=b"{roto", headers={
            "Host": f"127.0.0.1:{self.port}", "X-Minero-Token": self.server.token,
            "Content-Type": "application/json"})
        self.assertEqual(conn.getresponse().status, 400)
        conn.close()
        self.assertEqual(self.request("GET", "/api/nada")[0], 404)


if __name__ == "__main__":
    unittest.main()
