package com.minerobtc.android.core

import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.ArrayDeque

data class ShareRecord(
    val timeMillis: Long,
    val accepted: Boolean,
    val difficulty: Double,
    val reason: String,
    val latencyMs: Double?,
)

enum class EventKind { OK, INFO, WARN, ERROR }

data class EventRecord(val timeMillis: Long, val text: String, val kind: EventKind)

data class SessionStats(
    val startedAt: Long? = null,
    val hashes: Long = 0,
    val accepted: Long = 0,
    val rejected: Long = 0,
    val stale: Long = 0,
    val bestDifficulty: Double = 0.0,
    val secondsMining: Double = 0.0,
    val lastAcceptedAt: Long? = null,
    val lastRejectReason: String = "",
)

data class TotalStats(
    val hashes: Double = 0.0,
    val accepted: Long = 0,
    val rejected: Long = 0,
    val stale: Long = 0,
    val bestDifficulty: Double = 0.0,
    val blocksFound: Long = 0,
    val secondsMining: Double = 0.0,
    val firstRun: Long = System.currentTimeMillis(),
)

data class StatsSnapshot(
    val session: SessionStats,
    val totals: TotalStats,
    val recentShares: List<ShareRecord>,
    val events: List<EventRecord>,
)

/** Estadísticas de minería: sesión actual y totales históricos guardados en disco. */
class Stats(private val file: File?) {
    private val lock = Any()
    private var session = SessionStats()
    private var totals = TotalStats()
    private val recentShares = ArrayDeque<ShareRecord>()
    private val events = ArrayDeque<EventRecord>()

    init {
        load()
    }

    private fun load() {
        val f = file ?: return
        if (!f.exists()) return
        try {
            val data = JSONObject(f.readText(Charsets.UTF_8))
            fun num(key: String) = data.optDouble(key, 0.0).takeIf { it.isFinite() && it >= 0 } ?: 0.0
            totals = TotalStats(
                hashes = num("hashes_totales"),
                accepted = num("acciones_aceptadas").toLong(),
                rejected = num("acciones_rechazadas").toLong(),
                stale = num("acciones_obsoletas").toLong(),
                bestDifficulty = num("mejor_dificultad"),
                blocksFound = num("bloques_encontrados").toLong(),
                secondsMining = num("segundos_minando"),
                firstRun = data.optLong("primera_ejecucion", System.currentTimeMillis()),
            )
        } catch (e: Exception) {
            MinerLog.w("Stats", "No se pudieron leer las estadísticas guardadas", e)
        }
    }

    fun startSession() = synchronized(lock) { session = SessionStats(startedAt = System.currentTimeMillis()) }

    fun addHashes(count: Long, secondsMining: Double) = synchronized(lock) {
        session = session.copy(hashes = session.hashes + count, secondsMining = session.secondsMining + secondsMining)
        totals = totals.copy(hashes = totals.hashes + count, secondsMining = totals.secondsMining + secondsMining)
    }

    /** Registra la mejor dificultad. Devuelve true si es un récord histórico. */
    fun recordBest(difficulty: Double): Boolean = synchronized(lock) {
        if (difficulty > session.bestDifficulty) session = session.copy(bestDifficulty = difficulty)
        if (difficulty > totals.bestDifficulty) {
            totals = totals.copy(bestDifficulty = difficulty)
            true
        } else {
            false
        }
    }

    fun recordShare(accepted: Boolean, difficulty: Double, reason: String = "", latencyMs: Double? = null) =
        synchronized(lock) {
            val now = System.currentTimeMillis()
            if (accepted) {
                session = session.copy(accepted = session.accepted + 1, lastAcceptedAt = now)
                totals = totals.copy(accepted = totals.accepted + 1)
            } else {
                session = session.copy(rejected = session.rejected + 1, lastRejectReason = reason)
                totals = totals.copy(rejected = totals.rejected + 1)
            }
            recentShares.addFirst(ShareRecord(now, accepted, difficulty, reason, latencyMs))
            while (recentShares.size > 50) recentShares.removeLast()
        }

    fun recordStale() = synchronized(lock) {
        session = session.copy(stale = session.stale + 1)
        totals = totals.copy(stale = totals.stale + 1)
    }

    fun recordBlock() = synchronized(lock) { totals = totals.copy(blocksFound = totals.blocksFound + 1) }

    fun addEvent(text: String, kind: EventKind = EventKind.INFO) = synchronized(lock) {
        events.addFirst(EventRecord(System.currentTimeMillis(), text, kind))
        while (events.size > 30) events.removeLast()
    }

    fun snapshot(): StatsSnapshot = synchronized(lock) {
        StatsSnapshot(session, totals, recentShares.take(15), events.toList())
    }

    fun resetTotals() = synchronized(lock) {
        totals = TotalStats()
        recentShares.clear()
    }

    fun save() {
        val f = file ?: return
        val t = synchronized(lock) { totals }
        val json = JSONObject()
            .put("hashes_totales", t.hashes)
            .put("acciones_aceptadas", t.accepted)
            .put("acciones_rechazadas", t.rejected)
            .put("acciones_obsoletas", t.stale)
            .put("mejor_dificultad", t.bestDifficulty)
            .put("bloques_encontrados", t.blocksFound)
            .put("segundos_minando", t.secondsMining)
            .put("primera_ejecucion", t.firstRun)
        try {
            writeAtomic(f, json.toString(2))
        } catch (e: IOException) {
            MinerLog.w("Stats", "No se pudieron guardar las estadísticas", e)
        }
    }
}
