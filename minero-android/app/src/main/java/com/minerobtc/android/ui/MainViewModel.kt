package com.minerobtc.android.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.minerobtc.android.core.Benchmark
import com.minerobtc.android.core.NetworkData
import com.minerobtc.android.core.Settings
import com.minerobtc.android.service.AppState
import com.minerobtc.android.service.MinerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CalculatorState(
    val network: NetworkData? = null,
    val loading: Boolean = false,
    val benchmarking: Boolean = false,
    /** Velocidad medida con "Medir ahora" (H/s). */
    val benchmarkRate: Double? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val state: StateFlow<AppState> = MinerController.state

    private val calculatorFlow = MutableStateFlow(CalculatorState())
    val calculator: StateFlow<CalculatorState> = calculatorFlow.asStateFlow()

    /** Mensaje breve para mostrar al usuario (se consume al mostrarlo). */
    private val messageFlow = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = messageFlow.asStateFlow()

    fun consumeMessage() {
        messageFlow.value = null
    }

    fun startMining() {
        try {
            MinerController.startMining(getApplication())
        } catch (e: Exception) {
            messageFlow.value = e.message
        }
    }

    fun stopMining() = MinerController.stopMining(getApplication())

    fun setPaused(paused: Boolean) = MinerController.setManualPause(paused)

    /** Aplica cambios. Devuelve el mensaje de error si no son válidos (y no guarda nada). */
    fun update(transform: (Settings) -> Settings): String? = try {
        MinerController.updateSettings(transform)
        null
    } catch (e: Exception) {
        e.message ?: "No se pudo guardar"
    }

    fun resetStatistics() {
        MinerController.resetStatistics()
        messageFlow.value = "Estadísticas reiniciadas"
    }

    fun refresh() = MinerController.refreshNow()

    fun loadNetwork(force: Boolean = false) {
        if (calculatorFlow.value.loading) return
        calculatorFlow.update { it.copy(loading = true) }
        viewModelScope.launch {
            val data = withContext(Dispatchers.IO) { com.minerobtc.android.core.Profitability.networkData(force) }
            calculatorFlow.update { it.copy(network = data, loading = false) }
        }
    }

    fun runBenchmark(threads: Int) {
        if (calculatorFlow.value.benchmarking) return
        calculatorFlow.update { it.copy(benchmarking = true) }
        viewModelScope.launch {
            val rate = withContext(Dispatchers.Default) {
                Benchmark.run(threads, 5.0) {
                    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
                }
            }
            calculatorFlow.update { it.copy(benchmarking = false, benchmarkRate = rate) }
        }
    }
}
