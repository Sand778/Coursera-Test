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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.EnergySavingsLeaf
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.minerobtc.android.core.Format
import com.minerobtc.android.core.MinerState
import com.minerobtc.android.core.PoolState
import com.minerobtc.android.core.Protection
import com.minerobtc.android.service.AppState

@Composable
fun PanelScreen(
    state: AppState,
    actions: MinerActions,
    contentPadding: PaddingValues,
    onOpenCalculator: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusCard(state, actions, onOpenSettings)
        SectionCard("Velocidad de la última hora", subtitle = "Hashes por segundo. Toca la gráfica para ver cada momento.") {
            HashrateChart(state.engine.history)
        }
        StatsCard(state)
        PhoneCareCard(state, onOpenSettings)
        PoolCard(state)
        EventsCard(state)
        HonestyCard(onOpenCalculator)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StatusCard(state: AppState, actions: MinerActions, onOpenSettings: () -> Unit) {
    val e = state.engine
    val c = Tokens.colors
    val style = toneStyle(e.state.tone())
    SectionCard(title = null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(e.state.icon(), contentDescription = null, tint = style.color, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(e.state.label, style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                val reason = when {
                    e.state == MinerState.STOPPED -> "Pulsa «Empezar a minar» cuando quieras."
                    e.state == MinerState.MINING -> "Conectado a ${e.reason}"
                    else -> e.reason
                }
                if (reason.isNotEmpty()) {
                    Text(reason, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                }
            }
        }

        val rateText = Format.hashrate(e.hashrate)
        Column(Modifier.semantics(mergeDescendants = true) { contentDescription = "Velocidad actual: $rateText" }) {
            Text(rateText, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
            val detail = if (e.running) {
                val intensityText = if (e.adaptiveActive) "intensidad ${e.intensity} % (automática)" else "intensidad ${e.intensity} %"
                "Velocidad actual · ${e.activeThreads} de ${e.threads} núcleos · $intensityText"
            } else {
                "Velocidad actual"
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }

        if (state.startError != null && !e.running) {
            Banner(state.startError, Tone.CRITICAL, title = "No se pudo empezar")
        }
        if (e.state == MinerState.PAUSED && e.autoPauseReason != null && !e.manualPause) {
            Banner(
                "La minería sigue sola en cuanto se resuelva. Puedes cambiar estos límites en Ajustes.",
                Tone.WARNING,
                title = "Pausa para cuidar el teléfono",
                action = { TextButton(onClick = onOpenSettings) { Text("Ver ajustes") } },
            )
        }

        if (!e.running) {
            Button(
                onClick = actions::start,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
            ) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Empezar a minar", style = MaterialTheme.typography.titleMedium)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { actions.setPaused(!e.manualPause) }, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(if (e.manualPause) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (e.manualPause) "Reanudar" else "Pausar")
                }
                OutlinedButton(onClick = actions::stop, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Outlined.Stop, contentDescription = null, tint = c.critical)
                    Spacer(Modifier.width(6.dp))
                    Text("Detener", color = c.criticalText)
                }
            }
        }
    }
}

@Composable
private fun StatsCard(state: AppState) {
    val s = state.engine.stats.session
    val t = state.engine.stats.totals
    SectionCard("Esta sesión", subtitle = if (s.startedAt != null) "Desde las ${Format.time(s.startedAt).substring(0, 5)}" else null) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Acciones aceptadas", Format.integer(s.accepted), Modifier.weight(1f),
                detail = if (s.rejected > 0) "Rechazadas: ${s.rejected}" else "Ninguna rechazada")
            StatTile("Mejor dificultad", Format.difficulty(s.bestDifficulty), Modifier.weight(1f),
                detail = "Récord: ${Format.difficulty(t.bestDifficulty)}")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Tiempo minando", Format.duration(s.secondsMining), Modifier.weight(1f))
            StatTile("Hashes calculados", Format.compact(s.hashes.toDouble()), Modifier.weight(1f))
        }
        Text(
            "En total: ${Format.integer(t.accepted)} acciones aceptadas, ${Format.duration(t.secondsMining)} minando" +
                if (t.blocksFound > 0) " y ${t.blocksFound} bloque(s) encontrado(s)." else " y ningún bloque (lo normal).",
            style = MaterialTheme.typography.bodySmall,
            color = Tokens.colors.textSecondary,
        )
    }
}

