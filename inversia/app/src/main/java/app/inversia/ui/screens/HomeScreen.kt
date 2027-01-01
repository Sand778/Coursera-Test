package app.inversia.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.inversia.core.Account
import app.inversia.core.Catalog
import app.inversia.core.HistoryRange
import app.inversia.core.Mode
import app.inversia.core.Planner
import app.inversia.core.Position
import app.inversia.core.ThemeId
import app.inversia.core.ValuePoint
import app.inversia.data.Settings
import app.inversia.ui.Format
import app.inversia.ui.Load
import app.inversia.ui.Portfolio
import app.inversia.ui.UiState
import app.inversia.ui.combined
import app.inversia.ui.valueOrNull
import app.inversia.ui.components.Delta
import app.inversia.ui.components.Segments
import app.inversia.ui.components.ListPanel
import app.inversia.ui.components.ListRow
import app.inversia.ui.components.Loading
import app.inversia.ui.components.Notice
import app.inversia.ui.components.Panel
import app.inversia.ui.components.PlanMeter
import app.inversia.ui.components.PrimaryButton
import app.inversia.ui.components.RowDivider
import app.inversia.ui.components.SecondaryButton
import app.inversia.ui.components.SectionTitle
import app.inversia.ui.components.ValueChart

@Composable
fun HomeScreen(
    ui: UiState,
    settings: Settings,
    pendingIdeas: Int,
    onRefresh: () -> Unit,
    onRange: (HistoryRange) -> Unit,
    onDeposit: () -> Unit,
    onIdeas: () -> Unit,
    onExplore: () -> Unit,
    onAsset: (String) -> Unit,
    onSettings: () -> Unit,
    onConnect: () -> Unit,
    onCrypto: () -> Unit,
) {
    PullToRefreshBox(isRefreshing = ui.refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Tu dinero en total", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onSettings) { Icon(Icons.Outlined.Settings, contentDescription = "Ajustes") }
            }
            val stocks = ui.portfolio
            val coins = ui.crypto.valueOrNull?.account
            if (stocks == Load.Loading) {
                Loading("Cargando tu cartera…")
            } else {
                Total(listOfNotNull(stocks.valueOrNull?.account, coins))
                val split = coins != null && coins.equity.signum() > 0
                if (split) Split(stocks.valueOrNull?.account, coins, onCrypto)
                (ui.crypto as? Load.Failed)?.takeIf { !it.needsKeys }?.let { Notice("Falta sumar tus criptomonedas. ${it.message}", Modifier.padding(top = 12.dp)) }
                when (stocks) {
                    is Load.Failed -> {
                        Spacer(Modifier.height(16.dp))
                        Notice(stocks.message, isError = !stocks.needsKeys)
                        Spacer(Modifier.height(12.dp))
                        if (stocks.needsKeys) PrimaryButton("Conectar Alpaca", onConnect) else SecondaryButton("Reintentar", onRefresh)
                    }
                    is Load.Ready -> Content(stocks.value, split, ui, settings, pendingIdeas, onRange, onDeposit, onIdeas, onExplore, onAsset)
                    Load.Loading -> Unit
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Total(accounts: List<Account>) {
    val all = accounts.combined() ?: return
    Text(Format.usd(all.equity), style = MaterialTheme.typography.displayMedium)
    DayChange(all)
}

@Composable
private fun Split(stocks: Account?, coins: Account, onCrypto: () -> Unit) {
    Spacer(Modifier.height(14.dp))
    ListPanel {
        if (stocks != null) {
            ListRow("Bolsa", "Acciones, fondos y efectivo", value = Format.usd(stocks.equity))
            RowDivider()
        }
        ListRow("Criptomonedas", "Monedas y efectivo", value = Format.usd(coins.equity), onClick = onCrypto)
    }
}

@Composable
private fun Content(
    portfolio: Portfolio,
    split: Boolean,
    ui: UiState,
    settings: Settings,
    pendingIdeas: Int,
    onRange: (HistoryRange) -> Unit,
    onDeposit: () -> Unit,
    onIdeas: () -> Unit,
    onExplore: () -> Unit,
    onAsset: (String) -> Unit,
) {
    val account = portfolio.account
    if (account.blocked) {
        Spacer(Modifier.height(12.dp))
        Notice("Alpaca tiene tu cuenta bloqueada para operar. Entra a su página para ver qué falta.", isError = true)
    }
    if (account.equity.signum() > 0) {
        if (split) SectionTitle("Tu dinero en la bolsa") else Spacer(Modifier.height(20.dp))
        when (val c = ui.chart) {
            Load.Loading -> Loading("Cargando la gráfica…")
            is Load.Failed -> Notice(c.message)
            is Load.Ready -> ValueChart(remember(c.value, account.equity) { endingNow(c.value, account.equity.toDouble()) })
        }
        Spacer(Modifier.height(12.dp))
        Segments(HistoryRange.entries.map { it.label }, ui.range.ordinal, { onRange(HistoryRange.entries[it]) })
    }

    Spacer(Modifier.height(20.dp))
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (split) "Listo para invertir en la bolsa" else "Listo para invertir", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Format.usd(account.cashToInvest), style = MaterialTheme.typography.headlineMedium)
            }
            SecondaryButton(if (settings.mode == Mode.PRACTICA) "Sobre depósitos" else "Depositar", onDeposit)
        }
        if (account.pendingDeposits.signum() > 0) {
            Text("En camino: ${Format.usd(account.pendingDeposits)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(14.dp))
        val label = when (pendingIdeas) {
            0 -> "Pedir ideas para invertir"
            1 -> "Ver 1 idea que espera tu permiso"
            else -> "Ver $pendingIdeas ideas que esperan tu permiso"
        }
        PrimaryButton(label, onIdeas, Modifier.fillMaxWidth())
    }

    SectionTitle(if (split) "Lo que tienes en la bolsa" else "Lo que tienes")
    if (portfolio.positions.isEmpty()) {
        Notice("Todavía no tienes inversiones. Explora los temas o pide ideas para empezar.") {
            SecondaryButton("Explorar temas", onExplore)
        }
    } else {
        ListPanel {
            portfolio.positions.forEachIndexed { i, p ->
                if (i > 0) RowDivider()
                HoldingRow(p) { onAsset(p.symbol) }
            }
        }
        SectionTitle("Tu plan: ${settings.profile.label.lowercase()}")
        PlanPanel(portfolio.positions, settings)
    }
}

/** El bróker publica la historia con retraso; la línea debe terminar en el total que se lee arriba. */
internal fun endingNow(points: List<ValuePoint>, equity: Double, now: Long = System.currentTimeMillis() / 1000): List<ValuePoint> =
    points.dropLastWhile { it.epochSeconds / 86_400 >= now / 86_400 } + ValuePoint(now, equity)

@Composable
internal fun DayChange(account: Account) {
    val sign = account.dayChange.signum()
    Delta(
        "${Format.usdSigned(account.dayChange)} (${Format.pctSigned(account.dayChangePct)}) hoy",
        up = if (sign == 0) null else sign > 0,
    )
}

@Composable
private fun PlanPanel(positions: List<Position>, settings: Settings) {
    val t = Planner.targets(settings.profile)
    val total = positions.sumOf { it.marketValue }.toDouble()
    fun share(match: (ThemeId?) -> Boolean) =
        positions.filter { match(Catalog.themeOf(it.symbol)?.id) }.sumOf { it.marketValue }.toDouble() / total
    Panel {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PlanMeter("S&P 500 y mercado amplio", share { it == ThemeId.CORE }, t.core)
            if (t.bonds > 0) PlanMeter("Bonos", share { it == ThemeId.BONDS }, t.bonds)
            PlanMeter("Temas y empresas", share { it != ThemeId.CORE && it != ThemeId.BONDS }, t.satellites)
            Text(
                "La raya marca la meta de tu perfil. Las ideas te acercan a ella poco a poco.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
