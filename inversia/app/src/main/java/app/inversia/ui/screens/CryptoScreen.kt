package app.inversia.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.inversia.core.Crypto
import app.inversia.core.Mode
import app.inversia.core.Position
import app.inversia.ui.Format
import app.inversia.ui.Load
import app.inversia.ui.Portfolio
import app.inversia.ui.UiState
import app.inversia.ui.components.LinkButton
import app.inversia.ui.components.ListPanel
import app.inversia.ui.components.ListRow
import app.inversia.ui.components.Loading
import app.inversia.ui.components.Notice
import app.inversia.ui.components.Panel
import app.inversia.ui.components.PrimaryButton
import app.inversia.ui.components.RowDivider
import app.inversia.ui.components.SecondaryButton
import app.inversia.ui.components.SectionTitle

@Composable
fun CryptoScreen(
    ui: UiState,
    mode: Mode,
    onRefresh: () -> Unit,
    onDeposit: () -> Unit,
    onConnect: () -> Unit,
    onCoin: (String) -> Unit,
    onOpenLink: (String) -> Unit,
) {
    PullToRefreshBox(ui.refreshing, onRefresh, Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("Criptomonedas", Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            when (val c = ui.crypto) {
                Load.Loading -> Loading("Cargando tus monedas…")
                is Load.Failed -> if (c.needsKeys) NoAccount(c.message, onConnect) else {
                    Notice(c.message, isError = true)
                    Spacer(Modifier.height(12.dp))
                    SecondaryButton("Reintentar", onRefresh)
                }
                is Load.Ready -> Wallet(c.value, mode, onDeposit, onCoin)
            }

            SectionTitle("Monedas")
            // Si falló toda la cuenta, arriba ya se explicó.
            if (ui.coinPricesError != null && (ui.crypto as? Load.Failed)?.needsKeys != false) {
                val old = Crypto.symbols.any { it in ui.quotes }
                Notice(if (old) "${ui.coinPricesError} Estos precios son de hace un rato." else "${ui.coinPricesError} Por eso no ves los precios.", isError = true)
                Spacer(Modifier.height(12.dp))
            }
            ListPanel {
                Crypto.theme.instruments.forEachIndexed { i, coin ->
                    if (i > 0) RowDivider()
                    val q = ui.quotes[coin.symbol]
                    ListRow(
                        coin.name, coin.what,
                        value = q?.let { Format.price(it.price) },
                        delta = q?.let { Format.pctSigned(it.changePct) },
                        deltaUp = q?.changePct?.takeIf { it != 0.0 }?.let { it > 0 },
                        onClick = { onCoin(coin.symbol) },
                    )
                }
            }
            if (mode != Mode.EJEMPLO) {
                Text(
                    "Precios de Kraken. El cambio del día cuenta desde las 7:00 p. m. de Panamá.",
                    Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(24.dp))
            Risks(listOf(Crypto.theme.whatCanGoWrong))

            SectionTitle("Cómo están protegidas")
            Panel {
                Text(
                    "Tus monedas quedan en tu propia cuenta de Kraken, no en el teléfono. Desde esta app se compran y se venden, pero no se pueden " +
                        "enviar a otra dirección: quien te robe el teléfono no puede llevárselas desde aquí.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Para enviar o recibir monedas, hazlo en la app de Kraken. Desconfía de quien te pida enviarlas: un envío no se puede deshacer.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (mode == Mode.REAL) LinkButton("Abrir Kraken", { onOpenLink(Links.KRAKEN) })
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun NoAccount(message: String, onConnect: () -> Unit) {
    Panel {
        Text(message, style = MaterialTheme.typography.bodyLarge)
        Text(
            "Kraken es una casa de cambio que atiende a Panamá. Alpaca, donde compras acciones, no ofrece criptomonedas aquí.",
            Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        PrimaryButton("Conectar Kraken", onConnect, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Wallet(wallet: Portfolio, mode: Mode, onDeposit: () -> Unit, onCoin: (String) -> Unit) {
    val account = wallet.account
    Text(Format.usd(account.equity), style = MaterialTheme.typography.displayMedium)
    DayChange(account)
    Spacer(Modifier.height(20.dp))
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Listo para comprar monedas", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Format.usd(account.cashToInvest), style = MaterialTheme.typography.headlineMedium)
            }
            SecondaryButton(if (mode == Mode.REAL) "Depositar" else "Agregar", onDeposit)
        }
    }
    if (wallet.positions.isNotEmpty()) {
        SectionTitle("Lo que tienes")
        ListPanel {
            wallet.positions.forEachIndexed { i, p ->
                if (i > 0) RowDivider()
                HoldingRow(p) { onCoin(p.symbol) }
            }
        }
    }
}

@Composable
fun HoldingRow(p: Position, onClick: (() -> Unit)? = null) {
    ListRow(
        title = app.inversia.core.Catalog.instrument(p.symbol)?.name ?: Format.symbol(p.symbol),
        subtitle = (if (p.symbol.endsWith(Crypto.SUFFIX)) "" else "${p.symbol} · ") + Format.units(p.symbol, p.qty),
        value = Format.usd(p.marketValue),
        delta = if (p.costKnown) "${Format.usdSigned(p.gain)} (${Format.pctSigned(p.gainPct)})" else null,
        deltaUp = p.gain.signum().takeIf { it != 0 }?.let { it > 0 },
        onClick = onClick,
    )
}
