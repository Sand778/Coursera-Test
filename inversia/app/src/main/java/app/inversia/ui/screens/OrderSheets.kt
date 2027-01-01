package app.inversia.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.inversia.core.Market
import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.core.OrderState
import app.inversia.core.Side
import app.inversia.ui.BatchLine
import app.inversia.ui.BatchUi
import app.inversia.ui.Format
import app.inversia.ui.OrderUi
import app.inversia.ui.components.ListRow
import app.inversia.ui.components.Loading
import app.inversia.ui.components.ModeStrip
import app.inversia.ui.components.Notice
import app.inversia.ui.components.PrimaryButton
import app.inversia.ui.components.RowDivider
import app.inversia.ui.components.SecondaryButton
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun OrderSheet(
    order: OrderUi,
    mode: Mode,
    onAmount: (String) -> Unit,
    onPrepare: () -> Unit,
    onEdit: () -> Unit,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        ModeStrip(mode)
        Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            when {
                order.done != null -> OrderDone(order.done, order.name, onClose)
                order.prepared != null -> ConfirmOrder(order, onEdit, onConfirm, onClose)
                order.busy -> Loading("Consultando el precio de ${Format.symbol(order.symbol)}…")
                else -> ChooseAmount(order, onAmount, onPrepare)
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String) =
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

@Composable
private fun ChooseAmount(order: OrderUi, onAmount: (String) -> Unit, onPrepare: () -> Unit) {
    val buying = order.side == Side.COMPRAR
    SheetTitle("${if (buying) "Comprar" else "Vender"} ${order.name}")
    order.limit?.let {
        Text(
            if (buying) "Tienes ${Format.usd(it)} listos para invertir" else "Tienes ${Format.usd(it)} en ${Format.symbol(order.symbol)}",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(16.dp))
    OutlinedTextField(
        value = order.amountText, onValueChange = onAmount, modifier = Modifier.fillMaxWidth(), singleLine = true,
        label = { Text("Monto en dólares") }, prefix = { Text("$") }, textStyle = MaterialTheme.typography.headlineMedium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        shape = MaterialTheme.shapes.medium,
    )
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (buying) {
            listOf("10", "25", "50", "100").forEach { v -> AssistChip({ onAmount(v) }, { Text("$$v") }) }
        } else {
            val limit = order.limit
            if (limit != null) {
                listOf("Una cuarta parte" to "0.25", "La mitad" to "0.50", "Todo" to "1").forEach { (label, f) ->
                    AssistChip({ onAmount((limit * BigDecimal(f)).setScale(2, RoundingMode.HALF_UP).toPlainString()) }, { Text(label) })
                }
            }
        }
    }
    order.error?.let { Notice(it, Modifier.padding(top = 14.dp), isError = true) }
    Spacer(Modifier.height(20.dp))
    PrimaryButton("Continuar", onPrepare, Modifier.fillMaxWidth(), enabled = order.amount != null)
}

@Composable
private fun ConfirmOrder(order: OrderUi, onEdit: () -> Unit, onConfirm: () -> Unit, onClose: () -> Unit) {
    val p = order.prepared!!
    val buying = order.side == Side.COMPRAR
    val verb = if (buying) "Comprar" else "Vender"
    SheetTitle(if (buying) "Confirma tu compra" else "Confirma tu venta")
    Spacer(Modifier.height(12.dp))
    val code = Format.symbol(order.symbol)
    val coin = p.market == Market.CRIPTO
    ListRow(p.name, if (coin && buying) "$code · comisión incluida" else code, value = Format.usd(p.approxAmount))
    RowDivider()
    ListRow("Cantidad", "Aproximada, al precio de ahora", value = Format.units(order.symbol, p.approxShares))
    RowDivider()
    ListRow(if (coin) "Precio de 1 $code" else "Precio por acción", "Puede moverse un poco antes de ejecutarse", value = Format.price(p.price.toDouble()))
    p.fee?.let {
        RowDivider()
        ListRow("Comisión", if (buying) "De Kraken, ya sumada al total" else "De Kraken, se resta de lo que recibes", value = Format.usd(it))
    }
    Spacer(Modifier.height(14.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        p.note?.let { Notice(it) }
        if (p.closesPosition) Notice("Vas a vender todo lo que tienes de $code.")
        if (coin) Notice("Si el precio se mueve más de 1 % antes de ejecutarse, no se ${if (buying) "compra" else "vende"} nada.")
        if (!p.marketOpen) {
            val opens = p.nextOpen?.let(Format::isoMoment)?.let { " el $it" }.orEmpty()
            Notice("La bolsa está cerrada. La orden queda en espera y se ejecuta al abrir$opens, al precio de ese momento, que puede ser distinto.")
        }
        if (p.mode == Mode.REAL && buying) Notice("Usas dinero real. Puede bajar de valor y no hay garantía de recuperarlo.")
        order.error?.let { Notice(it, isError = true) }
    }
    Spacer(Modifier.height(20.dp))
    PrimaryButton(
        if (order.uncertain) "Reintentar la misma orden" else "$verb ${Format.usd(p.approxAmount)} de $code",
        onConfirm, Modifier.fillMaxWidth(), busy = order.busy,
    )
    Spacer(Modifier.height(8.dp))
    if (order.uncertain) {
        SecondaryButton("Cerrar y mirar en Actividad", onClose, Modifier.fillMaxWidth(), enabled = !order.busy)
    } else {
        SecondaryButton("Cambiar el monto", onEdit, Modifier.fillMaxWidth(), enabled = !order.busy)
    }
}

@Composable
private fun OrderDone(done: Order, name: String, onClose: () -> Unit) {
    val buying = done.side == Side.COMPRAR
    val failed = done.state == OrderState.RECHAZADA || done.state == OrderState.CANCELADA
    val filled = done.state == OrderState.COMPLETADA
    val moved = done.state == OrderState.CANCELADA && Market.of(done.symbol) == Market.CRIPTO
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            if (failed) Icons.Outlined.ErrorOutline else if (filled) Icons.Outlined.CheckCircle else Icons.Outlined.Schedule,
            null, Modifier.size(48.dp),
            tint = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(12.dp))
        val title = when {
            failed && moved -> "El precio se movió demasiado"
            failed -> "El bróker no aceptó la orden"
            filled && buying -> "Ya lo compraste"
            filled -> "Ya lo vendiste"
            else -> "Orden enviada"
        }
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        val amount = orderAmount(done)?.let { "$it de " }.orEmpty()
        Text(
            when {
                failed -> "No se ${if (buying) "compró" else "vendió"} nada de $name. Pide otra revisión o inténtalo de nuevo."
                filled -> "$amount$name."
                else -> "$amount$name. Puedes seguirla o cancelarla en Actividad mientras no se ejecute."
            },
            style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
        )
    }
    Spacer(Modifier.height(24.dp))
    PrimaryButton("Listo", onClose, Modifier.fillMaxWidth())
}

