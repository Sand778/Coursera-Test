"""Pruebas de extremo a extremo del motor contra un XMRig falso (tests/fake_xmrig.py)."""

import os
import shutil
import stat
import tempfile
import time
import unittest
from pathlib import Path

from monero.configuracion import ConfigStore
from monero.estadisticas import Stats
from monero.motor import Miner, MinerError

DONACION = "44AFFq5kSiGBoZ4NMDwYtN18obc8AemS33DBLWs3H7otXft3XjrpDtQGv7SqSsaBYBb98uNbr2VBBEt7f2wfn3RVGQBEP3A"
FAKE = Path(__file__).resolve().parent / "fake_xmrig.py"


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
        self.tmp = tempfile.mkdtemp(prefix="mineroxmr-test-")
        os.environ["MINERO_DATA_DIR"] = self.tmp
        self.miner = None

    def tearDown(self):
        if self.miner:
            self.miner.shutdown()
        shutil.rmtree(self.tmp, ignore_errors=True)
        os.environ.pop("MINERO_DATA_DIR", None)

    def make_miner(self, address=DONACION, **overrides) -> Miner:
        store = ConfigStore()
        cfg = {
            "direccion": address,
            "nombre_equipo": "prueba",
            "xmrig_ruta": str(FAKE),
            "permitir_descarga": False,
            "evitar_suspension": False,
            "pausar_con_bateria": False,
            "temperatura_maxima": 0,
            **overrides,
        }
        store.update(cfg)
        self.miner = Miner(store, Stats(store.path.with_name("estadisticas.json")))
        return self.miner


class TestEndToEnd(MotorTestCase):
    def test_mina_y_acepta_acciones(self):
        miner = self.make_miner()
        miner.start()
        self.assertTrue(wait_until(lambda: miner.status()["estado"] == "minando"),
                        "XMRig (falso) no llegó a minar")
        self.assertTrue(wait_until(lambda: miner.hashrate > 0))
        self.assertTrue(wait_until(lambda: miner.stats.session["aceptadas"] >= 2),
                        "no se acumularon acciones aceptadas")
        st = miner.status()
        self.assertTrue(st["pool"]["conectado"])
        self.assertEqual(st["sesion"]["rechazadas"], 0)
        self.assertGreater(st["hashrate"], 0)

    def test_pausar_y_reanudar(self):
        miner = self.make_miner()
        miner.start()
        self.assertTrue(wait_until(lambda: miner.hashrate > 0))
        miner.pause()
        self.assertTrue(wait_until(lambda: miner.hashrate == 0, timeout=10))
        self.assertEqual(miner.status()["estado"], "pausa")
        aceptadas = miner.stats.session["aceptadas"]
        time.sleep(2)
        self.assertLessEqual(miner.stats.session["aceptadas"] - aceptadas, 1)
        miner.resume()
        self.assertTrue(wait_until(lambda: miner.hashrate > 0, timeout=10))

    def test_reinicio_al_caer_xmrig(self):
        miner = self.make_miner()
        miner.start()
        self.assertTrue(wait_until(lambda: miner.hashrate > 0))
        # Mata el proceso de XMRig; el motor debe relanzarlo solo.
        miner._proc.process.kill()
        self.assertTrue(wait_until(lambda: miner._proc and miner._proc.is_alive()
                                   and miner.hashrate > 0, timeout=20),
                        "el motor no reinició XMRig")

    def test_gpu_opencl_activa(self):
        miner = self.make_miner(usar_gpu=True, gpu_plataforma="NVIDIA")
        miner.start()
        self.assertTrue(wait_until(lambda: miner.status()["gpu"]["funcionando"], timeout=20),
                        "la GPU (OpenCL) no se reportó como funcionando")
        st = miner.status()
        self.assertTrue(st["gpu"]["activada"])
        self.assertGreater(st["gpu"]["hashrate"], 0)
        self.assertIn("prueba", st["gpu"]["nombre"].lower())

    def test_sin_direccion_no_arranca(self):
        miner = self.make_miner(address="")
        with self.assertRaises(MinerError):
            miner.start()
        self.assertFalse(miner.running)


if __name__ == "__main__":
    unittest.main()
