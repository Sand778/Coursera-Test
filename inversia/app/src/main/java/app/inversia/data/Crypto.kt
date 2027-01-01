package app.inversia.data

import app.inversia.core.Account
import app.inversia.core.AssetInfo
import app.inversia.core.Catalog
import app.inversia.core.Crypto
import app.inversia.core.HistoryRange
import app.inversia.core.MarketClock
import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.core.OrderRequest
import app.inversia.core.OrderState
import app.inversia.core.Position
import app.inversia.core.Quote
import app.inversia.core.Side
import app.inversia.core.ValuePoint
import app.inversia.data.BrokerException.Kind
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** Reglas de la casa de cambio para una moneda contra el dólar. */
data class CryptoPair(
    val symbol: String,
    val qtyDecimals: Int,
    /** El precio de una orden tiene que ser múltiplo de esto. */
    val tick: BigDecimal,
    val minQty: BigDecimal,
    val minCost: BigDecimal,
    /** false si está en pausa o no se ofrece en Panamá. */
    val open: Boolean,
)

/** Mejor precio para vender ([bid]) y para comprar ([ask]) en este instante. */
data class Book(val bid: BigDecimal, val ask: BigDecimal)

/** Precios públicos: no necesitan cuenta. */
interface CryptoMarket {
    suspend fun quotes(symbols: Collection<String>): Map<String, Quote>
    suspend fun weeklyCloses(symbols: Collection<String>): Map<String, List<ValuePoint>>
    suspend fun pair(symbol: String): CryptoPair?
    suspend fun book(symbol: String): Book
}

/** Cuenta de criptomonedas. Nunca puede sacar monedas: la app no tiene código ni permiso para eso. */
interface CryptoBroker : Broker, CryptoMarket {
    /** Comisión por comprar o vender ahora mismo; 0.008 = 0.8 %. */
    suspend fun feeRate(symbol: String): BigDecimal

    /** Kraken no publica la historia del valor de una cuenta; se prefiere no mostrarla a inventarla. */
    override suspend fun history(range: HistoryRange): List<ValuePoint> = emptyList()

    /** Las criptomonedas se negocian a toda hora, todos los días. */
    override suspend fun clock() = MarketClock(isOpen = true, nextOpen = null)

    override suspend fun asset(symbol: String): AssetInfo? = pair(symbol)?.let {
        AssetInfo(symbol, Catalog.instrument(symbol)?.name ?: Crypto.code(symbol), tradable = it.open, fractionable = true)
    }

    override suspend fun search(text: String): List<AssetInfo> =
        Crypto.search(text).map { AssetInfo(it.symbol, it.name, tradable = true, fractionable = true) }

    /** Antes de guardar una clave: que sirva para operar y que NO pueda sacar dinero. */
    suspend fun checkKey() = Unit
}

/**
 * Cuenta de criptomonedas con dinero inventado, guardada en el teléfono. Con [market] de Kraken
 * sirve para practicar con precios reales sin abrir ninguna cuenta; con [InventedMarket], para el ejemplo.
 */
