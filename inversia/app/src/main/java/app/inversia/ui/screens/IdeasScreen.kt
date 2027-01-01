package app.inversia.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.inversia.core.AssetClass
import app.inversia.core.Estimate
import app.inversia.core.Horizon
import app.inversia.core.Mode
import app.inversia.core.PastFacts
import app.inversia.core.Proposal
import app.inversia.core.ProposalStatus
import app.inversia.core.Side
import app.inversia.ui.Format
import app.inversia.ui.UiState
import app.inversia.ui.components.LinkButton
import app.inversia.ui.components.ListPanel
import app.inversia.ui.components.ListRow
import app.inversia.ui.components.Loading
import app.inversia.ui.components.Notice
import app.inversia.ui.components.OutcomeRange
import app.inversia.ui.components.Panel
import app.inversia.ui.components.PrimaryButton
import app.inversia.ui.components.RowDivider
import app.inversia.ui.components.SecondaryButton
import app.inversia.ui.components.SectionTitle
import app.inversia.ui.components.Segments

private const val STALE_MILLIS = 3 * 24 * 60 * 60 * 1000L

@Composable
fun IdeasScreen(
    ui: UiState,
    proposals: List<Proposal>,
    note: String?,
    usesAi: Boolean,
    onReview: () -> Unit,
    onApprove: (Proposal) -> Unit,
    onApproveAll: (List<Proposal>) -> Unit,
    onDiscard: (String) -> Unit,
    onConnectAi: () -> Unit,
    onAsset: (String) -> Unit,
    now: Long = System.currentTimeMillis(),
) {
    val pending = proposals.filter { it.status == ProposalStatus.PENDIENTE }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Text("Ideas para ti", Modifier.padding(top = 20.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        Text(
            "Nada se compra ni se vende hasta que lo apruebes.", Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))

        if (ui.reviewing) {
            Loading(
                if (usesAi) "Claude está revisando tu cartera y las noticias. Puede tardar un par de minutos." else "Comparando tu cartera con tu plan…",
            )
        } else {
            ui.reviewError?.let { Notice(it, Modifier.padding(bottom = 12.dp), isError = true) }
            if (pending.isEmpty()) {
                Notice(note ?: "Pide una revisión y te diré en qué conviene invertir según tu plan, cuánto y por qué.")
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Revisar mi cartera", onReview, Modifier.fillMaxWidth())
            } else {
                note?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                Spacer(Modifier.height(16.dp))
                if (now - pending.minOf { it.createdAtMillis } > STALE_MILLIS) {
                    Notice("Estas ideas son del ${Format.millisDay(pending.first().createdAtMillis)}. Los precios ya cambiaron: conviene pedir una revisión nueva.", Modifier.padding(bottom = 12.dp))
                }
                if (pending.size > 1) {
                    PrimaryButton("Aprobar las ${pending.size} ideas", { onApproveAll(pending) }, Modifier.fillMaxWidth().padding(bottom = 16.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    pending.forEach { p -> ProposalCard(p, { onApprove(p) }, { onDiscard(p.id) }, { onAsset(p.symbol) }) }
                }
                Spacer(Modifier.height(16.dp))
                SecondaryButton("Pedir otra revisión", onReview, Modifier.fillMaxWidth())
            }
        }

        if (!usesAi && !ui.reviewing) {
            Spacer(Modifier.height(16.dp))
            Notice("Ahora mismo las ideas salen de reglas fijas: reparten tu dinero según tu perfil. Con tu clave de Claude, la IA también lee noticias y elige entre más opciones.") {
                LinkButton("Conectar la IA", onConnectAi)
            }
        }

        val past = proposals.filter { it.status != ProposalStatus.PENDIENTE }.take(10)
        if (past.isNotEmpty()) {
            SectionTitle("Lo que ya decidiste")
            ListPanel {
                past.forEachIndexed { i, p ->
                    if (i > 0) RowDivider()
                    ListRow(
                        title = "${if (p.side == Side.COMPRAR) "Invertir en" else "Vender"} ${p.name}",
                        subtitle = Format.millisDay(p.createdAtMillis),
                        value = Format.usd(p.amount),
                        delta = if (p.status == ProposalStatus.APROBADA) "Aprobada" else "Descartada",
                    )
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
fun ProposalCard(p: Proposal, onApprove: () -> Unit, onDiscard: () -> Unit, onAsset: () -> Unit) {
    val buying = p.side == Side.COMPRAR
    Panel {
        Text(
            if (p.fromAi) "Idea de Claude" else "Según las reglas de tu plan",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "${if (buying) "Invertir" else "Vender"} ${Format.usd(p.amount)} ${if (buying) "en" else "de"} ${p.name}",
            Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.height(10.dp))
        Text(p.reason, style = MaterialTheme.typography.bodyLarge)

        if (buying && p.estimates.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            EstimatePanel(p.symbol, p.amount.toDouble(), p.estimates, p.past, p.mode == Mode.EJEMPLO)
        }
        if (p.risks.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Risks(p.risks)
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(if (buying) "Aprobar" else "Aprobar venta", onApprove, Modifier.weight(1f))
            SecondaryButton("Ahora no", onDiscard, Modifier.weight(1f))
        }
        TextButton(onAsset, Modifier.align(Alignment.CenterHorizontally)) { Text("Ver ${Format.symbol(p.symbol)} en detalle") }
    }
}

@Composable
fun Risks(risks: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Qué puede salir mal", style = MaterialTheme.typography.titleMedium)
        risks.forEach { r ->
            Row {
                Icon(Icons.Outlined.WarningAmber, null, Modifier.padding(top = 2.dp).size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Text(r, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** "¿Cuánto podría ganar?" contestado con un rango, sus supuestos y lo que pasó antes. */
@Composable
fun EstimatePanel(symbol: String, amount: Double, estimates: List<Estimate>, past: PastFacts?, invented: Boolean) {
    var horizon by rememberSaveable(symbol) { mutableStateOf(Horizon.TRES_MESES) }
    val estimate = estimates.firstOrNull { it.horizon == horizon } ?: return
    Text("Si inviertes ${Format.usd(amount)}, ¿cuánto podrías tener?", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(10.dp))
    Segments(Horizon.entries.map { "En ${it.label}" }, horizon.ordinal, { horizon = Horizon.entries[it] })
    Spacer(Modifier.height(16.dp))
    OutcomeRange(amount, estimate)
    Spacer(Modifier.height(10.dp))
    val assumes = when (val kind = AssetClass.of(symbol)) {
        AssetClass.CRIPTO -> "Supone que es igual de probable que suba o que baje, porque una moneda no produce ganancias propias, y usa "
        else -> "Supone un crecimiento promedio de ${Format.pct(kind.growth)} al año y usa "
    }
    Text(
        "Es una estimación, no una promesa: 2 de cada 10 veces quedaría fuera de ese rango. " + assumes +
            "cuánto se ha movido su precio${if (invented) " (aquí, precios inventados)" else ""}.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    past?.let {
        Spacer(Modifier.height(12.dp))
        Text(pastText(it, invented), style = MaterialTheme.typography.bodyMedium)
    }
}

fun pastText(past: PastFacts, invented: Boolean): String = buildString {
    val years = Math.round(past.years).coerceAtLeast(1)
    append(if (invented) "En la historia inventada de este ejemplo ($years años), " else if (years == 1L) "En el último año, " else "En los últimos $years años, ")
    append("su peor caída fue de ${Format.pct(-past.worstDrop)}.")
    val winning = past.winningYearsOfTen
    val worst = past.worstYear
    if (winning != null && worst != null) {
        append(" Quien la tuvo durante un año ganó $winning de cada 10 veces")
        append(if (worst < 0) "; en el peor caso perdió ${Format.pct(-worst)}." else ".")
    }
}
