package app.inversia.data

import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.core.Side
import app.inversia.data.BrokerException.Kind
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** Compras reales de hoy, por identificador de orden: reintentar la misma no cuenta dos veces. */
@Serializable
data class Spending(val epochDay: Long = 0, val byOrder: Map<String, String> = emptyMap()) {
    val total: BigDecimal get() = byOrder.values.sumOf { BigDecimal(it) }
}

/**
 * Último control antes de que salga una orden con dinero real. Está en el único camino que envía
 * órdenes ([app.inversia.Graph.send]), así que ninguna pantalla ni la IA pueden saltárselo.
 */
class Guard(
    private val spending: JsonStore<Spending>,
    private val limitUsd: () -> Int,
    /** Por qué no es seguro operar en este teléfono; null si todo está bien. */
    private val danger: () -> String?,
    private val today: () -> LocalDate = LocalDate::now,
) {
    private fun now(s: Spending): Spending = today().toEpochDay().let { if (s.epochDay == it) s else Spending(it) }

    val spentToday: BigDecimal get() = now(spending.value).total

    fun checkPhone() {
        danger()?.let { throw BrokerException(Kind.RECHAZADA, it) }
    }

    /** Aparta el monto en el tope del día antes de enviar. */
    fun reserve(order: PreparedOrder) {
        if (order.mode != Mode.REAL) return
        checkPhone()
        if (order.request.side != Side.COMPRAR) return
        val id = order.request.clientOrderId
        spending.update { old ->
            val day = now(old)
            val others = day.byOrder.filterKeys { it != id }.values.sumOf { BigDecimal(it) }
            val limit = BigDecimal(limitUsd())
            if (others + order.approxAmount > limit) {
                val left = (limit - others).max(BigDecimal.ZERO).setScale(2, RoundingMode.DOWN)
                throw BrokerException(
                    Kind.RECHAZADA,
                    "Con esta compra pasarías tu tope de $$limit por día. Hoy te quedan $$left. Puedes cambiarlo en Ajustes, en Seguridad.",
                )
            }
            day.copy(byOrder = day.byOrder + (id to order.approxAmount.toPlainString()))
        }
    }

    /** Devuelve lo apartado cuando es seguro que no se compró nada. */
    fun release(order: PreparedOrder) {
        spending.update { it.copy(byOrder = it.byOrder - order.request.clientOrderId) }
    }

    fun settle(order: PreparedOrder, result: Order) {
        if (!result.isOpen && result.filledQty.signum() == 0) release(order)
    }
}