@Composable
private fun PhoneCareCard(state: AppState, onOpenSettings: () -> Unit) {
    val d = state.device
    val s = state.settings
    SectionCard("Cuidado del teléfono", subtitle = "Se pausa sola si algo de esto no está bien.") {
        val chargerTone = when {
            d.charging == true -> Tone.GOOD
            s.onlyWhileCharging -> Tone.WARNING
            else -> Tone.NEUTRAL
        }
        InfoRow("Cargador", when (d.charging) { true -> "Conectado"; false -> "Desconectado"; null -> "—" },
            chargerTone, Icons.Outlined.BatteryChargingFull)
        InfoRow("Batería", d.batteryLevel?.let { "$it\u00A0%" } ?: "—",
            when {
                d.batteryLevel == null -> null
                d.charging != true && !s.onlyWhileCharging && d.batteryLevel < s.minBatteryLevel -> Tone.WARNING
                else -> Tone.GOOD
            },
            Icons.Outlined.BatteryStd)
        val temp = d.batteryTempC
        InfoRow("Temperatura de la batería", "${Protection.formatTemp(temp)} (máx. ${s.maxBatteryTemp}\u00A0°C)",
            when {
                temp == null -> null
                temp >= s.maxBatteryTemp -> Tone.CRITICAL
                temp >= s.maxBatteryTemp - 3 -> Tone.WARNING
                else -> Tone.GOOD
            },
            Icons.Outlined.Thermostat)
        if (d.thermalStatus >= 0) {
            InfoRow("Calor según Android", Protection.thermalName(d.thermalStatus).replaceFirstChar { it.uppercase() },
                when {
                    d.thermalStatus >= Protection.THERMAL_SEVERE -> Tone.CRITICAL
                    d.thermalStatus >= Protection.THERMAL_MODERATE -> Tone.WARNING
                    else -> Tone.GOOD
                },
                Icons.Outlined.DeviceThermostat)
        }
        InfoRow("Ahorro de batería", if (d.powerSave) "Activado" else "Desactivado",
            if (d.powerSave && s.pauseOnPowerSave) Tone.WARNING else null, Icons.Outlined.EnergySavingsLeaf)
        if (!state.batteryOptimizationIgnored) {
            Banner(
                "Para minar con la pantalla apagada sin cortes, permite que MineroBTC use la batería sin restricciones.",
                Tone.INFO,
                action = { TextButton(onClick = onOpenSettings) { Text("Cómo hacerlo") } },
            )
        }
    }
}

@Composable
private fun PoolCard(state: AppState) {
    val e = state.engine
    val p = e.pool
    SectionCard("Conexión con el pool") {
        val tone = when (p.state) {
            PoolState.CONNECTED -> Tone.GOOD
            PoolState.ERROR -> Tone.CRITICAL
            PoolState.CONNECTING, PoolState.RECONNECTING -> Tone.INFO
            PoolState.DISCONNECTED -> null
        }
        InfoRow("Pool", p.name.ifEmpty { state.settings.pools.firstOrNull()?.name ?: "—" }, icon = Icons.Outlined.Cloud)
        InfoRow("Estado", p.state.label, tone)
        InfoRow("Latencia", p.latencyMs?.let { "${Format.integer(it)} ms" } ?: "—")
        InfoRow("Dificultad de tus acciones", Format.difficulty(p.difficulty))
        InfoRow("Último trabajo recibido", Format.ago(p.lastJobAt))
        InfoRow("Dificultad de la red", Format.difficulty(e.networkDifficulty))
        InfoRow("Bloque actual", e.blockHeight?.let { Format.integer(it.toLong()) } ?: "—")
    }
}

@Composable
private fun EventsCard(state: AppState) {
    val events = state.engine.stats.events.take(8)
    SectionCard("Actividad reciente") {
        if (events.isEmpty()) {
            Text("Aquí verás lo que vaya pasando: conexiones, pausas y acciones.",
                style = MaterialTheme.typography.bodyMedium, color = Tokens.colors.textSecondary)
        }
        events.forEach { event ->
            val style = toneStyle(event.kind.tone())
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Icon(style.icon, contentDescription = null, tint = style.color, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                Spacer(Modifier.width(8.dp))
                Text(event.text, style = MaterialTheme.typography.bodyMedium, color = Tokens.colors.textPrimary, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(Format.time(event.timeMillis).substring(0, 5), style = MaterialTheme.typography.bodySmall,
                    color = Tokens.colors.textSecondary)
            }
        }
    }
}

@Composable
private fun HonestyCard(onOpenCalculator: () -> Unit) {
    SectionCard("¿Cuánto voy a ganar?") {
        Text(
            "Lo más probable es que nada. MineroBTC mina Bitcoin de verdad, pero un teléfono es millones de veces " +
                "más lento que las máquinas profesionales. Es como un boleto de lotería: si algún día encuentras un " +
                "bloque, el premio completo va a tu billetera.",
            style = MaterialTheme.typography.bodyMedium,
            color = Tokens.colors.textPrimary,
        )
        TextButton(onClick = onOpenCalculator, contentPadding = PaddingValues(0.dp)) {
            Text("Ver los números en la calculadora")
        }
    }
}
