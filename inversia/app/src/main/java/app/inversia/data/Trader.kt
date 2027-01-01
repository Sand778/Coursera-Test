package app.inversia.data

import app.inversia.core.Crypto
import app.inversia.core.Market
import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.core.OrderRequest
import app.inversia.core.Side
import app.inversia.data.BrokerException.Kind
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** Lo que se le muestra a la persona antes de enviar: exactamente lo que se va a ejecutar. */
data class PreparedOrder(
    val mode: Mode,
    val name: String,
    val request: OrderRequest,
    val approxAmount: BigDecimal,
    val approxShares: BigDecimal,
    val price: BigDecimal,
    val closesPosition: Boolean,
    val marketOpen: Boolean,
    val note: String? = null,
    /** Comisión calculada; null donde no se cobra o no se sabe. */
    val fee: BigDecimal? = null,
    /** Cuándo abre la bolsa, si está cerrada. */
    val nextOpen: String? = null,
) {
    val market: Market get() = Market.of(request.symbol)
}

/** Convierte "quiero $50 de esto" en una orden que el bróker acepta. */
object Trader {
    val MIN_ORDER: BigDecimal = BigDecimal.ONE
    private val ALMOST_ALL = BigDecimal("0.99")

    /** Cuánto puede alejarse el precio de una moneda mientras la persona confirma. */
    private val SLIPPAGE = BigDecimal("0.01")

    suspend fun prepare(broker: Broker, symbol: String, side: Side, amount: BigDecimal, clientOrderId: String): PreparedOrder {
        if (broker is CryptoBroker) return prepareCrypto(broker, symbol, side, amount, clientOrderId)
        val asset = broker.asset(symbol)
        if (asset == null || !asset.tradable) {
            throw BrokerException(Kind.RECHAZADA, "$symbol no se puede negociar en tu bróker en este momento.")
        }
        val account = broker.account()
        if (account.blocked) {
            throw BrokerException(Kind.RECHAZADA, "Tu cuenta de Alpaca está bloqueada para operar. Entra a su página para ver por qué.")
        }
        val quote = broker.quotes(listOf(symbol))[symbol]
            ?: throw BrokerException(Kind.RECHAZADA, "No encontré el precio de $symbol. Inténtalo más tarde.")
        val price = BigDecimal.valueOf(quote.price)
        val clock = broker.clock()
        val dollars = amount.setScale(2, RoundingMode.DOWN)

        fun result(request: OrderRequest, value: BigDecimal, shares: BigDecimal, closes: Boolean, note: String? = null) =
            PreparedOrder(broker.mode, asset.name, request, value, shares, price, closes, clock.isOpen, note, nextOpen = clock.nextOpen)

        if (side == Side.VENDER) {
            val held = broker.positions().firstOrNull { it.symbol == symbol }
                ?: throw BrokerException(Kind.RECHAZADA, "Ya no tienes $symbol en tu cartera.")
            if (dollars >= held.marketValue * ALMOST_ALL) {
                return result(
                    OrderRequest(symbol, side, clientOrderId, qty = held.qty.stripTrailingZeros()),
                    held.marketValue, held.qty, closes = true,
                )
            }
        } else if (dollars > account.cashToInvest) {
            throw BrokerException(Kind.SIN_FONDOS, "Tienes ${account.cashToInvest.toUsd()} disponibles para invertir.")
        }
        if (dollars < MIN_ORDER) throw BrokerException(Kind.RECHAZADA, "El mínimo por orden es $1.")

        if (!asset.fractionable) {
            val whole = dollars.divide(price, 0, RoundingMode.DOWN)
            if (whole.signum() <= 0) {
                throw BrokerException(
                    Kind.RECHAZADA,
                    "$symbol solo se vende por acción completa y cada una cuesta cerca de ${price.toUsd()}.",
                )
            }
            return result(
                OrderRequest(symbol, side, clientOrderId, qty = whole), whole * price, whole, closes = false,
                note = "$symbol solo se negocia por acciones completas; ajusté el monto.",
            )
        }
        return result(
            OrderRequest(symbol, side, clientOrderId, notional = dollars),
            dollars, dollars.divide(price, 4, RoundingMode.HALF_UP), closes = false,
        )
    }

