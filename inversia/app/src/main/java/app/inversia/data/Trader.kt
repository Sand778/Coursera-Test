package app.inversia.data

import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.core.OrderRequest
import app.inversia.core.Side
import app.inversia.data.BrokerException.Kind
import java.math.BigDecimal
import java.math.RoundingMode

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
)

/** Convierte "quiero $50 de esto" en una orden que el bróker acepta. */
object Trader {
    val MIN_ORDER: BigDecimal = BigDecimal.ONE
    private val ALMOST_ALL = BigDecimal("0.99")

    suspend fun prepare(broker: Broker, symbol: String, side: Side, amount: BigDecimal, clientOrderId: String): PreparedOrder {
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
        val marketOpen = broker.clock().isOpen
        val dollars = amount.setScale(2, RoundingMode.DOWN)

        fun result(request: OrderRequest, value: BigDecimal, shares: BigDecimal, closes: Boolean, note: String? = null) =
            PreparedOrder(broker.mode, asset.name, request, value, shares, price, closes, marketOpen, note)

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

    suspend fun send(broker: Broker, prepared: PreparedOrder): Order {
        // Si la persona cambió de modo con la confirmación abierta, no se envía a la cuenta equivocada.
        check(broker.mode == prepared.mode) { "La orden se preparó para otro modo" }
        return broker.placeOrder(prepared.request)
    }

    private fun BigDecimal.toUsd() = "$" + setScale(2, RoundingMode.HALF_UP).toPlainString()
}
