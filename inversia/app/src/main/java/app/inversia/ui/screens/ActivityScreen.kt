package app.inversia.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.inversia.core.Catalog
import app.inversia.core.Order
import app.inversia.core.OrderState
import app.inversia.core.Side
import app.inversia.ui.Format
import app.inversia.ui.Load
import app.inversia.ui.UiState
import app.inversia.ui.components.LinkButton
import app.inversia.ui.components.ListPanel
import app.inversia.ui.components.ListRow
import app.inversia.ui.components.Loading
import app.inversia.ui.components.Notice
import app.inversia.ui.components.Panel
import app.inversia.ui.components.RowDivider
import app.inversia.ui.components.SecondaryButton
import app.inversia.ui.components.SectionTitle
import app.inversia.ui.valueOrNull

@Composable
fun ActivityScreen(ui: UiState, onRefresh: () -> Unit, onCancel: (Order) -> Unit) {
    PullToRefreshBox(ui.refreshing, onRefresh, Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("Actividad", Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            val sources = listOf(ui.orders, ui.cryptoOrders)
            // Una cuenta sin conectar no es un error; una que no responde, sí.
            sources.filterIsInstance<Load.Failed>().filter { !it.needsKeys }.map { it.message }.distinct().forEach {
                Notice(it, Modifier.padding(bottom = 12.dp), isError = true) { SecondaryButton("Reintentar", onRefresh) }
            }
            val orders = sources.flatMap { it.valueOrNull.orEmpty() }.sortedByDescending { it.submittedAt }
            val (open, closed) = orders.partition { it.isOpen }
            if (orders.isEmpty()) {
                if (sources.any { it == Load.Loading }) Loading("Cargando tus órdenes…") else Notice("Aquí verás cada compra y cada venta.")
            }
            if (open.isNotEmpty()) {
                SectionTitle("En espera")
                ListPanel {
                    open.forEachIndexed { i, order ->
                        if (i > 0) RowDivider()
                        OrderRow(order)
                        LinkButton("Cancelar orden", { onCancel(order) })
                    }
                }
            }
            if (closed.isNotEmpty()) {
                SectionTitle("Terminadas")
                ListPanel {
                    closed.forEachIndexed { i, order ->
                        if (i > 0) RowDivider()
                        OrderRow(order)
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun OrderRow(o: Order) {
    val name = Catalog.instrument(o.symbol)?.name ?: Format.symbol(o.symbol)
    val state = when (o.state) {
        OrderState.EN_ESPERA -> "Esperando que se ejecute"
        OrderState.PARCIAL -> "Ejecutada en parte"
        OrderState.COMPLETADA -> "Completada"
        OrderState.CANCELADA -> "Cancelada"
        OrderState.RECHAZADA -> "Rechazada por el bróker"
    }
    val shares = if (o.filledQty.signum() > 0) " · ${Format.units(o.symbol, o.filledQty)}" else ""
    ListRow(
        title = "${if (o.side == Side.COMPRAR) "Compra de" else "Venta de"} $name",
        subtitle = Format.isoDay(o.submittedAt) + (if (o.state == OrderState.COMPLETADA) "" else " · $state") + shares,
        value = orderAmount(o),
    )
}

/** Lo ejecutado si ya hubo ejecución; si no, lo pedido. */
internal fun orderAmount(o: Order): String? = when {
    o.filledQty.signum() > 0 && o.filledValue != null -> Format.usd(o.filledValue!!)
    o.notional != null -> Format.usd(o.notional)
    o.qty != null -> Format.units(o.symbol, o.qty)
    else -> null
}
