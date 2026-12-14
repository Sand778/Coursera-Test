"""Pruebas de extremo a extremo del motor contra un lolMiner falso (tests/fake_lolminer.py)."""

import os
import shutil
import stat
import tempfile
import time
import unittest
from pathlib import Path

from etc.configuracion import ConfigStore
from etc.estadisticas import Stats
from etc.motor import Miner, MinerError

ADDRESS = "0x5aAeb6053F3E94C9b9A09f33669435E7Ef1BeAed"
FAKE = Path(__file__).resolve().parent / "fake_lolminer.py"


def wait_until(predicate, timeout=30.0, step=0.2):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if predicate():
            return True
        time.sleep(step)
    return False


class MotorTestCase(unittest.TestCase):
    def setUp(self):
        FAKE.chmod(FAKE.stat().st_mode | stat.S_IXUSR | stat.S_IXGRP | stat.S_IXOTH)
        self.tmp = tempfile.mkdtemp(prefix="mineroetc-test-")
        os.environ["MINERO_DATA_DIR"] = self.tmp
        self.miner = None

    def tearDown(self):
        if self.miner:
            self.miner.shutdown()
        shutil.rmtree(self.tmp, ignore_errors=True)
        os.environ.pop("MINERO_DATA_DIR", None)

    def make_miner(self, address=ADDRESS, **overrides) -> Miner:
        store = ConfigStore()
        store.update({
            "direccion": address,
            "nombre_equipo": "prueba",
            "lolminer_ruta": str(FAKE),
            "permitir_descarga": False,
            "evitar_suspension": False,
            "temperatura_maxima": 0,
            **overrides,
        })
        self.miner = Miner(store, Stats(store.path.with_name("estadisticas.json")))
        return self.miner


class TestEndToEnd(MotorTestCase):
    def test_mina_y_acepta_acciones(self):
        miner = self.make_miner()
        miner.start()
        self.assertTrue(wait_until(lambda: miner.status()["estado"] == "minando"),
                        "lolMiner (falso) no llegó a minar")
        self.assertTrue(wait_until(lambda: miner.hashrate > 0))
        self.assertTrue(wait_until(lambda: miner.stats.session["aceptadas"] >= 2))
        st = miner.status()
        self.assertTrue(st["pool"]["conectado"])
        self.assertEqual(st["sesion"]["rechazadas"], 0)
        self.assertGreaterEqual(st["gpu"]["cantidad"], 1)
        self.assertIsNotNone(st["gpu"]["temperatura"])

    def test_pausar_y_reanudar(self):
        miner = self.make_miner()
        miner.start()
        self.assertTrue(wait_until(lambda: miner.hashrate > 0))
        miner.pause()
        self.assertTrue(wait_until(lambda: miner.hashrate == 0, timeout=10))
        self.assertEqual(miner.status()["estado"], "pausa")
        self.assertFalse(miner._proc.is_alive())  # lolMiner se detiene al pausar
        miner.resume()
        self.assertTrue(wait_until(lambda: miner._proc.is_alive() and miner.hashrate > 0, timeout=15))

    def test_reinicio_al_caer(self):
        miner = self.make_miner()
        miner.start()
        self.assertTrue(wait_until(lambda: miner.hashrate > 0))
        miner._proc.process.kill()
        self.assertTrue(wait_until(lambda: miner._proc and miner._proc.is_alive()
                                   and miner.hashrate > 0, timeout=20),
                        "el motor no reinició lolMiner")

    def test_sin_direccion_no_arranca(self):
        miner = self.make_miner(address="")
        with self.assertRaises(MinerError):
            miner.start()
        self.assertFalse(miner.running)


if __name__ == "__main__":
    unittest.main()
