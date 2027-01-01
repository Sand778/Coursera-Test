package app.inversia.data

import app.inversia.core.Account
import app.inversia.core.AssetClass
import app.inversia.core.AssetInfo
import app.inversia.core.Catalog
import app.inversia.core.HistoryRange
import app.inversia.core.Kind
import app.inversia.core.MarketClock
import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.core.OrderRequest
import app.inversia.core.OrderState
import app.inversia.core.Position
import app.inversia.core.Quote
import app.inversia.core.Side
import app.inversia.core.ThemeId
import app.inversia.core.ValuePoint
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

/**
 * Bolsa de mentira para conocer la app sin abrir ninguna cuenta. Los precios son INVENTADOS
 * (caminata aleatoria con semilla fija por símbolo) y la interfaz lo dice en todo momento.
 */
class DemoBroker(
    private val store: JsonStore<DemoState>,
    private val today: () -> LocalDate = { LocalDate.now(ZoneOffset.UTC) },
) : Broker {
    override val mode = Mode.EJEMPLO
    private val series = mutableMapOf<String, DoubleArray>()

    init {
        if (store.value.trades.isEmpty()) store.update { seed() }
    }

    private fun seed(): DemoState {
        val start = today().minusDays(420).toEpochDay()
        val trades = mutableListOf(DemoTrade("demo-dep", "demo-dep", start, cash = "2500.00"))
        fun buy(symbol: String, usd: String, daysLater: Long) {
            val day = start + daysLater
            val qty = BigDecimal(usd).divide(BigDecimal.valueOf(priceOn(symbol, day)), 9, RoundingMode.DOWN)
            trades += DemoTrade("demo-$symbol-$daysLater", "demo-$symbol-$daysLater", day, symbol, qty.toPlainString(), "-$usd")
        }
        buy("VOO", "900.00", 1)
        buy("SMH", "160.00", 20)
        buy("XLU", "150.00", 45)
        buy("REMX", "120.00", 90)
        buy("BND", "200.00", 130)
        buy("VOO", "350.00", 220)
        return DemoState(trades)
    }

    fun deposit(amount: BigDecimal) {
        val id = "demo-dep-${System.nanoTime()}"
        store.update { it.copy(trades = it.trades + DemoTrade(id, id, today().toEpochDay(), cash = amount.toPlainString())) }
    }

    fun reset() {
        store.update { seed() }
    }

    override suspend fun account(): Account {
        val now = today().toEpochDay()
        val cash = store.value.trades.sumOf { BigDecimal(it.cash) }
        return Account(
            equity = equityOn(now),
            lastEquity = equityOn(now - 1),
            cashToInvest = cash,
            pendingDeposits = BigDecimal.ZERO,
            blocked = false,
        )
    }

    private fun equityOn(day: Long): BigDecimal {
        val done = store.value.trades.filter { it.epochDay <= day }
        val holdings = done.filter { it.symbol != null }.groupBy { it.symbol!! }
            .map { (s, t) -> t.sumOf { BigDecimal(it.qty) } * BigDecimal.valueOf(priceOn(s, day)) }
        return (done.sumOf { BigDecimal(it.cash) } + holdings.sumOf { it }).setScale(2, RoundingMode.HALF_UP)
    }

    override suspend fun positions(): List<Position> {
        val now = today().toEpochDay()
        return store.value.trades.filter { it.symbol != null }.groupBy { it.symbol!! }.mapNotNull { (symbol, trades) ->
            var qty = BigDecimal.ZERO
            var cost = BigDecimal.ZERO
            for (t in trades) {
                val q = BigDecimal(t.qty)
                if (q.signum() > 0) {
                    cost -= BigDecimal(t.cash)
                } else if (qty.signum() > 0) {
                    cost += cost.multiply(q).divide(qty, 9, RoundingMode.HALF_UP)
                }
                qty += q
            }
            if (qty.signum() <= 0) return@mapNotNull null
            val price = BigDecimal.valueOf(priceOn(symbol, now))
            Position(symbol, qty, (qty * price).setScale(2, RoundingMode.HALF_UP), cost.setScale(2, RoundingMode.HALF_UP), price)
        }.sortedByDescending { it.marketValue }
    }

    override suspend fun history(range: HistoryRange): List<ValuePoint> {
        val now = today().toEpochDay()
        val first = store.value.trades.minOf { it.epochDay }
        val from = maxOf(first, now - range.days)
        val step = maxOf(1L, (now - from) / 180)
        return ((from until now step step) + now).map { ValuePoint(it * 86_400, equityOn(it).toDouble()) }
    }

    override suspend fun quotes(symbols: Collection<String>): Map<String, Quote> {
        val now = today().toEpochDay()
        return symbols.associateWith { Quote(priceOn(it, now), priceOn(it, now - 1)) }
    }

    override suspend fun weeklyCloses(symbols: Collection<String>): Map<String, List<ValuePoint>> {
        val now = today().toEpochDay()
        return symbols.associateWith { s ->
            (52 * 10 downTo 0).map { w -> (now - w * 7L).let { ValuePoint(it * 86_400, priceOn(s, it)) } }
        }
    }

    override suspend fun asset(symbol: String): AssetInfo? =
        Catalog.instrument(symbol)?.let { AssetInfo(it.symbol, it.name, tradable = true, fractionable = true) }

    override suspend fun search(text: String): List<AssetInfo> =
        AlpacaBroker.rankSearch(Catalog.symbols.map { asset(it)!! }, text.trim())

    override suspend fun clock() = MarketClock(isOpen = true, nextOpen = null)

    override suspend fun placeOrder(request: OrderRequest): Order {
        store.value.trades.firstOrNull { it.clientOrderId == request.clientOrderId }?.let { return it.toOrder() }
        val now = today().toEpochDay()
        val price = BigDecimal.valueOf(priceOn(request.symbol, now))
        val qty = request.qty ?: request.notional!!.divide(price, 9, RoundingMode.DOWN)
        val value = request.notional ?: (qty * price).setScale(2, RoundingMode.HALF_UP)
        val enough = when (request.side) {
            Side.COMPRAR -> account().cashToInvest >= value
            Side.VENDER -> (positions().firstOrNull { it.symbol == request.symbol }?.qty ?: BigDecimal.ZERO) >= qty
        }
        if (!enough) {
            throw BrokerException(BrokerException.Kind.SIN_FONDOS, "No tienes suficiente para esta orden de ejemplo.")
        }
        val buying = request.side == Side.COMPRAR
        val trade = DemoTrade(
            id = "demo-${System.nanoTime()}",
            clientOrderId = request.clientOrderId,
            epochDay = now,
            symbol = request.symbol,
            qty = (if (buying) qty else qty.negate()).toPlainString(),
            cash = (if (buying) value.negate() else value).toPlainString(),
        )
        store.update { it.copy(trades = it.trades + trade) }
        return trade.toOrder()
    }

    override suspend fun orders(): List<Order> =
        store.value.trades.filter { it.symbol != null }.sortedByDescending { it.epochDay }.map { it.toOrder() }

    override suspend fun cancel(orderId: String) = Unit

    private fun DemoTrade.toOrder(): Order {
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
            submittedAt = LocalDate.ofEpochDay(epochDay).atStartOfDay(ZoneOffset.UTC).toInstant().toString(),
        )
    }

    /** Precio inventado de un día: siempre el mismo para el mismo símbolo y fecha. */
    private fun priceOn(symbol: String, epochDay: Long): Double {
        val prices = series.getOrPut(symbol) {
            val random = Random(symbol.hashCode() * 7_919L)
            val (growth, volatility) = flavor(symbol)
            val daily = volatility / sqrt(365.0)
            val drift = (ln(1 + growth) - volatility * volatility / 2) / 365
            var price = 40.0 + random.nextInt(200)
            DoubleArray(DAYS) {
                price *= exp(drift + daily * random.nextGaussian())
                price
            }
        }
        val value = prices[(epochDay - FIRST_DAY).coerceIn(0, DAYS - 1L).toInt()]
        return Math.round(value * 100) / 100.0
    }

    private fun flavor(symbol: String): Pair<Double, Double> {
        val assetClass = AssetClass.of(symbol)
        val volatility = when (Catalog.themeOf(symbol)?.id) {
            ThemeId.CORE -> 0.16
            ThemeId.BONDS -> if (symbol == "SGOV") 0.005 else 0.05
            ThemeId.POWER -> 0.18
            ThemeId.GOLD -> 0.15
            else -> 0.32
        }
        val extra = if (Catalog.instrument(symbol)?.kind == Kind.EMPRESA) 1.4 else 1.0
        return assetClass.growth + 0.03 to volatility * extra
    }

    private companion object {
        /** 1 de enero de 2014: alcanza para 10 años de historia y 30 años hacia adelante. */
        val FIRST_DAY: Long = LocalDate.of(2014, 1, 1).toEpochDay()
        const val DAYS = 365 * 45
    }
}
