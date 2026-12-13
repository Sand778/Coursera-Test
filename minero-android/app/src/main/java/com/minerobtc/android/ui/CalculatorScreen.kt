package com.minerobtc.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.minerobtc.android.core.Format
import com.minerobtc.android.core.Profitability
import com.minerobtc.android.service.AppState

/** Lee un número escrito con coma o punto decimal. */
internal fun parseNumber(text: String): Double? = text.trim().replace(" ", "").let { raw ->
    val normalized = if (raw.contains(',')) raw.replace(".", "").replace(',', '.') else raw
    normalized.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
}

internal fun editable(value: Double): String =
    if (value == Math.floor(value)) value.toLong().toString() else Format.decimal(value, 2).replace(".", "")

@Composable
fun CalculatorScreen(state: AppState, calc: CalculatorState, actions: MinerActions, contentPadding: PaddingValues) {
    val c = Tokens.colors
    val settings = state.settings
    LaunchedEffect(Unit) { actions.loadNetwork(false) }

    val measured = calc.benchmarkRate ?: state.engine.peakHashrate.takeIf { it > 0 }
    var rateText by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(measured) {
        if (measured != null && (rateText.isEmpty() || calc.benchmarkRate != null)) {
            rateText = Format.decimal(measured / 1000, 1).replace(".", "")
        }
    }
    var wattsText by rememberSaveable { mutableStateOf(editable(settings.watts)) }
    var priceText by rememberSaveable { mutableStateOf(editable(settings.pricePerKwh)) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard("Calculadora de rentabilidad", subtitle = "Con datos reales de la red de Bitcoin.") {
            OutlinedTextField(
                value = rateText,
                onValueChange = { rateText = it },
                label = { Text("Velocidad de tu teléfono (kH/s)") },
                supportingText = {
                    Text(
                        when {
                            calc.benchmarkRate != null -> "Medida ahora: ${Format.hashrate(calc.benchmarkRate)}"
                            state.engine.peakHashrate > 0 -> "Tu mejor velocidad minando: ${Format.hashrate(state.engine.peakHashrate)}"
                            else -> "Pulsa «Medir ahora» para saber la velocidad real de tu teléfono."
                        },
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = { actions.runBenchmark(settings.threads) },
                enabled = !calc.benchmarking && !state.engine.running,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (calc.benchmarking) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Midiendo durante 5 segundos…")
                } else {
                    Icon(Icons.Outlined.Speed, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.engine.running) "Detén la minería para medir" else "Medir ahora (${settings.threads} núcleos)")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = wattsText,
                    onValueChange = { text ->
                        wattsText = text
                        parseNumber(text)?.let { v -> actions.update { it.copy(watts = v.coerceIn(0.5, 5000.0)) } }
                    },
                    label = { Text("Consumo (W)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { text ->
                        priceText = text
                        parseNumber(text)?.let { v -> actions.update { it.copy(pricePerKwh = v.coerceIn(0.0, 100.0)) } }
                    },
                    label = { Text("Precio del kWh") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("USD" to "Dólares (USD)", "EUR" to "Euros (EUR)").forEachIndexed { i, (code, label) ->
                    SegmentedButton(
                        selected = settings.currency == code,
                        onClick = { actions.update { it.copy(currency = code) } },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                    ) { Text(label) }
                }
            }
        }

        val network = calc.network
        val rate = parseNumber(rateText)?.times(1000)
        when {
            network == null -> SectionCard(title = null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Obteniendo datos de la red de Bitcoin…", color = c.textSecondary)
                }
            }
            rate == null || rate <= 0 -> Banner("Escribe la velocidad de tu teléfono o pulsa «Medir ahora».", Tone.INFO)
            else -> Results(Profitability.calculate(rate, settings.watts, settings.pricePerKwh, network, settings.currency), network, calc, actions)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Results(r: com.minerobtc.android.core.ProfitResult, network: com.minerobtc.android.core.NetworkData,
                    calc: CalculatorState, actions: MinerActions) {
    val c = Tokens.colors
    SectionCard("Resultado") {
        Column {
            Text("Tiempo promedio para encontrar un bloque", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
            Text(Format.years(r.yearsToBlock), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                color = c.textPrimary)
        }
        Text(r.summary, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
        Column {
            Text("Probabilidad de encontrar un bloque", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
            InfoRow("Hoy", Format.oneIn(r.probabilityDay))
            InfoRow("En un año", Format.oneIn(r.probabilityYear))
        }
        Column {
            Text("Cada mes, en promedio", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
            InfoRow("Ingreso esperado", Format.money(r.incomePerMonth, r.currency))
            InfoRow("Satoshis esperados", Format.decimal(r.btcPerDay * 30 * 1e8, 6))
            InfoRow("Electricidad (${Format.decimal(r.kwhPerDay * 30, 1)} kWh)", Format.money(r.costPerMonth, r.currency))
        }
        InfoRow("Balance mensual", Format.money(r.balancePerMonth, r.currency), if (r.balancePerMonth < 0) Tone.CRITICAL else Tone.GOOD)
        InfoRow("Premio si encuentras un bloque", Format.money(r.prizeIfBlock, r.currency))
        InfoRow("Recompensa por bloque", "${Format.decimal(r.blockRewardBtc, 3)} BTC")
        InfoRow("Precio de 1 BTC", Format.money(r.btcPrice, r.currency))
        r.asicTimesFaster?.let {
            Text(
                "Para comparar: un minero profesional (ASIC) calcula unas ${Format.bigNumber(it)} de veces " +
                    "más rápido que tu teléfono.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (network.approximate) "Sin conexión: se usan valores aproximados."
            else "Datos de ${network.source} · bloque ${Format.integer(network.height.toLong())} · ${Format.ago(network.fetchedAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { actions.loadNetwork(true) }, enabled = !calc.loading) {
            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Actualizar")
        }
    }
}
