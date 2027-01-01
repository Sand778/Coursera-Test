package app.inversia.core

import kotlinx.serialization.Serializable
import java.math.BigDecimal

/** Dónde opera la app. Cada modo usa claves y servidores distintos; nunca se mezclan. */
@Serializable
enum class Mode { EJEMPLO, PRACTICA, REAL }

data class Account(
    val equity: BigDecimal,
    val lastEquity: BigDecimal,
    /** Efectivo utilizable sin pedir prestado al bróker (sin margen). */
    val cashToInvest: BigDecimal,
    val pendingDeposits: BigDecimal,
    val blocked: Boolean,
) {
    val dayChange: BigDecimal get() = equity - lastEquity
    val dayChangePct: Double
        get() = if (lastEquity.signum() > 0) dayChange.toDouble() / lastEquity.toDouble() else 0.0
}

data class Position(
    val symbol: String,
    val qty: BigDecimal,
    val marketValue: BigDecimal,
    val costBasis: BigDecimal,
    val price: BigDecimal,
    /** Lo que se puede vender ya; en cripto una parte puede estar apartada en Kraken. */
    val available: BigDecimal = qty,
) {
    /** Cero significa que no sabemos cuánto costó, por ejemplo monedas compradas con tarjeta en Kraken. */
    val costKnown: Boolean get() = costBasis.signum() > 0
    val gain: BigDecimal get() = if (costKnown) marketValue - costBasis else BigDecimal.ZERO
    val gainPct: Double
        get() = if (costKnown) gain.toDouble() / costBasis.toDouble() else 0.0
}

data class Quote(val price: Double, val previousClose: Double) {
    val changePct: Double get() = if (previousClose > 0) price / previousClose - 1 else 0.0
}

data class ValuePoint(val epochSeconds: Long, val value: Double)

data class AssetInfo(
    val symbol: String,
    val name: String,
    val tradable: Boolean,
    val fractionable: Boolean,
)

data class MarketClock(val isOpen: Boolean, val nextOpen: String?)

@Serializable
enum class Side { COMPRAR, VENDER }

/**
 * Una orden lista para enviar. [clientOrderId] se genera una sola vez, al abrir la
 * confirmación: si la red falla y se reintenta, el bróker rechaza el duplicado.
 */
data class OrderRequest(
    val symbol: String,
    val side: Side,
    val clientOrderId: String,
    /** Dólares a comprar o vender. Excluyente con [qty]. */
    val notional: BigDecimal? = null,
    /** Cantidad de acciones; se usa para vender la posición completa. */
    val qty: BigDecimal? = null,
    /** Peor precio aceptable. Si el mercado se aleja más que esto, no se compra ni se vende. */
    val limitPrice: BigDecimal? = null,
) {
    init {
        require((notional == null) != (qty == null)) { "La orden lleva dólares o cantidad, no ambos" }
    }
}

enum class OrderState { EN_ESPERA, PARCIAL, COMPLETADA, CANCELADA, RECHAZADA }

data class Order(
    val id: String,
    val clientOrderId: String,
    val symbol: String,
    val side: Side,
    val state: OrderState,
    val notional: BigDecimal?,
    val qty: BigDecimal?,
    val filledQty: BigDecimal,
    val filledPrice: BigDecimal?,
    val submittedAt: String,
) {
    val isOpen: Boolean get() = state == OrderState.EN_ESPERA || state == OrderState.PARCIAL
    val filledValue: BigDecimal? get() = filledPrice?.let { it * filledQty }
}

enum class HistoryRange(val label: String, val days: Int) {
    MES("1 mes", 30),
    TRES_MESES("3 meses", 90),
    ANIO("1 año", 365),
    TODO("Todo", 365 * 5),
}

@Serializable
enum class RiskProfile(val label: String, val description: String) {
    TRANQUILO("Tranquilo", "Prefiero crecer despacio y que las caídas sean más suaves."),
    EQUILIBRADO("Equilibrado", "Acepto subidas y bajadas a cambio de crecer más con los años."),
    ATREVIDO("Atrevido", "Aguanto caídas fuertes, incluso de la mitad, sin vender."),
}

/** Una propuesta pendiente de permiso. Nada se compra ni se vende hasta que la persona la aprueba. */
@Serializable
data class Proposal(
    val id: String,
    val mode: Mode,
    val symbol: String,
    val name: String,
    val side: Side,
    val amountUsd: String,
    val reason: String,
    val risks: List<String>,
    val fromAi: Boolean,
    val createdAtMillis: Long,
    val estimates: List<Estimate> = emptyList(),
    val past: PastFacts? = null,
    val status: ProposalStatus = ProposalStatus.PENDIENTE,
) {
    val amount: BigDecimal get() = BigDecimal(amountUsd)
}

@Serializable
enum class ProposalStatus { PENDIENTE, APROBADA, DESCARTADA }
