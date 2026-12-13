package com.minerobtc.android.core

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Optimización automática de la minería.
 *
 * HONESTIDAD ANTE TODO: esto **no** acelera el cálculo de hashes ni mejora la
 * probabilidad de encontrar un bloque. El SHA-256 de Bitcoin está diseñado para que no
 * exista ningún atajo: cada intento es azar puro y no hay ningún patrón que una "IA"
 * pueda aprender para acertar antes. Si eso fuera posible, Bitcoin estaría roto.
 *
 * Lo único que sí se puede optimizar es **cuánto trabaja el teléfono sin recalentarse**.
 * Si va a tope, la batería se calienta, el sistema baja la frecuencia del procesador
 * (throttling) o la minería se pausa para protegerlo, y entonces la velocidad MEDIA cae.
 * Existe un punto justo por debajo del límite de temperatura donde la velocidad sostenida
 * es la mayor posible. Ese punto depende del teléfono, de la funda, de la temperatura
 * ambiente y de si está cargando, así que no hay un número fijo bueno para todos.
 *
 * Este controlador lo encuentra solo: mide la temperatura, corrige la intensidad y
 * **aprende** la respuesta térmica de ESTE teléfono (cuántos grados sube la batería por
 * cada punto de intensidad). Es control adaptativo, como un termostato o el regulador de
 * un cargador. No sustituye a [Protection]: las pausas por calor o batería baja siguen
 * mandando; este controlador solo elige la intensidad mientras se está minando.
 *
 * El modelo que aprende es sencillo a propósito (temperatura de equilibrio ≈ ambiente +
 * sensibilidad × intensidad), porque uno complicado sería frágil y difícil de verificar.
 */
