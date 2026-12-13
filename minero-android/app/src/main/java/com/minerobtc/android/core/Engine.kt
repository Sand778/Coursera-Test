package com.minerobtc.android.core

import java.util.ArrayDeque
import kotlin.random.Random

enum class MinerState(val label: String) {
    STOPPED("Detenido"),
    CONNECTING("Conectando"),
    MINING("Minando"),
    PAUSED("En pausa"),
    ERROR("Error"),
}

data class HistoryPoint(val timeMillis: Long, val hashrate: Double)

data class PoolInfo(
    val state: PoolState = PoolState.DISCONNECTED,
    val detail: String = "",
    val name: String = "",
    val url: String = "",
    val difficulty: Double? = null,
    val connectedSince: Long? = null,
    val latencyMs: Double? = null,
    val lastJobAt: Long? = null,
)

data class EngineSnapshot(
    val state: MinerState,
    val reason: String,
    val running: Boolean,
    val manualPause: Boolean,
    val autoPauseReason: String?,
    val hashrate: Double,
    val peakHashrate: Double,
    val activeThreads: Int,
    val threads: Int,
    val intensity: Int,
    val sessionStart: Long?,
    val pool: PoolInfo,
    val networkDifficulty: Double?,
    val blockHeight: Int?,
    val stats: StatsSnapshot,
    val history: List<HistoryPoint>,
    /** La intensidad la está ajustando sola la optimización automática. */
    val adaptiveActive: Boolean = false,
)

/** Error con un mensaje pensado para mostrarse al usuario. */
class MinerException(message: String) : Exception(message)

/**
 * Motor de minería: coordina el pool, los hilos de cálculo y las estadísticas.
 *
 *   Pool (Stratum) --trabajo--> Motor --trabajo--> Hilos (uno por núcleo elegido)
 *   Hilos --acción--> Motor (la verifica de nuevo) --mining.submit--> Pool
 *
 * Un supervisor revisa cada segundo la velocidad, guarda el historial, reinicia
 * hilos caídos y guarda las estadísticas. Las protecciones del teléfono (batería,
 * temperatura…) las decide la capa de Android y llegan con [setAutoPause].
 */
