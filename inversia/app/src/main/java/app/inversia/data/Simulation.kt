package app.inversia.data

import app.inversia.core.AssetClass
import app.inversia.core.Catalog
import app.inversia.core.Kind
import app.inversia.core.Order
import app.inversia.core.OrderState
import app.inversia.core.Side
import app.inversia.core.ThemeId
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Random
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

@Serializable
data class DemoTrade(
    val id: String,
    val clientOrderId: String,
    val epochDay: Long,
    /** null cuando es un depósito. */
    val symbol: String? = null,
    /** Positiva al comprar, negativa al vender. */
    val qty: String = "0",
    /** Positivo cuando entra efectivo, negativo cuando sale. */
    val cash: String,
)

@Serializable
data class DemoState(val trades: List<DemoTrade> = emptyList())

/** Lo que queda de un activo después de todas sus compras y ventas, con el costo promedio. */
internal data class Lot(val qty: BigDecimal, val cost: BigDecimal) {
    /** [change] es positiva al comprar y negativa al vender; [cash] es lo que salió (-) o entró (+). */
    fun after(change: BigDecimal, cash: BigDecimal): Lot {
        val cost = when {
            change.signum() > 0 -> cost - cash
            qty.signum() > 0 -> cost + cost.multiply(change).divide(qty, 9, RoundingMode.HALF_UP)
            else -> cost
        }
        val left = qty + change
        return if (left.signum() > 0) Lot(left, cost) else NONE
    }

    companion object {
        val NONE = Lot(BigDecimal.ZERO, BigDecimal.ZERO)
    }
}

internal fun List<DemoTrade>.lots(): Map<String, Lot> =
    filter { it.symbol != null }.groupBy { it.symbol!! }
        .mapValues { (_, trades) -> trades.fold(Lot.NONE) { lot, t -> lot.after(BigDecimal(t.qty), BigDecimal(t.cash)) } }
        .filterValues { it.qty.signum() > 0 }

internal fun DemoTrade.toOrder(): Order {
    val q = BigDecimal(qty)
    val value = BigDecimal(cash).abs()
    return Order(
        id = id,
        clientOrderId = clientOrderId,
        symbol = symbol.orEmpty(),
        side = if (q.signum() >= 0) Side.COMPRAR else Side.VENDER,
        state = OrderState.COMPLETADA,
        notional = value,
        qty = null,
        filledQty = q.abs(),
        filledPrice = if (q.signum() == 0) null else value.divide(q.abs(), 4, RoundingMode.HALF_UP),
        // A mediodía UTC el día es el mismo en toda América.
        submittedAt = LocalDate.ofEpochDay(epochDay).atTime(12, 0).toInstant(ZoneOffset.UTC).toString(),
    )
}

/** Precios de mentira para el modo ejemplo: siempre los mismos para el mismo símbolo y fecha. */
internal class InventedPrices {
    private val series = mutableMapOf<String, DoubleArray>()

    @Synchronized
    fun on(symbol: String, epochDay: Long): Double {
        val value = series.getOrPut(symbol) { walk(symbol) }[indexOf(epochDay)]
        // Las monedas de centavos necesitan más decimales para no quedarse siempre en el mismo precio.
        val scale = if (value < 10) 10_000.0 else 100.0
        return Math.round(value * scale) / scale
    }

    private fun walk(symbol: String): DoubleArray {
        val random = Random(symbol.hashCode() * 7_919L)
        val (growth, volatility) = flavor(symbol)
        val daily = volatility / sqrt(365.0)
        val drift = (ln(1 + growth) - volatility * volatility / 2) / 365
        var price = 40.0 + random.nextInt(200)
        val path = DoubleArray(DAYS) {
            price *= exp(drift + daily * random.nextGaussian())
            price
        }
        // Las monedas arrancan cerca de un precio reconocible, para que el ejemplo no confunda.
        val anchor = COIN_PRICES[symbol] ?: return path
        val factor = anchor / path[indexOf(ANCHOR_DAY)]
        return DoubleArray(DAYS) { path[it] * factor }
    }

    private fun flavor(symbol: String): Pair<Double, Double> {
        val assetClass = AssetClass.of(symbol)
        val volatility = when (Catalog.themeOf(symbol)?.id) {
            ThemeId.CORE -> 0.16
            ThemeId.BONDS -> if (symbol == "SGOV") 0.005 else 0.05
            ThemeId.POWER -> 0.18
            ThemeId.GOLD -> 0.15
            ThemeId.CRYPTO -> if (symbol == "BTC/USD") 0.50 else 0.65
            else -> 0.32
        }
        val extra = if (Catalog.instrument(symbol)?.kind == Kind.EMPRESA) 1.4 else 1.0
        return assetClass.growth + 0.03 to volatility * extra
    }

    private fun indexOf(epochDay: Long) = (epochDay - FIRST_DAY).coerceIn(0, DAYS - 1L).toInt()

    private companion object {
        /** 1 de enero de 2014: alcanza para 10 años de historia y 30 años hacia adelante. */
        val FIRST_DAY: Long = LocalDate.of(2014, 1, 1).toEpochDay()
        val ANCHOR_DAY: Long = LocalDate.of(2026, 6, 1).toEpochDay()
        const val DAYS = 365 * 45
        val COIN_PRICES = mapOf(
            "BTC/USD" to 80_000.0, "ETH/USD" to 3_000.0, "SOL/USD" to 150.0, "XRP/USD" to 2.0,
            "ADA/USD" to 0.6, "LTC/USD" to 90.0, "LINK/USD" to 15.0, "DOT/USD" to 5.0,
        )
    }
}