class AdaptiveController(
    private val floorPercent: Int = 10,
    /** El objetivo es mantenerse este margen por debajo del límite de pausa por calor. */
    private val targetMarginC: Double = 3.0,
) {
    private var tempEma = Double.NaN          // temperatura suavizada (°C)
    private var trendEma = 0.0                // tendencia suavizada (°C por paso)
    private var sensitivity = SENSITIVITY_INIT // °C de equilibrio por cada 1 % de intensidad
    private var current = Double.NaN          // intensidad recomendada actual (%)
    private var softCeiling = 100.0           // techo temporal tras un aviso de calor

    // Para aprender la sensibilidad: se recuerda el último cambio y se mide su efecto.
    private var pendingBaseTemp = Double.NaN
    private var pendingDelta = 0.0
    private var sinceChange = 0

    /** Olvida lo aprendido. Se llama al (re)empezar a minar o al desactivar la opción. */
    fun reset() {
        tempEma = Double.NaN
        trendEma = 0.0
        sensitivity = SENSITIVITY_INIT
        current = Double.NaN
        softCeiling = 100.0
        pendingBaseTemp = Double.NaN
        pendingDelta = 0.0
        sinceChange = 0
    }

    /** Lo aprendido hasta ahora: °C de subida por cada 1 % de intensidad. Útil para pruebas. */
    fun learnedSensitivity(): Double = sensitivity

    /** Intensidad recomendada por última vez (%), o -1 si aún no se ha calculado. */
    fun currentPercent(): Int = if (current.isNaN()) -1 else current.roundToInt()

    /**
     * Calcula la intensidad (%) que conviene aplicar ahora.
     *
     * @param ceilingPercent    tope elegido por el usuario (la intensidad nunca lo supera).
     * @param maxBatteryTempC   límite de temperatura de la batería de los ajustes.
     * @param tempC             temperatura de la batería, o null si el teléfono no la informa.
     * @param thermalStatus     aviso térmico del sistema (-1 desconocido, 0 normal … 6 apagado).
     */
    fun recommend(ceilingPercent: Int, maxBatteryTempC: Int, tempC: Double?, thermalStatus: Int): Int {
        val floor = floorPercent.toDouble()
        val ceiling = ceilingPercent.toDouble().coerceIn(floor, 100.0)
        if (current.isNaN()) current = ceiling.coerceAtMost(START_PERCENT)
        val target = maxBatteryTempC - targetMarginC

        sinceChange++
        softCeiling = (softCeiling + SOFT_RELAX).coerceAtMost(100.0) // el techo se relaja poco a poco

        // Suavizado de temperatura y tendencia (solo si hay termómetro).
        if (tempC != null) {
            val prev = if (tempEma.isNaN()) tempC else tempEma
            tempEma = if (tempEma.isNaN()) tempC else ema(tempEma, tempC, TEMP_ALPHA)
            trendEma = ema(trendEma, tempEma - prev, TREND_ALPHA)
            learnSensitivity()
        }

        val step = when {
            // Aviso de calor del sistema: la señal más fiable de throttling. Baja ya.
            thermalStatus >= Protection.THERMAL_MODERATE -> {
                softCeiling = (current - THERMAL_BACKOFF).coerceAtLeast(floor)
                -THERMAL_BACKOFF
            }
            // Sin termómetro: sube despacio hacia el techo; el aviso del sistema es la red de seguridad.
            tempC == null -> NO_TEMP_STEP
            // Con termómetro: apunta a la temperatura objetivo usando lo aprendido.
            else -> {
                val projected = tempEma + trendEma * LOOKAHEAD
                ((target - projected) / sensitivity).coerceIn(-MAX_DOWN, MAX_UP)
            }
        }

        val next = (current + step).coerceIn(floor, minOf(ceiling, softCeiling))
        val realDelta = next - current
        // Abre una observación para aprender, solo si no hay otra en curso y el cambio es real.
        if (tempC != null && pendingBaseTemp.isNaN() && abs(realDelta) >= 1.0) {
            pendingBaseTemp = tempEma
            pendingDelta = realDelta
            sinceChange = 0
        }
        current = next
        return current.roundToInt().coerceIn(floorPercent, 100)
    }

    /**
     * Aprende la sensibilidad térmica comparando el cambio de intensidad con el cambio de
     * temperatura que provocó, pero solo cuando la temperatura ya se ha estabilizado
     * (tendencia pequeña): así la medida refleja el equilibrio y no el transitorio.
     */
    private fun learnSensitivity() {
        if (pendingBaseTemp.isNaN()) return
        if (sinceChange >= OBSERVE_MAX) { // nunca se estabilizó: descarta esta observación
            pendingBaseTemp = Double.NaN
            pendingDelta = 0.0
            return
        }
        if (sinceChange < OBSERVE_MIN || abs(trendEma) > STEADY_TREND) return
        val observed = (tempEma - pendingBaseTemp) / pendingDelta
        if (observed.isFinite() && observed in OBSERVED_MIN..OBSERVED_MAX) {
            sensitivity = ema(sensitivity, observed, LEARN_ALPHA).coerceIn(SENS_MIN, SENS_MAX)
        }
        pendingBaseTemp = Double.NaN
        pendingDelta = 0.0
    }

    private fun ema(old: Double, new: Double, alpha: Double) = old + alpha * (new - old)

    companion object {
        const val START_PERCENT = 40.0
        const val SENSITIVITY_INIT = 0.12
        const val SENS_MIN = 0.03
        const val SENS_MAX = 0.8
        const val TEMP_ALPHA = 0.35
        const val TREND_ALPHA = 0.3
        const val LOOKAHEAD = 3.0
        const val MAX_UP = 5.0
        const val MAX_DOWN = 12.0
        const val THERMAL_BACKOFF = 12.0
        const val NO_TEMP_STEP = 1.5
        const val SOFT_RELAX = 1.0
        const val OBSERVE_MIN = 4
        const val OBSERVE_MAX = 30
        const val STEADY_TREND = 0.08
        const val OBSERVED_MIN = 0.02
        const val OBSERVED_MAX = 1.2
        const val LEARN_ALPHA = 0.3
    }
}