@Composable
fun BatchSheet(batch: BatchUi, mode: Mode, onConfirm: () -> Unit, onClose: () -> Unit) {
    val ready = batch.lines.filter { it.prepared != null }
    val preparing = batch.busy && ready.isEmpty()
    fun total(side: Side) = ready.filter { it.proposal.side == side }.sumOf { it.prepared!!.approxAmount }
    val buys = total(Side.COMPRAR)
    val sells = total(Side.VENDER)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        ModeStrip(mode)
        Column(Modifier.padding(20.dp)) {
            if (preparing) {
                Loading("Consultando precios…")
                return@Column
            }
            val sent = batch.lines.count { it.done != null }
            SheetTitle(if (batch.finished) "Se enviaron $sent de ${batch.lines.size} órdenes" else "Confirma ${ready.size} órdenes")
            Spacer(Modifier.height(8.dp))
            batch.lines.forEachIndexed { i, line ->
                if (i > 0) RowDivider()
                ListRow(
                    "${if (line.proposal.side == Side.COMPRAR) "Comprar" else "Vender"} ${line.proposal.name}",
                    lineStatus(line, batch.busy, batch.finished),
                    value = Format.usd(line.prepared?.approxAmount ?: line.proposal.amount),
                )
            }
            Spacer(Modifier.height(14.dp))
            if (batch.finished) {
                PrimaryButton("Listo", onClose, Modifier.fillMaxWidth())
                return@Column
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (ready.any { !it.prepared!!.marketOpen }) Notice("La bolsa está cerrada. Las órdenes se ejecutan al abrir, al precio de ese momento.")
                if (mode == Mode.REAL && buys.signum() > 0) Notice("Usas dinero real. Puede bajar de valor y no hay garantía de recuperarlo.")
            }
            Spacer(Modifier.height(20.dp))
            val label = when {
                ready.isEmpty() -> "No hay nada que enviar"
                sells.signum() == 0 -> "Comprar ${Format.usd(buys)} en total"
                buys.signum() == 0 -> "Vender ${Format.usd(sells)} en total"
                else -> "Vender ${Format.usd(sells)} y comprar ${Format.usd(buys)}"
            }
            PrimaryButton(label, onConfirm, Modifier.fillMaxWidth(), enabled = ready.isNotEmpty(), busy = batch.busy)
            TextButton(onClose, Modifier.align(Alignment.CenterHorizontally), enabled = !batch.busy) { Text("Cancelar") }
        }
    }
}

private fun lineStatus(line: BatchLine, busy: Boolean, finished: Boolean): String {
    val state = line.done?.state
    return when {
        state == OrderState.RECHAZADA || state == OrderState.CANCELADA -> "El bróker no la aceptó"
        state == OrderState.COMPLETADA -> "Completada"
        state != null -> "Enviada, esperando que se ejecute"
        line.error != null -> line.error
        busy && !finished -> "Enviando…"
        else -> line.prepared?.let { "${Format.symbol(line.proposal.symbol)} · ${Format.units(line.proposal.symbol, it.approxShares)}" } ?: Format.symbol(line.proposal.symbol)
    }
}
