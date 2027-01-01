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
import androidx.compose.material3.TextButton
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
import app.inversia.ui.components.ListPanel
import app.inversia.ui.components.ListRow
import app.inversia.ui.components.Loading
import app.inversia.ui.components.Notice
import app.inversia.ui.components.Panel
import app.inversia.ui.components.RowDivider
import app.inversia.ui.components.SecondaryButton
import app.inversia.ui.components.SectionTitle

@Composable
fun ActivityScreen(ui: UiState, onRefresh: () -> Unit, onCancel: (String) -> Unit) {
    PullToRefreshBox(ui.refreshing, onRefresh, Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("Actividad", Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            when (val o = ui.orders) {
                Load.Loading -> Loading("Cargando tus órdenes…")
                is Load.Failed -> {
                    Notice(o.message, isError = true)
                    Spacer(Modifier.height(12.dp))
                    SecondaryButton("Reintentar", onRefresh)
                }
                is Load.Ready -> {
                    val (open, closed) = o.value.partition { it.isOpen }
                    if (o.value.isEmpty()) Notice("Aquí verás cada compra y cada venta.")
                    if (open.isNotEmpty()) {
                        SectionTitle("En espera")
                        ListPanel {
                            open.forEachIndexed { i, order ->
                                if (i > 0) RowDivider()
                                OrderRow(order)
                                TextButton({ onCancel(order.id) }) { Text("Cancelar orden") }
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
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun OrderRow(o: Order) {
    val name = Catalog.instrument(o.symbol)?.name ?: o.symbol
    val state = when (o.state) {
        OrderState.EN_ESPERA -> "Esperando que se ejecute"
        OrderState.PARCIAL -> "Ejecutada en parte"
        OrderState.COMPLETADA -> "Completada"
        OrderState.CANCELADA -> "Cancelada"
        OrderState.RECHAZADA -> "Rechazada por el bróker"
    }
    val shares = if (o.filledQty.signum() > 0) " · ${Format.shares(o.filledQty)}" else ""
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
    o.qty != null -> Format.shares(o.qty)
    else -> null
}
