"""Pruebas del gestor de XMRig: nombres de archivo, firmas, config y parseo del API."""

import unittest
from pathlib import Path

from monero import xmrig


class TestAssets(unittest.TestCase):
    def test_asset_name_por_sistema(self):
        # No dependemos del sistema actual: comprobamos el patrón para cada caso.
        self.assertTrue(xmrig.asset_name("6.22.2").startswith("xmrig-6.22.2-"))
        self.assertIn(xmrig.binary_filename(), ("xmrig", "xmrig.exe"))

    def test_download_urls(self):
        url, sums = xmrig.download_urls("6.22.2")
        self.assertTrue(url.startswith("https://github.com/xmrig/xmrig/releases/download/v6.22.2/"))
        self.assertTrue(sums.endswith("/SHA256SUMS"))

    def test_parse_sha256sums(self):
        text = (
            "abc123  xmrig-6.22.2-linux-static-x64.tar.gz\n"
            "def456 *xmrig-6.22.2-msvc-win64.zip\n"
        )
        self.assertEqual(xmrig.parse_sha256sums(text, "xmrig-6.22.2-linux-static-x64.tar.gz"), "abc123")
        self.assertEqual(xmrig.parse_sha256sums(text, "xmrig-6.22.2-msvc-win64.zip"), "def456")
        self.assertIsNone(xmrig.parse_sha256sums(text, "no-existe.zip"))


class TestBuildConfig(unittest.TestCase):
    def test_config_contiene_lo_esencial(self):
        cfg = {
            "nombre_equipo": "pc-juan", "intensidad": 60, "prioridad_baja": True,
            "huge_pages": True, "donate_level": 1, "pausar_con_bateria": True,
            "pausar_si_activo": True, "segundos_inactividad": 15,
            "pools": [{"url": "pool.supportxmr.com:3333", "tls": False, "contrasena": "x"}],
        }
        conf = xmrig.build_config(cfg, "DIRECCION_XMR", 45000, "SECreto", Path("/tmp/x.log"))
        self.assertEqual(conf["http"]["port"], 45000)
        self.assertEqual(conf["http"]["access-token"], "SECreto")
        self.assertFalse(conf["http"]["restricted"])
        self.assertEqual(conf["cpu"]["max-threads-hint"], 60)
        self.assertEqual(conf["cpu"]["priority"], 1)
        self.assertTrue(conf["pause-on-battery"])
        self.assertEqual(conf["pause-on-active"], 15)
        pool = conf["pools"][0]
        self.assertEqual(pool["user"], "DIRECCION_XMR")
        self.assertEqual(pool["url"], "pool.supportxmr.com:3333")
        self.assertEqual(pool["coin"], "monero")

    def test_pausa_por_uso_desactivada(self):
        cfg = {"pools": [{"url": "a:1"}], "pausar_si_activo": False}
        conf = xmrig.build_config(cfg, "ADDR", 1, "t", Path("/tmp/x.log"))
        self.assertFalse(conf["pause-on-active"])

    def test_gpu_opencl(self):
        conf = xmrig.build_config({"pools": [{"url": "a:1"}], "usar_gpu": True,
                                   "gpu_plataforma": "NVIDIA"}, "A", 1, "t", Path("/tmp/x.log"))
        self.assertTrue(conf["opencl"]["enabled"])
        self.assertEqual(conf["opencl"]["platform"], "NVIDIA")
        self.assertFalse(conf["cuda"]["enabled"])
        off = xmrig.build_config({"pools": [{"url": "a:1"}]}, "A", 1, "t", Path("/tmp/x.log"))
        self.assertFalse(off["opencl"]["enabled"])


class TestParseBackends(unittest.TestCase):
    def test_parseo(self):
        data = [
            {"type": "cpu", "enabled": True, "hashrate": {"total": [500.0, 490.0, 480.0]}},
            {"type": "opencl", "enabled": True, "hashrate": {"total": [180.0, 175.0, 170.0]},
             "threads": [{"name": "GTX 1050 Ti"}]},
        ]
        b = xmrig.parse_backends(data)
        self.assertTrue(b["gpu_activa"])
        self.assertEqual(b["gpu_hashrate"], 180.0)
        self.assertEqual(b["gpu_nombre"], "GTX 1050 Ti")
        self.assertEqual(b["cpu_hashrate"], 500.0)

    def test_gpu_desactivada(self):
        data = [{"type": "cpu", "enabled": True, "hashrate": {"total": [500.0]}},
                {"type": "opencl", "enabled": False, "hashrate": {"total": [None]}}]
        b = xmrig.parse_backends(data)
        self.assertFalse(b["gpu_activa"])
        self.assertEqual(b["gpu_hashrate"], 0.0)


class TestParseSummary(unittest.TestCase):
    def test_parseo(self):
        summary = {
            "version": "6.22.2", "uptime": 100, "paused": False,
            "cpu": {"brand": "Intel i7"},
            "hashrate": {"total": [512.0, 510.0, 500.0], "highest": 520.0},
            "results": {"shares_good": 10, "shares_total": 11, "diff_current": 120000,
                        "hashes_total": 50000},
            "connection": {"pool": "pool.x:3333", "uptime": 90, "ping": 20, "failures": 0},
        }
        p = xmrig.parse_summary(summary)
        self.assertEqual(p["hashrate"], 512.0)
        self.assertEqual(p["aceptadas"], 10)
        self.assertEqual(p["rechazadas"], 1)
        self.assertEqual(p["pool"], "pool.x:3333")
        self.assertTrue(p["conectado"])
        self.assertEqual(p["cpu"], "Intel i7")

    def test_parseo_vacio(self):
        p = xmrig.parse_summary({})
        self.assertEqual(p["hashrate"], 0.0)
        self.assertEqual(p["aceptadas"], 0)
        self.assertFalse(p["conectado"])


if __name__ == "__main__":
    unittest.main()