    /**
     * En cripto el monto incluye la comisión, y la orden lleva un precio límite: si la moneda se
     * mueve más de [SLIPPAGE] antes de ejecutarse, no se compra ni se vende nada.
     */
    private suspend fun prepareCrypto(broker: CryptoBroker, symbol: String, side: Side, amount: BigDecimal, clientOrderId: String): PreparedOrder {
        val code = Crypto.code(symbol)
        val pair = broker.pair(symbol)
        if (pair == null || !pair.open) {
            throw BrokerException(Kind.RECHAZADA, "Ahora mismo no se puede negociar $code: está en pausa o no se ofrece en Panamá.")
        }
        val buying = side == Side.COMPRAR
        val feeRate = broker.feeRate(symbol)
        val price = broker.book(symbol).let { if (buying) it.ask else it.bid }
        val limit = if (buying) {
            (price * (BigDecimal.ONE + SLIPPAGE)).toTick(pair.tick, RoundingMode.DOWN)
        } else {
            (price * (BigDecimal.ONE - SLIPPAGE)).toTick(pair.tick, RoundingMode.UP)
        }
        val dollars = amount.setScale(2, RoundingMode.DOWN)
        val position = if (buying) null else broker.positions().firstOrNull { it.symbol == symbol }
        var closes = false
        var note: String? = null

        val qty = if (buying) {
            val cash = broker.account().cashToInvest
            if (dollars > cash) throw BrokerException(Kind.SIN_FONDOS, "Tienes ${cash.toUsd()} disponibles para cripto.")
            val withFee = BigDecimal.ONE + feeRate
            val wanted = dollars.divide(price * withFee, pair.qtyDecimals, RoundingMode.DOWN)
            // Kraken aparta el dinero al precio límite: con todo el saldo hay que dejar ese margen.
            val most = cash.divide(limit * withFee, pair.qtyDecimals, RoundingMode.DOWN)
            if (most < wanted) note = "Queda cerca de 1 % sin usar, por si el precio se mueve mientras compras."
            wanted.min(most)
        } else {
            if (position == null) throw BrokerException(Kind.RECHAZADA, "Ya no tienes $code en tu cartera.")
            if (position.available.signum() <= 0) {
                throw BrokerException(Kind.RECHAZADA, "Tus $code están apartados o en rendimiento en Kraken. Libéralos en su página para venderlos.")
            }
            val wanted = dollars.divide(price, pair.qtyDecimals, RoundingMode.DOWN)
            val all = position.available.setScale(pair.qtyDecimals, RoundingMode.DOWN)
            closes = dollars >= position.marketValue * ALMOST_ALL && position.available >= position.qty
            if (!closes && wanted > all) note = "Una parte de tus $code está apartada en Kraken: se vende solo lo disponible."
            if (closes) all else wanted.min(all)
        }
        if (qty.signum() <= 0 || qty < pair.minQty || qty * price < pair.minCost) {
            val least = (pair.minQty * price).max(pair.minCost) * (BigDecimal.ONE + feeRate)
            throw BrokerException(Kind.RECHAZADA, "El mínimo para $code es cerca de ${least.setScale(2, RoundingMode.UP).toUsd()}.")
        }
        val value = qty * price
        val fee = (value * feeRate).setScale(2, RoundingMode.HALF_UP)
        return PreparedOrder(
            mode = broker.mode,
            name = Crypto.instrument(symbol)?.name ?: code,
            request = OrderRequest(symbol, side, clientOrderId, qty = qty.stripTrailingZeros(), limitPrice = limit),
            approxAmount = (if (buying) value + fee else value).setScale(2, RoundingMode.HALF_UP),
            approxShares = qty,
            price = price,
            closesPosition = closes,
            marketOpen = true,
            note = note,
            fee = fee,
        )
    }

    private fun BigDecimal.toTick(tick: BigDecimal, mode: RoundingMode) =
        (divide(tick, 0, mode) * tick).stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }

    suspend fun send(broker: Broker, prepared: PreparedOrder): Order {
        // Si la persona cambió de modo con la confirmación abierta, no se envía a la cuenta equivocada.
        check(broker.mode == prepared.mode) { "La orden se preparó para otro modo" }
        return broker.placeOrder(prepared.request)
    }

    private fun BigDecimal.toUsd() = String.format(Locale.US, "$%,.2f", setScale(2, RoundingMode.HALF_UP))
}
