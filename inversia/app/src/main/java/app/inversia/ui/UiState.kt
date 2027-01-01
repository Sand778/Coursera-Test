package app.inversia.ui

import app.inversia.ai.AiIdea
import app.inversia.core.Account
import app.inversia.core.AssetInfo
import app.inversia.core.Estimate
import app.inversia.core.HistoryRange
import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.core.PastFacts
import app.inversia.core.Position
import app.inversia.core.Proposal
import app.inversia.core.Quote
import app.inversia.core.Side
import app.inversia.core.ValuePoint
import app.inversia.data.PreparedOrder
import java.math.BigDecimal

sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
    data class Failed(val message: String, val needsKeys: Boolean = false) : Load<Nothing>
}

val <T> Load<T>.valueOrNull: T? get() = (this as? Load.Ready)?.value

data class Portfolio(val account: Account, val positions: List<Position>)

/** Suma de varias cuentas, para mostrar un solo total. */
fun List<Account>.combined(): Account? = if (isEmpty()) null else Account(
    equity = sumOf { it.equity },
    lastEquity = sumOf { it.lastEquity },
    cashToInvest = sumOf { it.cashToInvest },
    pendingDeposits = sumOf { it.pendingDeposits },
    blocked = false,
)

data class UiState(
    /** La cuenta de bolsa. */
    val portfolio: Load<Portfolio> = Load.Loading,
    val crypto: Load<Portfolio> = Load.Loading,
    val refreshing: Boolean = false,
    val range: HistoryRange = HistoryRange.ANIO,
    val chart: Load<List<ValuePoint>> = Load.Loading,
    val orders: Load<List<Order>> = Load.Loading,
    val cryptoOrders: Load<List<Order>> = Load.Loading,
    val quotes: Map<String, Quote> = emptyMap(),
    /** Por qué no se pudieron traer los precios de las monedas; null si llegaron. */
    val coinPricesError: String? = null,
    val reviewing: Boolean = false,
    val reviewError: String? = null,
    val explore: ExploreUi = ExploreUi(),
    val detail: DetailUi? = null,
    val order: OrderUi? = null,
    val batch: BatchUi? = null,
    val connect: ConnectUi = ConnectUi(),
    val connected: Set<Mode> = setOf(Mode.EJEMPLO),
    val hasKraken: Boolean = false,
    val hasClaudeKey: Boolean = false,
    val message: String? = null,
)

data class ExploreUi(
    val query: String = "",
    val results: List<AssetInfo> = emptyList(),
    val searching: Boolean = false,
    val error: String? = null,
    val asking: Boolean = false,
    val ideaTopic: String? = null,
    val idea: AiIdea? = null,
)

data class DetailUi(
    val symbol: String,
    val name: String,
    val what: String? = null,
    val quote: Quote? = null,
    val prices: Load<List<ValuePoint>> = Load.Loading,
    val estimates: List<Estimate> = emptyList(),
    val past: PastFacts? = null,
    val error: String? = null,
)

/** Una compra o venta, desde elegir el monto hasta ver el resultado. */
data class OrderUi(
    val symbol: String,
    val name: String,
    val side: Side,
    /** Fijo mientras la hoja está abierta: reintentar nunca duplica la orden. */
    val clientOrderId: String,
    val amountText: String = "",
    /** Efectivo disponible al comprar; valor de la posición al vender. */
    val limit: BigDecimal? = null,
    val proposalId: String? = null,
    val prepared: PreparedOrder? = null,
    val busy: Boolean = false,
    val error: String? = null,
    /** Se envió pero no sabemos si llegó: solo se permite reintentar la misma orden. */
    val uncertain: Boolean = false,
    val done: Order? = null,
) {
    val amount: BigDecimal? get() = Amounts.parse(amountText)
}

data class BatchLine(
    val proposal: Proposal,
    val prepared: PreparedOrder? = null,
    val error: String? = null,
    val done: Order? = null,
)

data class BatchUi(val lines: List<BatchLine>, val busy: Boolean = true, val finished: Boolean = false)

data class ConnectUi(val busy: Boolean = false, val error: String? = null, val saved: Boolean = false)

object Amounts {
    private val typed = Regex("""\d{0,7}([.,]\d{0,2})?""")

    /** Acepta punto o coma como decimal y nunca más de dos decimales, así "1,000" no se puede confundir. */
    fun accepts(text: String): Boolean = typed.matches(text)

    fun parse(text: String): BigDecimal? =
        text.takeIf(::accepts)?.replace(',', '.')?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }
}
