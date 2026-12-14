"""Pruebas del gestor de lolMiner: nombres de archivo, argumentos y parseo del API."""

import sys
import unittest
from pathlib import Path

from etc import lolminer as lol


class TestAssets(unittest.TestCase):
    def test_binary_filename(self):
        self.assertIn(lol.binary_filename(), ("lolMiner", "lolMiner.exe"))

    def test_download_url(self):
        # macOS no tiene build; en Linux/Windows el patrón debe ser correcto.
        if sys.platform == "darwin":
            with self.assertRaises(lol.LolminerError):
                lol.asset_name("1.95")
        else:
            url = lol.download_url("1.95")
            self.assertTrue(url.startswith("https://github.com/Lolliedieb/lolMiner-releases/releases/download/1.95/"))
            self.assertIn("lolMiner_v1.95_", url)


class TestBuildArgs(unittest.TestCase):
    def test_args_etchash(self):
        cfg = {
            "nombre_equipo": "rig1", "modo": "eficiencia", "dispositivos": "NVIDIA",
            "temperatura_maxima": 80,
            "pools": [{"url": "etc.2miners.com:1010", "tls": False, "contrasena": "x"},
                      {"url": "pool.woolypooly.com:35000", "tls": True, "contrasena": "x"}],
        }
        args = lol.build_args(cfg, "0xADDR", 4068, Path("/x/lolMiner"))
        self.assertIn("ETCHASH", args)
        self.assertIn("--apiport", args)
        self.assertEqual(args[args.index("--apiport") + 1], "4068")
        # Failover: ambos pools, separados por coma.
        pool_arg = args[args.index("--pool") + 1]
        self.assertEqual(pool_arg, "etc.2miners.com:1010,pool.woolypooly.com:35000")
        self.assertEqual(args[args.index("--tls") + 1], "off,on")
        self.assertEqual(args[args.index("--devices") + 1], "NVIDIA")
        self.assertEqual(args[args.index("--mode") + 1], "b")  # eficiencia
        self.assertIn("--tstop", args)
        self.assertEqual(args[args.index("--tstop") + 1], "80")

    def test_modo_rendimiento(self):
        args = lol.build_args({"pools": [{"url": "a:1"}], "modo": "rendimiento",
                               "temperatura_maxima": 0}, "0xA", 1, Path("/x/lolMiner"))
        self.assertEqual(args[args.index("--mode") + 1], "a")
        self.assertNotIn("--tstop", args)  # 0 = desactivado


class TestParseStats(unittest.TestCase):
    def test_parseo(self):
        data = {
            "Software": "lolMiner 1.95",
            "Session": {"Uptime": 120, "Active_GPUs": 2, "Performance_Summary": 50.8,
                        "Performance_Unit": "mh/s", "Accepted": 42, "Submitted": 43,
                        "TotalPower": 240.0},
            "Workers": [{"Name": "RTX 3060", "Temp": 62}, {"Name": "RTX 3060", "Temp": 65}],
            "Stratum": {"Current_Pool": "etc.2miners.com:1010"},
        }
        p = lol.parse_stats(data)
        self.assertEqual(p["hashrate"], 50_800_000.0)  # 50.8 MH/s en H/s
        self.assertEqual(p["aceptadas"], 42)
        self.assertEqual(p["rechazadas"], 1)
        self.assertEqual(p["gpus"], 2)
        self.assertEqual(p["temperatura"], 65)
        self.assertEqual(p["pool"], "etc.2miners.com:1010")
        self.assertTrue(p["conectado"])

    def test_vacio(self):
        p = lol.parse_stats({})
        self.assertEqual(p["hashrate"], 0.0)
        self.assertFalse(p["conectado"])


if __name__ == "__main__":
    unittest.main()