class SimulatedCryptoBroker(
    override val mode: Mode,
    private val store: JsonStore<DemoState>,
    private val market: CryptoMarket,
    private val today: () -> LocalDate = LocalDate::now,
    private val seed: () -> DemoState,
) : CryptoBroker, CryptoMarket by market {

    init {
        require(mode != Mode.REAL) { "El dinero real no se simula" }
        if (store.value.trades.isEmpty()) store.update { seed() }
    }

    fun deposit(amount: BigDecimal) {
        val id = "sim-dep-${System.nanoTime()}"
        store.update { it.copy(trades = it.trades + DemoTrade(id, id, today().toEpochDay(), cash = amount.toPlainString())) }
    }

    fun reset() {
        store.update { seed() }
    }

    private fun cash(): BigDecimal = store.value.trades.sumOf { BigDecimal(it.cash) }

    override suspend fun account(): Account {
        val lots = store.value.trades.lots()
        val quotes = if (lots.isEmpty()) emptyMap() else market.quotes(lots.keys)
        fun total(price: (Quote) -> Double) =
            (cash() + lots.entries.sumOf { (s, lot) -> lot.qty * (quotes[s]?.let(price) ?: 0.0).toBigDecimal() }).setScale(2, RoundingMode.HALF_UP)
        return Account(total { it.price }, total { it.previousClose }, cash().max(BigDecimal.ZERO), BigDecimal.ZERO, blocked = false)
    }

    override suspend fun positions(): List<Position> {
        val lots = store.value.trades.lots()
        if (lots.isEmpty()) return emptyList()
        val quotes = market.quotes(lots.keys)
        return lots.mapNotNull { (symbol, lot) ->
            val price = (quotes[symbol] ?: return@mapNotNull null).price.toBigDecimal()
            Position(symbol, lot.qty, (lot.qty * price).setScale(2, RoundingMode.HALF_UP), lot.cost.setScale(2, RoundingMode.HALF_UP), price)
        }.sortedByDescending { it.marketValue }
    }

    override suspend fun feeRate(symbol: String): BigDecimal = KrakenBroker.USUAL_FEE

    override suspend fun placeOrder(request: OrderRequest): Order {
        store.value.trades.firstOrNull { it.clientOrderId == request.clientOrderId }?.let { return it.toOrder() }
        val buying = request.side == Side.COMPRAR
        val qty = requireNotNull(request.qty) { "Las órdenes de cripto llevan cantidad" }
        val price = market.book(request.symbol).let { if (buying) it.ask else it.bid }
        val movedAway = request.limitPrice?.let { if (buying) price > it else price < it } ?: false
        if (movedAway) {
            return Order(
                "sim-${System.nanoTime()}", request.clientOrderId, request.symbol, request.side, OrderState.CANCELADA,
                notional = null, qty = qty, filledQty = BigDecimal.ZERO, filledPrice = null, submittedAt = java.time.Instant.now().toString(),
            )
        }
        val value = qty * price
        val fee = value * feeRate(request.symbol)
        val moved = (if (buying) (value + fee).negate() else value - fee).setScale(2, RoundingMode.HALF_UP)
        val held = store.value.trades.lots()[request.symbol]?.qty ?: BigDecimal.ZERO
        if (if (buying) cash() + moved < BigDecimal.ZERO else held < qty) {
            throw BrokerException(Kind.SIN_FONDOS, "No tienes suficiente para esta orden.")
        }
        val trade = DemoTrade(
            id = "sim-${System.nanoTime()}",
            clientOrderId = request.clientOrderId,
            epochDay = today().toEpochDay(),
            symbol = request.symbol,
            qty = (if (buying) qty else qty.negate()).toPlainString(),
            cash = moved.toPlainString(),
        )
        store.update { it.copy(trades = it.trades + trade) }
        return trade.toOrder()
    }

    override suspend fun orders(): List<Order> =
        store.value.trades.filter { it.symbol != null }.sortedByDescending { it.epochDay }.map { it.toOrder() }

    override suspend fun cancel(orderId: String) = Unit
}

/** Precios de mentira para el modo ejemplo. */
internal class InventedMarket(private val today: () -> LocalDate = LocalDate::now) : CryptoMarket {
    private val prices = InventedPrices()

    fun priceOn(symbol: String, epochDay: Long) = prices.on(symbol, epochDay)

    override suspend fun quotes(symbols: Collection<String>): Map<String, Quote> {
        val day = today().toEpochDay()
        return symbols.associateWith { Quote(priceOn(it, day), priceOn(it, day - 1)) }
    }

    override suspend fun weeklyCloses(symbols: Collection<String>): Map<String, List<ValuePoint>> {
        val day = today().toEpochDay()
        return symbols.associateWith { s -> (52 * 10 downTo 0).map { w -> (day - w * 7L).let { ValuePoint(it * 86_400, priceOn(s, it)) } } }
    }

    override suspend fun pair(symbol: String): CryptoPair? = Crypto.instrument(symbol)?.let {
        CryptoPair(symbol, qtyDecimals = 8, tick = BigDecimal("0.0001"), minQty = BigDecimal("0.00000001"), minCost = BigDecimal.ONE, open = true)
    }

    override suspend fun book(symbol: String): Book =
        priceOn(symbol, today().toEpochDay()).toBigDecimal().let { Book(it, it) }

    /** Una cartera de ejemplo pequeña, para que la pestaña no empiece vacía. */
    fun sample(): DemoState {
        val start = today().minusDays(200).toEpochDay()
        fun buy(symbol: String, usd: String, day: Long): DemoTrade {
            val qty = BigDecimal(usd).divide(priceOn(symbol, day).toBigDecimal(), 8, RoundingMode.DOWN)
            return DemoTrade("sim-$symbol", "sim-$symbol", day, symbol, qty.toPlainString(), "-$usd")
        }
        return DemoState(
            listOf(
                DemoTrade("sim-dep", "sim-dep", start, cash = "200.00"),
                buy("BTC/USD", "25.00", start + 1),
                buy("ETH/USD", "10.00", start + 40),
            ),
        )
    }
}
