package com.minerobtc.android.core

import java.util.ArrayDeque

enum class LogLevel { DEBUG, INFO, WARN, ERROR }

data class LogLine(val timeMillis: Long, val level: LogLevel, val tag: String, val message: String)

/**
 * Registro del programa. Guarda las últimas líneas en memoria (para la pantalla
 * "Registro" de la app) y las reenvía a un destino configurable (Logcat en Android).
 */
object MinerLog {
    private const val MAX_LINES = 300
    private val lines = ArrayDeque<LogLine>()

    @Volatile
    var sink: (LogLevel, String, String, Throwable?) -> Unit = { level, tag, message, error ->
        if (level >= LogLevel.INFO) {
            System.err.println("[$level] $tag: $message")
            error?.printStackTrace()
        }
    }

    fun d(tag: String, message: String) = log(LogLevel.DEBUG, tag, message, null)
    fun i(tag: String, message: String) = log(LogLevel.INFO, tag, message, null)
    fun w(tag: String, message: String, error: Throwable? = null) = log(LogLevel.WARN, tag, message, error)
    fun e(tag: String, message: String, error: Throwable? = null) = log(LogLevel.ERROR, tag, message, error)

    fun recent(): List<LogLine> = synchronized(lines) { lines.toList().asReversed() }

    fun clear() = synchronized(lines) { lines.clear() }

    private fun log(level: LogLevel, tag: String, message: String, error: Throwable?) {
        if (level >= LogLevel.INFO) {
            val text = if (error != null) "$message (${error.javaClass.simpleName}: ${error.message})" else message
            synchronized(lines) {
                lines.addLast(LogLine(System.currentTimeMillis(), level, tag, text))
                while (lines.size > MAX_LINES) lines.removeFirst()
            }
        }
        try {
            sink(level, tag, message, error)
        } catch (_: Throwable) {
            // El registro nunca debe tumbar el programa.
        }
    }
}
