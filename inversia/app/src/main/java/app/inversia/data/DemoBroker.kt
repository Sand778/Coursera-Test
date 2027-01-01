package app.inversia.data

import app.inversia.core.Account
import app.inversia.core.AssetInfo
import app.inversia.core.Catalog
import app.inversia.core.HistoryRange
import app.inversia.core.MarketClock
import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.core.OrderRequest
import app.inversia.core.Position
import app.inversia.core.Quote
import app.inversia.core.Side
import app.inversia.core.ValuePoint
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * Bolsa de mentira para conocer la app sin abrir ninguna cuenta. Los precios son INVENTADOS
 * (caminata aleatoria con semilla fija por símbolo) y la interfaz lo dice en todo momento.
 */
class DemoBroker(
    private val store: JsonStore<DemoState>,
    private val today: () -> LocalDate = LocalDate::now,
) : Broker {
    override val mode = Mode.EJEMPLO
    private val invented = InventedPrices()
    private fun priceOn(symbol: String, epochDay: Long) = invented.on(symbol, epochDay)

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
        return store.value.trades.lots().map { (symbol, lot) ->
            val price = BigDecimal.valueOf(priceOn(symbol, now))
            Position(symbol, lot.qty, (lot.qty * price).setScale(2, RoundingMode.HALF_UP), lot.cost.setScale(2, RoundingMode.HALF_UP), price)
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
}
