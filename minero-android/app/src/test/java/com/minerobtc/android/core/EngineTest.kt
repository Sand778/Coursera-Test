package com.minerobtc.android.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas de extremo a extremo contra un pool simulado en esta misma máquina. */
class EngineTest {
    private val pools = ArrayList<MockPool>()
    private var engine: MiningEngine? = null
    private val fastTiming = StratumClient.Timing(maxBackoffMs = 2_000, authRetryMs = 2_000)

    @After
    fun tearDown() {
        engine?.shutdown()
        pools.forEach { it.shutdown() }
    }

    private fun pool(difficulty: Double = 0.0005, authorize: Boolean = true, nbits: String = "1d00ffff") =
        MockPool(difficulty, authorize, nbits).also { it.start(); pools += it }

    private fun settings(urls: List<String>, threads: Int = 2, intensity: Int = 100) = Settings(
        address = TEST_ADDRESS,
        workerName = "prueba",
        pools = urls.mapIndexed { i, url -> PoolSettings("simulado-$i", url) },
        threads = threads,
        intensity = intensity,
    )

    private fun engine(): MiningEngine = MiningEngine(Stats(null), stratumTiming = fastTiming).also { engine = it }

    @Test
    fun sharesAreAcceptedByAnIndependentValidator() {
        val pool = pool()
        val miner = engine()
        miner.start(settings(listOf(pool.url)))
        assertTrue("el pool no recibió acciones válidas", waitUntil { pool.accepted >= 5 })
        assertEquals(pool.rejectReasons.toString(), 0, pool.rejected)
        assertEquals("$TEST_ADDRESS.prueba", pool.authorizedUsers[0])
        assertNotNull(pool.suggested)
        assertTrue(waitUntil { miner.stats.snapshot().session.accepted >= 5 })
        assertTrue(waitUntil { miner.snapshot().hashrate > 0 })
        val snapshot = miner.snapshot()
        assertEquals(MinerState.MINING, snapshot.state)
        assertEquals(PoolState.CONNECTED, snapshot.pool.state)
        assertEquals(2, snapshot.activeThreads)
        assertTrue(snapshot.stats.session.bestDifficulty > 0.0005)
        assertTrue(snapshot.stats.recentShares.all { it.accepted })
    }

    @Test
    fun newJobAndReconnect() {
        val pool = pool()
        val miner = engine()
        miner.start(settings(listOf(pool.url)))
        assertTrue(waitUntil { pool.accepted >= 2 })

        // Trabajo nuevo con clean_jobs: los hilos deben cambiar de inmediato.
        pool.notify(MockJob("nuevo"), clean = true)
        assertTrue(waitUntil { "nuevo" in pool.submittedJobs })

        // El pool corta la conexión: el minero debe reconectar solo.
        pool.dropConnection()
        assertTrue(waitUntil(30_000) { pool.connections >= 2 })
        val before = pool.accepted
        assertTrue(waitUntil { pool.accepted > before + 2 })
        assertEquals(pool.rejectReasons.toString(), 0, pool.rejected)
    }

    @Test
    fun failoverToBackupPool() {
        val backup = pool(difficulty = 0.001)
        val miner = engine()
        miner.start(settings(listOf("stratum+tcp://127.0.0.1:1", backup.url), threads = 1))
        assertTrue(waitUntil(60_000) { backup.accepted >= 1 })
        assertEquals("simulado-1", miner.snapshot().pool.name)
    }

    @Test
    fun blockDetection() {
        // nbits muy fácil: cualquier acción también es un "bloque".
        val pool = pool(difficulty = 0.001, nbits = "2100ffff")
        val miner = engine()
        miner.start(settings(listOf(pool.url), threads = 1))
        assertTrue(waitUntil { miner.stats.snapshot().totals.blocksFound >= 1 })
        assertTrue(waitUntil { pool.blocks >= 1 })
    }

    @Test
    fun manualAndAutomaticPause() {
        val pool = pool()
        val miner = engine()
        miner.start(settings(listOf(pool.url), threads = 1))
        assertTrue(waitUntil { pool.accepted >= 1 })

        miner.setManualPause(true)
        Thread.sleep(1_500)
        val pausedCount = pool.accepted
        Thread.sleep(2_500)
        assertTrue(pool.accepted - pausedCount <= 1)
        assertEquals(MinerState.PAUSED, miner.snapshot().state)
        assertTrue(waitUntil { miner.snapshot().hashrate == 0.0 })
        miner.setManualPause(false)
        assertTrue(waitUntil { pool.accepted > pausedCount + 1 })

        miner.setAutoPause("Batería caliente")
        assertEquals("Batería caliente", miner.snapshot().reason)
        Thread.sleep(1_000)
        val autoCount = pool.accepted
        Thread.sleep(2_000)
        assertTrue(pool.accepted - autoCount <= 1)
        miner.setAutoPause(null)
        assertTrue(waitUntil { pool.accepted > autoCount + 1 })
        assertEquals(MinerState.MINING, miner.snapshot().state)
    }

    @Test
    fun rejectedAuthorizationIsReported() {
        val pool = pool(authorize = false)
        val miner = engine()
        miner.start(settings(listOf(pool.url), threads = 1))
        assertTrue(waitUntil(15_000) { miner.snapshot().state == MinerState.ERROR })
        assertTrue(miner.snapshot().reason.lowercase().contains("rechaz"))
    }

    @Test
    fun crashedWorkerIsRestarted() {
        val pool = pool()
        val miner = engine()
        miner.start(settings(listOf(pool.url), threads = 2))
        assertTrue(waitUntil { pool.accepted >= 1 })
        miner.crashWorkerForTest = 0
        assertTrue(waitUntil { miner.crashWorkerForTest == -1 })
        assertTrue(waitUntil(15_000) { miner.snapshot().activeThreads == 2 })
        val before = pool.accepted
        assertTrue(waitUntil { pool.accepted > before + 2 })
        assertEquals(pool.rejectReasons.toString(), 0, pool.rejected)
    }

    @Test
    fun stopEndsEverything() {
        val pool = pool()
        val miner = engine()
        miner.start(settings(listOf(pool.url), threads = 2))
        assertTrue(waitUntil { pool.accepted >= 1 })
        miner.stop()
        val snapshot = miner.snapshot()
        assertEquals(MinerState.STOPPED, snapshot.state)
        assertFalse(snapshot.running)
        assertEquals(0, snapshot.activeThreads)
        val after = pool.accepted
        Thread.sleep(1_500)
        assertTrue(pool.accepted - after <= 1)
        assertTrue(Thread.getAllStackTraces().keys.none { it.name.startsWith("MineroBTC-hilo") && it.isAlive })
    }

    @Test
    fun invalidAddressIsRefused() {
        val miner = engine()
        val error = runCatching { miner.start(Settings(address = "1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNb")) }.exceptionOrNull()
        assertTrue(error is MinerException)
        assertFalse(miner.running)
    }

    @Test
    fun benchmarkMeasuresSpeed() {
        val rate = Benchmark.run(threads = 1, seconds = 0.5)
        assertTrue("velocidad: $rate", rate > 10_000)
    }
}
