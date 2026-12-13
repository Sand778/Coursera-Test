package com.minerobtc.android.ui

import com.minerobtc.android.core.DeviceStatus
import com.minerobtc.android.core.EngineSnapshot
import com.minerobtc.android.core.EventKind
import com.minerobtc.android.core.EventRecord
import com.minerobtc.android.core.HistoryPoint
import com.minerobtc.android.core.MinerState
import com.minerobtc.android.core.NetworkData
import com.minerobtc.android.core.PoolInfo
import com.minerobtc.android.core.PoolState
import com.minerobtc.android.core.SessionStats
import com.minerobtc.android.core.Settings
import com.minerobtc.android.core.ShareRecord
import com.minerobtc.android.core.StatsSnapshot
import com.minerobtc.android.core.TotalStats
import com.minerobtc.android.service.AppState
import kotlin.math.sin

/** Datos de ejemplo para capturas y pruebas de interfaz (no salen de las pruebas). */
object FakeData {
    const val ADDRESS = "bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq"
    private val now = System.currentTimeMillis()

    val settings = Settings(address = ADDRESS, workerName = "mi-telefono", threads = 4, intensity = 50, onboardingDone = true)

    private val history = (0 until 720).map { i ->
        val t = now - (720 - i) * 5_000L
        val rate = when {
            i < 20 -> 0.0
            i in 300..340 -> 0.0 // pausa por temperatura
            else -> 412_000.0 + 38_000 * sin(i / 23.0) + (i * 7919 % 17) * 1_500
        }
        HistoryPoint(t, rate)
    }.filterIndexed { i, p -> !(i in 301..339) || p.hashrate > 0 }

    private val events = listOf(
        EventRecord(now - 60_000, "Conectado a Public Pool (solo, 0 % comisión)", EventKind.OK),
        EventRecord(now - 1_400_000, "Minería reanudada automáticamente", EventKind.OK),
        EventRecord(now - 1_600_000, "Pausa automática: Batería caliente (40,2 °C; límite 40 °C)", EventKind.WARN),
        EventRecord(now - 3_500_000, "Minería iniciada", EventKind.OK),
    )

    val mining = AppState(
        settings = settings,
        engine = EngineSnapshot(
            state = MinerState.MINING,
            reason = "Public Pool (solo, 0 % comisión)",
            running = true,
            manualPause = false,
            autoPauseReason = null,
            hashrate = 418_350.0,
            peakHashrate = 472_000.0,
            activeThreads = 4,
            threads = 4,
            intensity = 46,
            adaptiveActive = true,
            sessionStart = now - 3_500_000,
            pool = PoolInfo(PoolState.CONNECTED, "Public Pool (solo, 0 % comisión)", "Public Pool (solo, 0 % comisión)",
                "stratum+tcp://public-pool.io:21496", 0.0015, now - 3_400_000, 84.0, now - 20_000),
            networkDifficulty = 1.4826e14,
            blockHeight = 927_431,
            stats = StatsSnapshot(
                SessionStats(now - 3_500_000, 1_312_000_000, 214, 1, 0, 0.0871, 3_180.0, now - 9_000, "Stale share"),
                TotalStats(9.4e9, 1_536, 7, 3, 0.4213, 0, 26_400.0, now - 9 * 86_400_000L),
                listOf(ShareRecord(now - 9_000, true, 0.0021, "", 91.0)),
                events,
            ),
            history = history,
        ),
        device = DeviceStatus(charging = true, batteryLevel = 86, batteryTempC = 36.4, powerSave = false, thermalStatus = 1),
        startError = null,
        batteryOptimizationIgnored = false,
    )

    val paused = mining.copy(
        engine = mining.engine.copy(state = MinerState.PAUSED, reason = "Esperando a que conectes el cargador",
            autoPauseReason = "Esperando a que conectes el cargador", hashrate = 0.0),
        device = mining.device.copy(charging = false, batteryLevel = 64, batteryTempC = 31.0, thermalStatus = 0),
        batteryOptimizationIgnored = true,
    )

    val stopped = AppState(
        settings = settings,
        engine = EngineSnapshot(MinerState.STOPPED, "", false, false, null, 0.0, 0.0, 0, 4, 50, null, PoolInfo(),
            null, null, StatsSnapshot(SessionStats(), TotalStats(), emptyList(), emptyList()), emptyList()),
        device = DeviceStatus(charging = false, batteryLevel = 72, batteryTempC = 29.5, thermalStatus = 0),
        startError = null,
        batteryOptimizationIgnored = false,
    )

    val firstRun = stopped.copy(settings = Settings(threads = 4))

    val network = NetworkData(1.4826e14, 1.06e21, 927_431, 0.024, 101_250.0, 93_400.0, "mempool.space", false, now - 120_000)
}

/** Acciones que solo registran lo que se pidió. */
class RecordingActions : MinerActions {
    val calls = ArrayList<String>()
    var settings = FakeData.settings
    override fun start() { calls += "start" }
    override fun stop() { calls += "stop" }
    override fun setPaused(paused: Boolean) { calls += "pause:$paused" }
    override fun update(transform: (Settings) -> Settings): String? {
        settings = transform(settings)
        calls += "update"
        return null
    }
    override fun resetStatistics() { calls += "reset" }
    override fun requestUnrestrictedBattery() { calls += "battery" }
    override fun openAppSettings() { calls += "appSettings" }
    override fun loadNetwork(force: Boolean) { calls += "network" }
    override fun runBenchmark(threads: Int) { calls += "benchmark:$threads" }
}
