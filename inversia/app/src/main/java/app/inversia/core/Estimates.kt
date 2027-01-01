package app.inversia.core

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

enum class Horizon(val label: String, val years: Double) {
    TRES_MESES("3 meses", 0.25),
    UN_ANIO("1 año", 1.0),
    CINCO_ANIOS("5 años", 5.0),
}

/** Supuestos por tipo de activo: crecimiento anual promedio y volatilidad mínima creíble. */
enum class AssetClass(val growth: Double, val minVolatility: Double) {
    ACCIONES(0.06, 0.12),
    BONOS(0.04, 0.01),
    ORO(0.03, 0.10),

    /** Sin crecimiento supuesto: una moneda no gana dinero propio, así que no hay base para prometerlo. */
    CRIPTO(0.0, 0.45);

    companion object {
        fun of(symbol: String): AssetClass = when (Catalog.themeOf(symbol)?.id) {
            ThemeId.BONDS -> BONOS
            ThemeId.GOLD -> ORO
            ThemeId.CRYPTO -> CRIPTO
            else -> ACCIONES
        }
    }
}

/**
 * Rango de resultados para un plazo, como variación sobre lo invertido (0.10 = +10 %).
 *
 * [low] y [high] encierran 8 de cada 10 resultados posibles según el modelo; 1 de cada
 * 10 sería peor que [low]. [lossChance] es la probabilidad de terminar perdiendo.
 */
@Serializable
data class Estimate(
    val horizon: Horizon,
    val low: Double,
    val mid: Double,
    val high: Double,
    val lossChance: Double,
)

/** Hechos observados en los precios, no pronósticos. */
@Serializable
data class PastFacts(
    val years: Double,
    /** Peor caída desde un máximo hasta el mínimo siguiente (-0.35 = cayó 35 %), con cierres semanales. */
    val worstDrop: Double,
    /** De cada 10 periodos de un año, cuántos terminaron en ganancia; null si falta historia. */
    val winningYearsOfTen: Int?,
    val worstYear: Double?,
    val annualVolatility: Double,
)

/**
 * Cálculo de rangos a partir de cierres SEMANALES. Dos decisiones deliberadas:
 *
 * 1. El crecimiento esperado NO sale del pasado de cada acción. Si NVIDIA se multiplicó por
 *    diez, proyectar eso hacia adelante sería engañoso. Se supone el mismo crecimiento
 *    moderado para todas las acciones, y otro menor para bonos y oro ([AssetClass]).
 * 2. El riesgo SÍ sale del pasado: cuánto se mueve un precio es mucho más estable que
 *    hacia dónde va.
 */
object Estimator {
    private const val WEEKS = 52
    private const val Z90 = 1.2815515655446004

    /** Devuelve null si hay menos de un año de precios: sin historia no hay estimación honesta. */
    fun estimates(weeklyCloses: List<Double>, assetClass: AssetClass): List<Estimate>? {
        val sigma = max(volatility(weeklyCloses) ?: return null, assetClass.minVolatility)
        // La mediana de un precio volátil crece menos que su promedio; de ahí el -σ²/2.
        // En cripto el centro es «quedar igual»: la misma probabilidad de ganar que de perder.
        val drift = if (assetClass == AssetClass.CRIPTO) 0.0 else ln(1 + assetClass.growth) - sigma * sigma / 2
        return Horizon.entries.map { h ->
            val center = drift * h.years
            val spread = sigma * sqrt(h.years)
            Estimate(
                horizon = h,
                low = exp(center - Z90 * spread) - 1,
                mid = exp(center) - 1,
                high = exp(center + Z90 * spread) - 1,
                lossChance = normalCdf(-center / spread),
            )
        }
    }

    fun pastFacts(weeklyCloses: List<Double>): PastFacts? {
        val vol = volatility(weeklyCloses) ?: return null
        var peak = weeklyCloses.first()
        var worst = 0.0
        for (c in weeklyCloses) {
            peak = max(peak, c)
            worst = minOf(worst, c / peak - 1)
        }
        // Con menos de tres años de historia, "de cada 10 años" sería inventar precisión.
        val yearly = if (weeklyCloses.size > WEEKS * 3) {
            (WEEKS until weeklyCloses.size).map { weeklyCloses[it] / weeklyCloses[it - WEEKS] - 1 }
        } else {
            null
        }
        return PastFacts(
            years = (weeklyCloses.size - 1).toDouble() / WEEKS,
            worstDrop = worst,
            winningYearsOfTen = yearly?.let { r ->
                val wins = r.count { it > 0 }
                // "10 de cada 10" solo si nunca perdió; "0 de cada 10" solo si nunca ganó.
                Math.round(10.0 * wins / r.size).toInt()
                    .coerceIn(if (wins > 0) 1 else 0, if (wins < r.size) 9 else 10)
            },
            worstYear = yearly?.min(),
            annualVolatility = vol,
        )
    }

    fun volatility(weeklyCloses: List<Double>): Double? {
        if (weeklyCloses.size <= WEEKS || weeklyCloses.any { it <= 0 }) return null
        val returns = weeklyCloses.zipWithNext { a, b -> ln(b / a) }
        val mean = returns.average()
        val variance = returns.sumOf { (it - mean) * (it - mean) } / (returns.size - 1)
        return sqrt(variance * WEEKS)
    }

    /** Abramowitz y Stegun 7.1.26; error menor a 1.5e-7. */
    internal fun normalCdf(x: Double): Double {
        val z = abs(x) / sqrt(2.0)
        val t = 1 / (1 + 0.3275911 * z)
        val poly = t * (0.254829592 + t * (-0.284496736 + t * (1.421413741 + t * (-1.453152027 + t * 1.061405429))))
        val erf = 1 - poly * exp(-z * z)
        return if (x >= 0) 0.5 * (1 + erf) else 0.5 * (1 - erf)
    }
}
