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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.inversia.core.Catalog
import app.inversia.core.Crypto
import app.inversia.core.Kind
import app.inversia.core.Position
import app.inversia.core.Quote
import app.inversia.core.Theme
import app.inversia.core.ThemeId
import app.inversia.ui.DetailUi
import app.inversia.ui.ExploreUi
import app.inversia.ui.Format
import app.inversia.ui.Load
import app.inversia.ui.components.Delta
import app.inversia.ui.components.Segments
import app.inversia.ui.components.ListPanel
import app.inversia.ui.components.ListRow
import app.inversia.ui.components.Loading
import app.inversia.ui.components.Notice
import app.inversia.ui.components.Panel
import app.inversia.ui.components.PrimaryButton
import app.inversia.ui.components.RowDivider
import app.inversia.ui.components.SecondaryButton
import app.inversia.ui.components.SectionTitle
import app.inversia.ui.components.ValueChart
import java.math.BigDecimal
import java.text.Normalizer

@Composable
fun ExploreScreen(
    explore: ExploreUi,
    hasAi: Boolean,
    onSearch: (String) -> Unit,
    onAsk: () -> Unit,
    onConnectAi: () -> Unit,
    onTheme: (ThemeId) -> Unit,
    onAsset: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Text("Explorar", Modifier.padding(top = 20.dp, bottom = 12.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = explore.query, onValueChange = onSearch, modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("Empresa o concepto: robots, litio…") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = {
                if (explore.query.isNotEmpty()) IconButton({ onSearch("") }) { Icon(Icons.Outlined.Close, "Borrar búsqueda") }
            },
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        )
        val query = explore.query.trim()
        val all = Catalog.themes + Crypto.theme
        val themes = if (query.isEmpty()) all else all.filter { it.matches(query) }

        if (query.isNotEmpty()) SearchResults(explore, query, hasAi, onAsk, onConnectAi, onAsset)
        if (themes.isNotEmpty()) {
            SectionTitle(if (query.isEmpty()) "Temas para el largo plazo" else "Temas")
            ListPanel {
                themes.forEachIndexed { i, t ->
                    if (i > 0) RowDivider()
                    ListRow(t.title, t.tagline, onClick = { onTheme(t.id) })
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun SearchResults(explore: ExploreUi, query: String, hasAi: Boolean, onAsk: () -> Unit, onConnectAi: () -> Unit, onAsset: (String) -> Unit) {
    Spacer(Modifier.height(12.dp))
    if (explore.searching) LinearProgressIndicator(Modifier.fillMaxWidth())
    explore.error?.let { Notice(it, isError = true) }

    val idea = explore.idea
    if (explore.asking) {
        Loading("Claude busca en qué se puede invertir sobre «${explore.ideaTopic}»…")
    } else if (idea != null) {
        SectionTitle("«${explore.ideaTopic}», según Claude")
        Panel {
            Text(idea.explanation, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(14.dp))
            Risks(listOf(idea.risk))
            Spacer(Modifier.height(8.dp))
            if (idea.assets.isEmpty()) {
                Text("No encontré nada sobre esto que puedas comprar en tu bróker.", style = MaterialTheme.typography.bodyMedium)
            }
            idea.assets.forEach { a ->
                RowDivider()
                ListRow("${a.symbol} · ${if (a.isFund) "fondo" else "empresa"}", a.what, onClick = { onAsset(a.symbol) })
            }
        }
    } else {
        Panel(Modifier.padding(top = 4.dp)) {
            Text("¿Cómo invertir en «$query»?", style = MaterialTheme.typography.titleMedium)
            Text(
                if (hasAi) "Claude busca qué fondos y empresas ganan dinero con esto." else "Con tu clave de Claude, la IA encuentra fondos y empresas para cualquier concepto.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            SecondaryButton(if (hasAi) "Preguntar a la IA" else "Conectar la IA", if (hasAi) onAsk else onConnectAi)
        }
    }

    if (explore.results.isNotEmpty()) {
        SectionTitle("Para comprar")
        ListPanel {
            explore.results.take(12).forEachIndexed { i, a ->
                if (i > 0) RowDivider()
                ListRow(a.name, Format.symbol(a.symbol), onClick = { onAsset(a.symbol) })
            }
        }
    }
}

private fun String.plain() = Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

internal fun Theme.matches(query: String): Boolean {
    val q = query.plain().trim().removeSuffix("s")
    if (q.length < 3) return false
    return (listOf(title, tagline, why) + instruments.flatMap { listOf(it.name, it.what) }).any { q in it.plain() }
}

@Composable
fun BackHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 8.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Volver") }
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
fun ThemeScreen(theme: Theme, quotes: Map<String, Quote>, onBack: () -> Unit, onAsset: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        BackHeader(theme.title, onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(8.dp))
            Text(theme.why, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(16.dp))
            Risks(listOf(theme.whatCanGoWrong))
            listOf(Kind.FONDO to "Fondos: muchas empresas a la vez", Kind.EMPRESA to "Empresas sueltas: más riesgo").forEach { (kind, title) ->
                val items = theme.instruments.filter { it.kind == kind }
                if (items.isNotEmpty()) {
                    SectionTitle(title)
                    ListPanel {
                        items.forEachIndexed { i, a ->
                            if (i > 0) RowDivider()
                            val q = quotes[a.symbol]
                            ListRow(
                                a.name, a.what,
                                value = q?.let { Format.usd(it.price) },
                                delta = q?.let { Format.pctSigned(it.changePct) },
                                deltaUp = q?.changePct?.takeIf { it != 0.0 }?.let { it > 0 },
                                onClick = { onAsset(a.symbol) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

private enum class PriceRange(val label: String, val weeks: Int) { ANIO("1 año", 52), CINCO("5 años", 260), DIEZ("10 años", 520) }

@Composable
fun AssetScreen(
    detail: DetailUi,
    held: Position?,
    invented: Boolean,
    onBack: () -> Unit,
    onBuy: () -> Unit,
    onSell: () -> Unit,
) {
    var range by rememberSaveable { mutableStateOf(PriceRange.CINCO) }
    Column(Modifier.fillMaxSize()) {
        BackHeader(Format.symbol(detail.symbol), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text(detail.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            detail.quote?.let { q ->
                Text(Format.price(q.price), style = MaterialTheme.typography.displayMedium)
                Delta("${Format.pctSigned(q.changePct)} hoy", q.changePct.takeIf { it != 0.0 }?.let { it > 0 })
            }
            detail.what?.let { Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge) }
            Spacer(Modifier.height(20.dp))
            when (val p = detail.prices) {
                Load.Loading -> Loading("Cargando precios…")
                is Load.Failed -> Notice(p.message, isError = true)
                is Load.Ready -> {
                    ValueChart(p.value.takeLast(range.weeks + 1))
                    Spacer(Modifier.height(12.dp))
                    Segments(PriceRange.entries.map { it.label }, range.ordinal, { range = PriceRange.entries[it] })
                }
            }
            if (held != null) {
                SectionTitle("Lo que tienes")
                ListPanel {
                    ListRow(
                        Format.units(held.symbol, held.qty),
                        if (held.costKnown) "Pagaste ${Format.usd(held.costBasis)}" else "Kraken no informa cuánto pagaste",
                        value = Format.usd(held.marketValue),
                        delta = if (held.costKnown) "${Format.usdSigned(held.gain)} (${Format.pctSigned(held.gainPct)})" else null,
                        deltaUp = held.gain.signum().takeIf { it != 0 }?.let { it > 0 },
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            if (detail.estimates.isNotEmpty()) {
                Panel { EstimatePanel(detail.symbol, BigDecimal(100).toDouble(), detail.estimates, detail.past, invented) }
            } else if (detail.prices is Load.Ready) {
                Notice("Tiene menos de un año de precios. No hay historia suficiente para estimar nada con honestidad.")
            }
            Catalog.themeOf(detail.symbol)?.let {
                Spacer(Modifier.height(20.dp))
                Risks(listOf(it.whatCanGoWrong))
            }
            Spacer(Modifier.height(24.dp))
        }
        Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("Comprar", onBuy, Modifier.weight(1f))
            if (held != null) SecondaryButton("Vender", onSell, Modifier.weight(1f))
        }
    }
}
