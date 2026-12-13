package com.minerobtc.android.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.minerobtc.android.core.Address
import com.minerobtc.android.core.AdaptiveController
import com.minerobtc.android.core.DeviceStatus
import com.minerobtc.android.core.EngineSnapshot
import com.minerobtc.android.core.EventKind
import com.minerobtc.android.core.MinerException
import com.minerobtc.android.core.MinerLog
import com.minerobtc.android.core.MiningEngine
import com.minerobtc.android.core.Protection
import com.minerobtc.android.core.Settings
import com.minerobtc.android.core.SettingsStore
import com.minerobtc.android.core.Stats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executors

/** Todo lo que la interfaz necesita mostrar, en un solo objeto inmutable. */
data class AppState(
    val settings: Settings,
    val engine: EngineSnapshot,
    val device: DeviceStatus,
    val startError: String?,
    val batteryOptimizationIgnored: Boolean,
)

/**
 * Punto central de la app: guarda la configuración, maneja el motor de minería y
 * aplica las protecciones del teléfono. La interfaz y el servicio solo hablan con él.
 */
object MinerController {
    private const val TAG = "Control"
    private lateinit var appContext: Context
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var engine: MiningEngine
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Arrancar y detener el motor puede tardar unos segundos: nunca en el hilo principal. */
    private val engineDispatcher = Executors.newSingleThreadExecutor { r ->
        Thread(r, "control-motor").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    private val protection = Protection()
    private val adaptive = AdaptiveController()
    @Volatile private var adaptiveWasOn = true
    @Volatile private var device = DeviceStatus()
    @Volatile private var startError: String? = null
    private lateinit var mutableState: MutableStateFlow<AppState>
    val state: StateFlow<AppState> get() = mutableState.asStateFlow()

    @Volatile private var initialized = false

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        appContext = context.applicationContext
        val dir = appContext.filesDir
        settingsStore = SettingsStore(File(dir, "config.json"))
        engine = MiningEngine(
            Stats(File(dir, "estadisticas.json")),
            workerSetup = {
                // Prioridad de fondo: el teléfono sigue fluido y Android usa núcleos más frescos.
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            },
        )
        // Sincroniza la intensidad en vivo con la que el usuario tenga guardada.
        engine.applySettings(settingsStore.current)
        device = DeviceMonitor.read(appContext)
        mutableState = MutableStateFlow(buildState())
        initialized = true
        scope.launch { refreshLoop() }
    }

    private fun buildState() = AppState(
        settings = settingsStore.current,
        engine = engine.snapshot(),
        device = device,
        startError = startError,
        batteryOptimizationIgnored = try {
            DeviceMonitor.isIgnoringBatteryOptimizations(appContext)
        } catch (_: Exception) {
            false
        },
    )

    private suspend fun refreshLoop() {
        var tick = 0L
        while (true) {
            try {
                val watched = mutableState.subscriptionCount.value > 0
                if (engine.running && tick % 3 == 0L) checkProtection()
                if (watched || engine.running) {
                    if (!engine.running && tick % 5 == 0L) device = DeviceMonitor.read(appContext)
                    mutableState.value = buildState()
                }
            } catch (e: Exception) {
                MinerLog.e(TAG, "Error actualizando el estado", e)
            }
            tick++
            delay(1_000)
        }
    }

    /** Lee la batería y decide si hay que pausar. Se llama también ante eventos del sistema. */
    fun checkProtection() {
        if (!initialized) return
        device = DeviceMonitor.read(appContext)
        val settings = settingsStore.current
        engine.setAutoPause(protection.evaluate(settings, device))
        applyAdaptive(settings)
    }

    /**
     * Optimización automática: mientras se mina, ajusta la intensidad para la mayor
     * velocidad sostenida sin recalentar. No cambia la configuración guardada ni toca
     * las pausas de protección; solo elige la intensidad de trabajo.
     */
    private fun applyAdaptive(settings: Settings) {
        if (!settings.adaptiveEnabled) {
            if (adaptiveWasOn) { // al apagarla, vuelve a la intensidad manual y olvida lo aprendido
                adaptive.reset()
                engine.applySettings(settings)
                adaptiveWasOn = false
            }
            return
        }
        adaptiveWasOn = true
        if (!engine.running || engine.paused) return
        val recommended = adaptive.recommend(
            ceilingPercent = settings.intensity,
            maxBatteryTempC = settings.maxBatteryTemp,
            tempC = device.batteryTempC,
            thermalStatus = device.thermalStatus,
        )
        engine.setLiveIntensity(recommended / 100.0)
    }

    fun refreshNow() {
        if (!initialized) return
        device = DeviceMonitor.read(appContext)
        mutableState.value = buildState()
    }

    // ================================================================== acciones del usuario

    /** Pide empezar a minar. Lanza [MinerException] si falta una dirección válida. */
    fun startMining(context: Context) {
        if (!Address.validate(settingsStore.current.address).valid) {
            throw MinerException("Antes de empezar, escribe una dirección de Bitcoin válida en Ajustes.")
        }
        settingsStore.update { it.copy(miningEnabled = true) }
        startError = null
        ContextCompat.startForegroundService(context, MiningService.intent(context, MiningService.ACTION_START))
        refreshNow()
    }

    fun stopMining(context: Context) {
        settingsStore.update { it.copy(miningEnabled = false) }
        context.stopService(Intent(context, MiningService::class.java))
        stopEngine("Minería detenida")
    }

    fun setManualPause(pause: Boolean) {
        engine.setManualPause(pause)
        refreshNow()
    }

    /** Guarda cambios de configuración y los aplica al motor. Lanza SettingsException si no son válidos. */
    fun updateSettings(transform: (Settings) -> Settings): Settings {
        val updated = settingsStore.update(transform)
        scope.launch(engineDispatcher) {
            try {
                engine.applySettings(updated)
            } catch (e: Exception) {
                startError = e.message
            }
            if (engine.running) checkProtection()
            refreshNow()
        }
        refreshNow()
        return updated
    }

    fun resetStatistics() {
        engine.stats.resetTotals()
        engine.stats.save()
        engine.stats.addEvent("Estadísticas reiniciadas", EventKind.INFO)
        refreshNow()
    }

    // ================================================================== usado por el servicio

    internal fun startEngine(onFailure: () -> Unit) {
        scope.launch(engineDispatcher) {
            try {
                adaptive.reset() // empieza a aprender de cero en cada sesión de minería
                checkProtection()
                engine.start(settingsStore.current)
                checkProtection()
            } catch (e: Exception) {
                startError = e.message ?: "No se pudo iniciar la minería"
                MinerLog.e(TAG, "No se pudo iniciar la minería", e)
                settingsStore.update { it.copy(miningEnabled = false) }
                onFailure()
            }
            refreshNow()
        }
    }

    internal fun stopEngine(reason: String) {
        scope.launch(engineDispatcher) {
            engine.stop(reason)
            engine.setAutoPause(null)
            refreshNow()
        }
    }
}