class MiningEngine(
    val stats: Stats,
    private val workerSetup: () -> Unit = {},
    private val stratumTiming: StratumClient.Timing = StratumClient.Timing(),
) : StratumListener {
    private val tag = "Motor"
    private val lock = Any()
    private val transition = Any()
    private val wake = Object()

    @Volatile var running = false; private set
    @Volatile var manualPause = false; private set
    @Volatile var autoPauseReason: String? = null; private set
    @Volatile var lastError = ""; private set
    @Volatile private var shutdownRequested = false

    /** Solo para pruebas: hace fallar el hilo con ese índice para comprobar que se recupera. */
    @Volatile internal var crashWorkerForTest = -1

    @Volatile private var settings = Settings()
    @Volatile private var client: StratumClient? = null
    @Volatile private var workers: Array<Worker> = emptyArray()
    private val jobs = LinkedHashMap<Long, PreparedJob>()
    private var seq = 0L
    @Volatile private var currentJob: PreparedJob? = null
    @Volatile private var intensity = 0.5
    @Volatile private var adaptiveLive = false
    @Volatile var networkDifficulty: Double? = null; private set
    @Volatile var blockHeight: Int? = null; private set
    @Volatile private var sessionStarted: Long? = null

    private val samples = ArrayDeque<LongArray>()
    private var lastCounterTotal = 0L
    private var retiredHashes = 0L
    @Volatile var hashrate = 0.0; private set
    @Volatile var peakHashrate = 0.0; private set
    private val historyFast = ArrayDeque<HistoryPoint>()
    private val historySlow = ArrayDeque<HistoryPoint>()
    private val slowAccumulator = ArrayList<Double>()
    private val workerRestarts = ArrayDeque<Long>()

    val paused: Boolean get() = manualPause || autoPauseReason != null

    private val monitor = Thread({ monitorLoop() }, "supervisor").apply { isDaemon = true; start() }

    // ================================================================== ciclo de vida

    fun start(newSettings: Settings) = synchronized(transition) {
        if (running) return
        if (!Address.validate(newSettings.address).valid) {
            throw MinerException("Antes de empezar, escribe una dirección de Bitcoin válida en Ajustes.")
        }
        MinerLog.i(tag, "Iniciando minería con ${newSettings.threads} hilo(s), intensidad ${newSettings.intensity} %.")
        settings = newSettings
        intensity = newSettings.intensity / 100.0
        adaptiveLive = false
        lastError = ""
        manualPause = false
        synchronized(lock) {
            jobs.clear()
            currentJob = null
            running = true
        }
        spawnWorkers(newSettings.threads)
        val newClient = StratumClient(newSettings.poolEndpoints(), this, { suggestedDifficulty() }, stratumTiming)
        client = newClient
        newClient.start()
        stats.startSession()
        sessionStarted = System.currentTimeMillis()
        stats.addEvent("Minería iniciada", EventKind.OK)
    }

    fun stop(reason: String = "Minería detenida") = synchronized(transition) {
        if (!running) return
        MinerLog.i(tag, "Deteniendo minería…")
        val oldClient: StratumClient?
        val oldWorkers: Array<Worker>
        synchronized(lock) {
            running = false
            oldClient = client
            client = null
            oldWorkers = workers
            workers = emptyArray()
            jobs.clear()
            currentJob = null
        }
        oldClient?.shutdown()
        oldWorkers.forEach { it.requestStop() }
        wakeWorkers()
        oldClient?.join(5_000)
        oldWorkers.forEach { it.join(3_000) }
        hashrate = 0.0
        adaptiveLive = false
        synchronized(samples) { samples.clear() }
        sessionStarted = null
        stats.save()
        stats.addEvent(reason, EventKind.INFO)
        MinerLog.i(tag, "$reason.")
    }

    /** Detiene todo y el supervisor. El motor no se puede volver a usar después. */
    fun shutdown() {
        stop("Programa cerrado")
        shutdownRequested = true
        monitor.interrupt()
        stats.save()
    }

    fun setManualPause(pause: Boolean) {
        if (manualPause == pause) return
        manualPause = pause
        stats.addEvent(if (pause) "Pausado manualmente" else "Reanudado", EventKind.INFO)
        wakeWorkers()
    }

    fun setAutoPause(reason: String?) {
        val previous = autoPauseReason
        if (reason == previous) return
        if (reason != null) {
            MinerLog.i(tag, "Pausa automática: $reason.")
            if (running) stats.addEvent("Pausa automática: $reason", EventKind.WARN)
        } else if (previous != null) {
            MinerLog.i(tag, "Se reanuda la minería (ya no aplica: ${previous.lowercase()}).")
            if (running) stats.addEvent("Minería reanudada automáticamente", EventKind.OK)
        }
        autoPauseReason = reason
        wakeWorkers()
    }

    /**
     * Fija la intensidad en vivo (fracción 0..1) sin tocar la configuración guardada.
     * La usa la optimización automática; se aplica al instante sin reiniciar los hilos.
     */
    fun setLiveIntensity(fraction: Double) {
        intensity = fraction.coerceIn(0.05, 1.0)
        adaptiveLive = true
    }

    /** Aplica una configuración nueva sin cerrar la app. */
    fun applySettings(newSettings: Settings) {
        val old = settings
        settings = newSettings
        // Si la optimización automática está activa manda ella; si no, manda el control manual.
        if (!newSettings.adaptiveEnabled || !running) {
            intensity = newSettings.intensity / 100.0
            adaptiveLive = false
        }
        if (!running) return
        val needsRestart = old.address != newSettings.address || old.workerName != newSettings.workerName ||
            old.pools != newSettings.pools || old.threads != newSettings.threads
        if (needsRestart) {
            MinerLog.i(tag, "La configuración cambió; reiniciando la minería para aplicarla.")
            stop("Reinicio para aplicar la configuración")
            start(newSettings)
        }
    }

    // ================================================================== hilos de cálculo

    private fun spawnWorkers(count: Int) {
        lastCounterTotal = 0
        retiredHashes = 0
        val created = Array(count) { Worker(it, count) }
        synchronized(lock) { workers = created }
        created.forEach { it.start() }
    }

    private fun checkWorkers() {
        synchronized(lock) {
            if (!running) return
            val list = workers
            for (pos in list.indices) {
                val worker = list[pos]
                if (worker.isAlive) continue
                val now = System.currentTimeMillis()
                while (workerRestarts.isNotEmpty() && now - workerRestarts.first() > 300_000) workerRestarts.removeFirst()
                if (workerRestarts.size >= 10) {
                    lastError = "Los hilos de minería fallan una y otra vez; se detuvo la minería."
                    MinerLog.e(tag, lastError)
                    Thread({ stop("Detenido por errores repetidos") }, "parada").start()
                    return
                }
                workerRestarts.addLast(now)
                MinerLog.w(tag, "El hilo ${worker.index + 1} terminó inesperadamente; reiniciándolo.")
                retiredHashes += worker.hashes
                val replacement = Worker(worker.index, worker.stride)
                list[pos] = replacement
                replacement.start()
            }
        }
    }

    private fun wakeWorkers() = synchronized(wake) { wake.notifyAll() }

    private fun waitForWork(millis: Long) {
        synchronized(wake) {
            try {
                wake.wait(millis)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }

    /** Estado de búsqueda de un trabajo concreto dentro de un hilo. */
    private class Scanner(val prepared: PreparedJob, private val index: Int, stride: Int) {
        private val size = prepared.job.extranonce2Size
        private val stride = stride.coerceAtLeast(1)
        private val space: Long = if (size >= 7) Long.MAX_VALUE else 1L shl (8 * size)
        private val slots = (space / this.stride).coerceAtLeast(1)

        // Si el extranonce2 no alcanza para separar a los hilos, se reparten los nonces.
        private val splitNonces = space < this.stride
        private val nonceStart = if (splitNonces) NONCE_SPACE / this.stride * index else 0L
        private val nonceEnd = if (splitNonces) NONCE_SPACE / this.stride * (index + 1) else NONCE_SPACE

        // Cada hilo usa extranonce2 = índice + hilos × k, así nunca repiten trabajo entre
        // sí. k empieza al azar para que un hilo reiniciado no repita acciones ya enviadas.
        private var k = Random.nextLong(slots)
        private var nonce = nonceEnd
        lateinit var hasher: HeaderHasher
        var en2Hex = ""

        private fun nextExtranonce() {
            val counter = if (splitNonces) 0L else index + stride * (k % slots)
            k++
            val en2 = Work.extranonce2Bytes(counter, size)
            en2Hex = Hex.encode(en2)
            hasher = HeaderHasher(Work.buildHeaderPrefix(prepared.job, en2))
            nonce = nonceStart
        }

        fun chunk(count: Long): LongArray {
            if (nonce >= nonceEnd) nextExtranonce()
            val start = nonce
            val end = minOf(start + count, nonceEnd)
            nonce = end
            return longArrayOf(start, end)
        }
    }

    private inner class Worker(val index: Int, val stride: Int) : Thread("MineroBTC-hilo-${index + 1}") {
        @Volatile var hashes = 0L
        @Volatile private var stopRequested = false

        init {
            isDaemon = true
            priority = MIN_PRIORITY
        }

        fun requestStop() {
            stopRequested = true
        }

        override fun run() {
            try {
                workerSetup()
            } catch (e: Throwable) {
                MinerLog.d(tag, "No se pudo bajar la prioridad del hilo: ${e.message}")
            }
            var scanner: Scanner? = null
            var chunkSize = 20_000L
            var best = -1L // sin signo: el mayor valor posible
            try {
                while (!stopRequested) {
                    val job = currentJob
                    if (job == null || paused) {
                        if (job == null) scanner = null
                        waitForWork(250)
                        continue
                    }
                    var sc = scanner
                    if (sc == null || sc.prepared !== job) {
                        sc = Scanner(job, index, stride)
                        scanner = sc
                    }
                    if (crashWorkerForTest == index) {
                        crashWorkerForTest = -1
                        throw IllegalStateException("fallo provocado por una prueba")
                    }
                    val range = sc.chunk(chunkSize)
                    val hasher = sc.hasher
                    val shareTop = job.shareTargetTop
                    val began = System.nanoTime()
                    var n = range[0]
                    val end = range[1]
                    while (n < end) {
                        val nonce = n.toInt()
                        val top = hasher.hash(nonce)
                        if (top <= shareTop || top <= (best ushr 32)) {
                            val value = (top shl 32) or (Integer.reverseBytes(hasher.out[6]).toLong() and 0xffffffffL)
                            if (java.lang.Long.compareUnsigned(value, best) < 0) {
                                best = value
                                val difficulty = if (top == 0L) {
                                    Bitcoin.hashToDifficulty(hasher.digest())
                                } else {
                                    DIFF1_TOP64 / unsignedToDouble(value)
                                }
                                onBest(difficulty)
                            }
                            if (top <= shareTop) {
                                val digest = hasher.digest()
                                if (Bitcoin.digestValue(digest) <= job.shareTarget) {
                                    onCandidate(job, sc.en2Hex, nonce, digest)
                                }
                            }
                        }
                        n++
                    }
                    hashes += end - range[0]
                    val elapsedNs = (System.nanoTime() - began).coerceAtLeast(1_000)

                    // Bloques de ~0,25 s para atender pronto trabajos nuevos y pausas.
                    val rate = (end - range[0]) * 1e9 / elapsedNs
                    chunkSize = (rate * 0.25).toLong().coerceIn(2_000, 2_000_000)

                    // Intensidad: trabaja una fracción del tiempo y descansa el resto.
                    val level = intensity.coerceIn(0.05, 1.0)
                    if (level < 0.999) {
                        val restMs = (elapsedNs * (1.0 - level) / level / 1e6).toLong()
                        if (restMs > 0) waitForWork(restMs)
                    }
                }
            } catch (e: Throwable) {
                MinerLog.e(tag, "Error en el hilo ${index + 1}", e)
            }
        }
    }

    private fun onBest(difficulty: Double) {
        if (stats.recordBest(difficulty) && difficulty >= 1) {
            MinerLog.i(tag, "Nuevo récord personal de dificultad: ${Format.difficulty(difficulty)}")
        }
    }

    // ================================================================== pool

    private fun suggestedDifficulty(): Double {
        val s = settings
        if (s.suggestedDifficulty > 0) return s.suggestedDifficulty
        val rate = (if (peakHashrate > 0) peakHashrate else s.threads * ESTIMATED_RATE_PER_THREAD) * s.intensity / 100.0
        // Una acción cada ~15 segundos para que el progreso sea visible.
        return maxOf(0.0001, rate * 15 / Bitcoin.NONCE_SPACE)
    }

    override fun onJob(job: StratumJob) {
        synchronized(lock) {
            if (!running) return
            seq += 1
            val prepared = PreparedJob(job, seq)
            val current = currentJob
            if (job.clean || (current != null && current.job.session != job.session)) jobs.clear()
            jobs[seq] = prepared
            while (jobs.size > MAX_JOBS_KEPT) jobs.remove(jobs.keys.first())
            currentJob = prepared
            networkDifficulty = Bitcoin.targetToDifficulty(prepared.networkTarget)
            Work.coinbaseHeight(job.coinb1)?.let { blockHeight = it }
        }
        wakeWorkers()
    }

    override fun onState(state: PoolState, detail: String) {
        when (state) {
            PoolState.CONNECTED -> stats.addEvent("Conectado a $detail", EventKind.OK)
            PoolState.ERROR -> stats.addEvent(detail, EventKind.ERROR)
            else -> Unit
        }
        if (state != PoolState.CONNECTED) {
            synchronized(lock) {
                // Sin conexión, el trabajo anterior ya no sirve: los hilos esperan.
                currentJob = null
                jobs.clear()
            }
        }
    }

    override fun onShareResult(context: ShareContext, accepted: Boolean, reason: String) {
        stats.recordShare(accepted, context.difficulty, reason, context.latencyMs)
        if (accepted) {
            MinerLog.i(tag, "Acción aceptada por el pool (dificultad ${Format.difficulty(context.difficulty)}).")
            if (context.isBlock) stats.addEvent("¡El pool aceptó tu bloque!", EventKind.OK)
        } else {
            MinerLog.w(tag, "Acción rechazada (dificultad ${Format.difficulty(context.difficulty)}): ${reason.ifEmpty { "sin motivo" }}")
        }
    }

    /** Una posible acción encontrada por un hilo: se verifica de forma independiente. */
    private fun onCandidate(job: PreparedJob, en2Hex: String, nonce: Int, digest: ByteArray) {
        val known: PreparedJob?
        val activeClient: StratumClient?
        synchronized(lock) {
            known = jobs[job.seq]
            activeClient = client
        }
        if (known == null || activeClient == null) {
            stats.recordStale()
            MinerLog.d(tag, "Acción de un trabajo ya caducado; se descarta.")
            return
        }
        // Nunca enviar al pool algo incorrecto: se recalcula con otra implementación.
        val header = Work.headerWithNonce(Work.buildHeaderPrefix(job.job, Hex.decode(en2Hex)), nonce)
        val check = Bitcoin.dsha256(header)
        val value = Bitcoin.digestValue(check)
        if (!check.contentEquals(digest) || value > job.shareTarget) {
            MinerLog.e(tag, "Una acción no superó la verificación interna y no se envió.")
            return
        }
        val difficulty = Bitcoin.targetToDifficulty(value)
        val isBlock = value <= job.networkTarget
        if (isBlock) {
            stats.recordBlock()
            stats.addEvent("¡BLOQUE ENCONTRADO! Enviándolo al pool…", EventKind.OK)
            MinerLog.e(tag, "¡¡BLOQUE ENCONTRADO!! hash ${Bitcoin.displayHash(check)}")
        }
        val context = ShareContext(job.seq, difficulty, Bitcoin.displayHash(check), isBlock)
        if (!activeClient.submit(job.job, en2Hex, Work.nonceToHex(nonce), context)) stats.recordStale()
    }

    // ================================================================== supervisión

    private fun monitorLoop() {
        var tick = 0L
        var last = System.nanoTime()
        while (!shutdownRequested) {
            try {
                Thread.sleep(1_000)
            } catch (_: InterruptedException) {
                if (shutdownRequested) return
            }
            val now = System.nanoTime()
            val elapsed = (now - last) / 1e9
            last = now
            tick++
            try {
                updateHashrate(now / 1_000_000, elapsed)
                if (tick % 5 == 0L) recordHistory()
                if (tick % 3 == 0L) checkWorkers()
                if (tick % 60 == 0L) stats.save()
            } catch (e: Exception) {
                MinerLog.e(tag, "Error en el supervisor", e)
            }
        }
    }

    private fun updateHashrate(nowMs: Long, elapsed: Double) {
        if (!running) {
            hashrate = 0.0
            return
        }
        val miningNow = !paused && currentJob != null
        val total = retiredHashes + workers.sumOf { it.hashes }
        val delta = (total - lastCounterTotal).coerceAtLeast(0)
        lastCounterTotal = total
        stats.addHashes(delta, if (miningNow) elapsed else 0.0)
        synchronized(samples) {
            samples.addLast(longArrayOf(nowMs, total))
            while (samples.size > 60) samples.removeFirst()
            val window = samples.filter { nowMs - it[0] <= 10_500 }
            hashrate = if (window.size >= 2 && window.last()[0] > window.first()[0]) {
                (window.last()[1] - window.first()[1]) * 1000.0 / (window.last()[0] - window.first()[0])
            } else {
                0.0
            }
        }
        if (hashrate > peakHashrate) peakHashrate = hashrate
    }

    private fun recordHistory() {
        val now = System.currentTimeMillis()
        val value = hashrate
        synchronized(historyFast) {
            historyFast.addLast(HistoryPoint(now, value))
            while (historyFast.size > 720) historyFast.removeFirst() // cada 5 s → 1 hora
            slowAccumulator.add(value)
            if (slowAccumulator.size >= 12) {
                historySlow.addLast(HistoryPoint(now, slowAccumulator.average()))
                while (historySlow.size > 1440) historySlow.removeFirst() // cada minuto → 24 horas
                slowAccumulator.clear()
            }
        }
    }

    fun historyDay(): List<HistoryPoint> = synchronized(historyFast) { historySlow.toList() }

    // ================================================================== estado

    fun snapshot(): EngineSnapshot {
        val c = client
        val job = currentJob
        val list = workers
        val poolState = c?.state ?: PoolState.DISCONNECTED
        val (state, reason) = when {
            !running -> if (lastError.isNotEmpty()) MinerState.ERROR to lastError else MinerState.STOPPED to ""
            manualPause -> MinerState.PAUSED to "Pausado manualmente"
            autoPauseReason != null -> MinerState.PAUSED to autoPauseReason!!
            poolState == PoolState.ERROR -> MinerState.ERROR to (c?.stateDetail ?: "")
            poolState != PoolState.CONNECTED ->
                MinerState.CONNECTING to (c?.stateDetail?.ifEmpty { null } ?: "Conectando con el pool")
            job == null -> MinerState.CONNECTING to "Esperando el primer trabajo del pool"
            else -> MinerState.MINING to job.job.poolName
        }
        val pool = if (c == null) {
            PoolInfo()
        } else {
            PoolInfo(
                state = poolState,
                detail = c.stateDetail,
                name = c.currentPool.name,
                url = c.currentPool.url,
                difficulty = c.difficulty,
                connectedSince = c.connectedSince,
                latencyMs = c.latencyMs,
                lastJobAt = c.lastJobAt,
            )
        }
        return EngineSnapshot(
            state = state,
            reason = reason,
            running = running,
            manualPause = manualPause,
            autoPauseReason = autoPauseReason,
            hashrate = hashrate,
            peakHashrate = peakHashrate,
            activeThreads = list.count { it.isAlive },
            threads = if (list.isNotEmpty()) list.size else settings.threads,
            intensity = if (adaptiveLive) Math.round(intensity * 100).toInt().coerceIn(1, 100) else settings.intensity,
            adaptiveActive = adaptiveLive && running,
            sessionStart = sessionStarted,
            pool = pool,
            networkDifficulty = networkDifficulty,
            blockHeight = blockHeight,
            stats = stats.snapshot(),
            history = synchronized(historyFast) { historyFast.toList() },
        )
    }

    companion object {
        const val MAX_JOBS_KEPT = 16
        const val NONCE_SPACE = 1L shl 32
        const val ESTIMATED_RATE_PER_THREAD = 300_000.0
        /** 64 bits más altos del objetivo de dificultad 1 (0x00000000FFFF0000). */
        const val DIFF1_TOP64 = 4294901760.0

        fun unsignedToDouble(value: Long): Double =
            if (value >= 0) value.toDouble() else (value ushr 1).toDouble() * 2.0 + (value and 1L)
    }
}

/** Mide la velocidad real del teléfono sin conectarse a ningún pool. */
object Benchmark {
    fun run(threads: Int, seconds: Double, setup: () -> Unit = {}): Double {
        val counts = LongArray(threads)
        val deadline = System.nanoTime() + (seconds * 1e9).toLong()
        val began = System.nanoTime()
        val list = List(threads) { index ->
            Thread {
                try {
                    setup()
                } catch (_: Throwable) {
                }
                val hasher = HeaderHasher(ByteArray(76) { (it + index).toByte() })
                var nonce = 0
                while (System.nanoTime() < deadline) {
                    for (i in 0 until 5_000) hasher.hash(nonce++)
                    counts[index] += 5_000
                }
            }.apply { isDaemon = true; start() }
        }
        list.forEach { it.join() }
        val elapsed = (System.nanoTime() - began) / 1e9
        return counts.sum() / elapsed
    }
}
