"""Pruebas de punta a punta: el minero real contra un pool Stratum simulado."""

import os
import shutil
import tempfile
import time
import unittest

from minero.configuracion import ConfigStore
from minero.estadisticas import Stats
from minero.motor import Miner, coinbase_height
from tests.pool_simulado import MockPool

ADDRESS = "bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq"


def wait_until(predicate, timeout=40.0, step=0.2):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if predicate():
            return True
        time.sleep(step)
    return False


class MiningTestCase(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp(prefix="minero-test-")
        os.environ["MINERO_DATA_DIR"] = self.tmp
        self.pools = []
        self.miner = None

    def tearDown(self):
        if self.miner:
            self.miner.shutdown()
        for pool in self.pools:
            pool.stop()
        shutil.rmtree(self.tmp, ignore_errors=True)
        os.environ.pop("MINERO_DATA_DIR", None)

    def make_pool(self, **kwargs) -> MockPool:
        pool = MockPool(**kwargs)
        pool.start()
        self.pools.append(pool)
        return pool

    def make_miner(self, pool_urls, threads=2, intensity=100, gpu=False) -> Miner:
        store = ConfigStore()
        store.update({
            "direccion": ADDRESS,
            "nombre_equipo": "prueba",
            "pools": [{"nombre": f"simulado-{i}", "url": url} for i, url in enumerate(pool_urls)],
            "hilos": threads,
            "intensidad": intensity,
            "gpu": gpu,
            "gpu_lote_log2": 18,  # lote pequeño para que las pruebas sean rápidas
            "evitar_suspension": False,
            "pausar_con_bateria": False,
            "temperatura_maxima": 0,
        })
        self.miner = Miner(store, Stats(store.path.with_name("estadisticas.json")))
        return self.miner


class TestEndToEnd(MiningTestCase):
    def test_shares_are_accepted(self):
        pool = self.make_pool(difficulty=0.0005)
        miner = self.make_miner([pool.url])
        miner.start()
        self.assertTrue(wait_until(lambda: pool.accepted >= 5), "el pool no recibió acciones válidas")
        self.assertEqual(pool.rejected, 0, pool.reject_reasons)
        self.assertEqual(pool.authorized_users[0], f"{ADDRESS}.prueba")
        self.assertIsNotNone(pool.suggested)
        self.assertTrue(wait_until(lambda: miner.stats.session["aceptadas"] >= 5))
        status = miner.status(include_history=True)
        self.assertEqual(status["estado"], "minando")
        self.assertGreater(status["hashrate"], 0)
        self.assertGreater(status["sesion"]["mejor_dificultad"], 0.0005)

    def test_new_job_and_reconnect(self):
        pool = self.make_pool(difficulty=0.0005)
        miner = self.make_miner([pool.url])
        miner.start()
        self.assertTrue(wait_until(lambda: pool.accepted >= 2))

        # Trabajo nuevo con clean_jobs: los hilos deben cambiar de inmediato.
        from tests.pool_simulado import make_job
        pool.notify(make_job("nuevo"), clean=True)
        self.assertTrue(wait_until(lambda: "nuevo" in pool.submitted_jobs))

        # El pool corta la conexión: el minero debe reconectar solo.
        pool.drop_connection()
        self.assertTrue(wait_until(lambda: pool.connections >= 2, timeout=30))
        before = pool.accepted
        self.assertTrue(wait_until(lambda: pool.accepted > before + 2))
        self.assertEqual(pool.rejected, 0, pool.reject_reasons)

    def test_failover_to_backup_pool(self):
        backup = self.make_pool(difficulty=0.001)
        miner = self.make_miner(["stratum+tcp://127.0.0.1:1", backup.url], threads=1)
        miner.start()
        # El principal no existe: tras 3 fallos pasa al de respaldo (con esperas de 2, 4 s…).
        self.assertTrue(wait_until(lambda: backup.accepted >= 1, timeout=60))

    def test_block_detection(self):
        # nbits muy fácil: cualquier acción también es un "bloque".
        pool = self.make_pool(difficulty=0.001, nbits="2100ffff")
        miner = self.make_miner([pool.url], threads=1)
        miner.start()
        self.assertTrue(wait_until(lambda: miner.stats.totals["bloques_encontrados"] >= 1))
        self.assertTrue(wait_until(lambda: pool.blocks >= 1))

    def test_pause_and_resume(self):
        pool = self.make_pool(difficulty=0.0005)
        miner = self.make_miner([pool.url], threads=1)
        miner.start()
        self.assertTrue(wait_until(lambda: pool.accepted >= 1))
        miner.pause()
        time.sleep(1.5)
        paused_count = pool.accepted
        time.sleep(2.5)
        self.assertLessEqual(pool.accepted - paused_count, 1)
        self.assertEqual(miner.status()["estado"], "pausa")
        miner.resume()
        self.assertTrue(wait_until(lambda: pool.accepted > paused_count + 1))

    def test_rejected_authorization_is_reported(self):
        pool = self.make_pool(authorize=False)
        miner = self.make_miner([pool.url], threads=1)
        miner.start()
        self.assertTrue(wait_until(lambda: miner.status()["estado"] == "error", timeout=15))
        self.assertIn("rechaz", miner.status()["motivo"].lower())

    def test_worker_crash_is_recovered(self):
        pool = self.make_pool(difficulty=0.0005)
        miner = self.make_miner([pool.url], threads=2)
        miner.start()
        self.assertTrue(wait_until(lambda: pool.accepted >= 1))
        miner._workers[0].process.terminate()
        self.assertTrue(wait_until(lambda: miner.status()["hilos_activos"] == 2
                                   and miner._workers[0].process.is_alive(), timeout=15))
        before = pool.accepted
        self.assertTrue(wait_until(lambda: pool.accepted > before + 2))
        self.assertEqual(pool.rejected, 0, pool.reject_reasons)


from minero import gpu as gpu_module  # noqa: E402


@unittest.skipUnless(gpu_module.is_available(),
                     "no hay ningún dispositivo OpenCL para probar la GPU")
class TestGpuMining(MiningTestCase):
    """La GPU minando de verdad a través del motor, contra el pool simulado.

    Se ejecuta solo si hay un runtime OpenCL instalado (en CI suele usarse POCL,
    que ofrece un dispositivo OpenCL sobre la CPU). Verifica que las acciones de la
    GPU pasan la verificación independiente del pool: si el orden de bytes del
    kernel fuese incorrecto, el pool las rechazaría.
    """

    def test_gpu_shares_are_accepted(self):
        pool = self.make_pool(difficulty=0.0005)
        miner = self.make_miner([pool.url], threads=1, gpu=True)
        miner.start()
        # El proceso de la GPU debe arrancar y anunciarse como funcionando.
        self.assertTrue(wait_until(lambda: miner.status()["gpu"]["funcionando"], timeout=30),
                        "el proceso de la GPU no arrancó")
        # Y el pool debe aceptar acciones válidas, sin rechazos por orden de bytes.
        self.assertTrue(wait_until(lambda: pool.accepted >= 3, timeout=90),
                        "el pool no recibió acciones válidas de la GPU")
        self.assertEqual(pool.rejected, 0, pool.reject_reasons)
        status = miner.status()
        self.assertTrue(status["gpu"]["activada"])
        self.assertGreater(status["sesion"]["mejor_dificultad"], 0.0005)

    def test_gpu_survives_disabled_when_no_device_pref(self):
        # Con un índice de dispositivo inexistente, elige igualmente uno válido.
        pool = self.make_pool(difficulty=0.0005)
        store = ConfigStore()
        store.update({"direccion": ADDRESS, "nombre_equipo": "prueba",
                      "pools": [{"nombre": "sim", "url": pool.url}], "hilos": 1,
                      "gpu": True, "gpu_dispositivo": 99, "gpu_lote_log2": 18,
                      "evitar_suspension": False, "pausar_con_bateria": False,
                      "temperatura_maxima": 0})
        self.miner = Miner(store, Stats(store.path.with_name("estadisticas.json")))
        self.miner.start()
        self.assertTrue(wait_until(lambda: pool.accepted >= 1, timeout=90))
        self.assertEqual(pool.rejected, 0, pool.reject_reasons)


class TestHelpers(unittest.TestCase):
    def test_coinbase_height(self):
        # coinbase con altura 840000 codificada según BIP-34 (03 40d10c).
        coinb1 = "01000000" + "01" + "00" * 32 + "ffffffff" + "2f" + "0340d10c" + "aabb"
        self.assertEqual(coinbase_height(coinb1), 840000)
        self.assertIsNone(coinbase_height("00"))
        # El génesis es anterior a BIP-34: su coinbase no contiene una altura válida.
        from tests.pool_simulado import GENESIS_COINBASE
        self.assertIsNone(coinbase_height(GENESIS_COINBASE[:120]))


if __name__ == "__main__":
    unittest.main()
