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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.minerobtc.android.core.Address
import com.minerobtc.android.core.PoolSettings
import com.minerobtc.android.core.Settings
import com.minerobtc.android.service.AppState
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(state: AppState, actions: MinerActions, contentPadding: PaddingValues) {
    val s = state.settings
    var resetDialog by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard("Tu billetera", subtitle = "Si tu teléfono encuentra un bloque, el premio llega a esta dirección.") {
            AddressEditor(s.address, onSave = { address -> actions.update { it.copy(address = address) } })
            var worker by rememberSaveable(s.workerName) { mutableStateOf(s.workerName) }
            OutlinedTextField(
                value = worker,
                onValueChange = { text ->
                    worker = Settings.cleanWorkerName(text)
                    if (worker.isNotEmpty()) actions.update { it.copy(workerName = worker) }
                },
                label = { Text("Nombre de este teléfono") },
                supportingText = { Text("Para reconocerlo en la página del pool. Solo letras, números, - y _.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SectionCard("Rendimiento", subtitle = "Más núcleos e intensidad = más velocidad, pero también más calor y consumo.") {
            LabeledSlider(
                label = "Núcleos del procesador",
                valueText = { "${it.roundToInt()} de ${Settings.CORES}" },
                value = s.threads.toFloat(),
                range = 1f..Settings.CORES.toFloat(),
                steps = (Settings.CORES - 2).coerceAtLeast(0),
                onDone = { v -> actions.update { it.copy(threads = v.roundToInt()) } },
            )
            LabeledSlider(
                label = if (s.adaptiveEnabled) "Intensidad máxima" else "Intensidad",
                valueText = { "${it.roundToInt()} %" },
                value = s.intensity.toFloat(),
                range = 10f..100f,
                steps = 8,
                onDone = { v -> actions.update { it.copy(intensity = v.roundToInt()) } },
            )
            Text("Con intensidad baja, el procesador descansa entre ráfagas de trabajo y el teléfono se calienta menos.",
                style = MaterialTheme.typography.bodySmall, color = Tokens.colors.textSecondary)
            SwitchRow(
                "Optimización automática",
                "Ajusta sola la intensidad para la mayor velocidad posible sin recalentar. Aprende cómo se calienta " +
                    "tu teléfono y usa el ajuste de arriba como tope. No cambia tu probabilidad de encontrar un bloque.",
                s.adaptiveEnabled,
            ) { v -> actions.update { it.copy(adaptiveEnabled = v) } }
        }

        SectionCard("Cuidado del teléfono", subtitle = "La minería se pausa sola y vuelve en cuanto todo está bien.") {
            SwitchRow("Minar solo mientras carga", "Recomendado: no gasta tu batería y evita ciclos de descarga.",
                s.onlyWhileCharging) { v -> actions.update { it.copy(onlyWhileCharging = v) } }
            LabeledSlider(
                label = "Temperatura máxima de la batería",
                valueText = { "${it.roundToInt()} °C" },
                value = s.maxBatteryTemp.toFloat(),
                range = Settings.MIN_TEMP.toFloat()..Settings.MAX_TEMP.toFloat(),
                steps = Settings.MAX_TEMP - Settings.MIN_TEMP - 1,
                onDone = { v -> actions.update { it.copy(maxBatteryTemp = v.roundToInt()) } },
            )
            Text("Por encima de ~40 °C las baterías envejecen más rápido. Se reanuda cuando baja 3 °C.",
                style = MaterialTheme.typography.bodySmall, color = Tokens.colors.textSecondary)
            LabeledSlider(
                label = "Batería mínima sin cargador",
                valueText = { "${it.roundToInt()} %" },
                value = s.minBatteryLevel.toFloat(),
                range = 10f..100f,
                steps = 17,
                enabled = !s.onlyWhileCharging,
                onDone = { v -> actions.update { it.copy(minBatteryLevel = v.roundToInt()) } },
            )
            SwitchRow("Pausar con el ahorro de batería", null, s.pauseOnPowerSave) { v ->
                actions.update { it.copy(pauseOnPowerSave = v) }
            }
            SwitchRow("Pausar cuando Android avisa de calor", "Si el aviso es grave, se pausa siempre.", s.pauseOnThermal) { v ->
                actions.update { it.copy(pauseOnThermal = v) }
            }
        }

        SectionCard("Funcionamiento continuo", subtitle = "Sigue minando con la pantalla apagada. Con el teléfono apagado, nada puede funcionar.") {
            SwitchRow("Empezar al encender el teléfono", "Vuelve a minar sola después de reiniciar el teléfono.",
                s.startOnBoot) { v -> actions.update { it.copy(startOnBoot = v) } }
            if (state.batteryOptimizationIgnored) {
                Banner("MineroBTC puede usar la batería sin restricciones: Android no la cerrará para ahorrar energía.", Tone.GOOD)
            } else {
                Banner(
                    "Android puede cerrar apps en segundo plano para ahorrar batería. Permite el uso sin restricciones " +
                        "para que la minería no se corte. Algunas marcas (Xiaomi, Huawei, Samsung…) tienen además su " +
                        "propio ajuste de «inicio automático» o «apps en suspensión».",
                    Tone.INFO,
                    action = {
                        TextButton(onClick = actions::openAppSettings) { Text("Ajustes de la app") }
                        TextButton(onClick = actions::requestUnrestrictedBattery) { Text("Permitir") }
                    },
                )
            }
        }

        SectionCard("Pool de minería", subtitle = "El servidor que reparte el trabajo. Si falla, se usa otro de respaldo.") {
            PoolChooser(s.pools, onChoose = { pools -> actions.update { it.copy(pools = pools) } })
        }

        SectionCard("Datos") {
            OutlinedButton(onClick = { resetDialog = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Reiniciar estadísticas")
            }
            Text("MineroBTC 1.0.0 · Sin anuncios, sin cuentas y sin comisiones propias.",
                style = MaterialTheme.typography.bodySmall, color = Tokens.colors.textSecondary)
        }
        Spacer(Modifier.height(8.dp))
    }

    if (resetDialog) {
        AlertDialog(
            onDismissRequest = { resetDialog = false },
            title = { Text("¿Reiniciar estadísticas?") },
            text = { Text("Se borran los totales históricos (acciones, tiempo minando y récords). La configuración no cambia.") },
            confirmButton = {
                TextButton(onClick = { resetDialog = false; actions.resetStatistics() }) { Text("Reiniciar") }
            },
            dismissButton = { TextButton(onClick = { resetDialog = false }) { Text("Cancelar") } },
        )
    }
}

/** Campo de dirección con validación en vivo, botón de pegar y guardado explícito. */
@Suppress("DEPRECATION")
@Composable
fun AddressEditor(saved: String, onSave: (String) -> String?, saveLabel: String = "Guardar dirección", showSaveButton: Boolean = true,
                  onChange: (String, Boolean) -> Unit = { _, _ -> }) {
    val clipboard = LocalClipboardManager.current
    var text by rememberSaveable(saved) { mutableStateOf(saved) }
    var error by remember { mutableStateOf<String?>(null) }
    val check = Address.validate(text)
    val c = Tokens.colors
    fun set(value: String) {
        text = value.trim()
        error = null
        onChange(text, Address.validate(text).valid)
    }
    OutlinedTextField(
        value = text,
        onValueChange = { set(it) },
        label = { Text("Dirección de Bitcoin") },
        placeholder = { Text("bc1q… / 1… / 3…") },
        isError = text.isNotEmpty() && !check.valid,
        supportingText = {
            val message = error ?: if (text.isEmpty()) "Cópiala desde tu billetera (opción «Recibir»)." else check.message
            Text(message, color = when {
                error != null || (text.isNotEmpty() && !check.valid) -> c.criticalText
                check.valid -> c.goodText
                else -> c.textSecondary
            })
        },
        trailingIcon = {
            IconButton(onClick = { clipboard.getText()?.text?.let { set(it) } }) {
                Icon(Icons.Outlined.ContentPaste, contentDescription = "Pegar dirección")
            }
        },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    if (showSaveButton) {
        Button(
            onClick = { error = onSave(Address.normalize(text)) },
            enabled = check.valid && Address.normalize(text) != saved,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(saveLabel) }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: (Float) -> String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onDone: (Float) -> Unit,
    enabled: Boolean = true,
) {
    var current by remember(value) { mutableFloatStateOf(value) }
    val c = Tokens.colors
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = if (enabled) c.textPrimary else c.textSecondary,
                modifier = Modifier.weight(1f))
            Text(valueText(current), style = MaterialTheme.typography.titleSmall, color = if (enabled) c.textPrimary else c.textSecondary)
        }
        if (range.endInclusive > range.start) {
            Slider(
                value = current,
                onValueChange = { current = it },
                onValueChangeFinished = { onDone(current) },
                valueRange = range,
                steps = steps,
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun SwitchRow(title: String, description: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Tokens.colors
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
            if (description != null) Text(description, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun PoolChooser(pools: List<PoolSettings>, onChoose: (List<PoolSettings>) -> String?) {
    val presets = Settings.PRESET_POOLS
    val primary = pools.firstOrNull()
    val presetIndex = presets.indexOfFirst { it.url == primary?.url }
    var custom by rememberSaveable { mutableStateOf(presetIndex < 0) }
    var customUrl by rememberSaveable { mutableStateOf(if (presetIndex < 0) primary?.url.orEmpty() else "") }
    var error by remember { mutableStateOf<String?>(null) }
    val c = Tokens.colors

    fun choosePreset(i: Int) {
        custom = false
        error = onChoose(listOf(presets[i]) + presets.filterIndexed { j, _ -> j != i })
    }

    presets.forEachIndexed { i, preset ->
        Row(
            Modifier.fillMaxWidth().selectable(selected = !custom && presetIndex == i, role = Role.RadioButton) { choosePreset(i) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = !custom && presetIndex == i, onClick = null)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(preset.name, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                Text(preset.url.removePrefix("stratum+tcp://"), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().selectable(selected = custom, role = Role.RadioButton) { custom = true },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = custom, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text("Otro pool (avanzado)", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
    }
    if (custom) {
        OutlinedTextField(
            value = customUrl,
            onValueChange = { customUrl = it.trim(); error = null },
            label = { Text("Dirección del pool") },
            placeholder = { Text("stratum+tcp://servidor:3333") },
            isError = error != null,
            supportingText = { Text(error ?: "Debe aceptar dificultades bajas (apto para CPU). Public Pool queda de respaldo.") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { error = onChoose(listOf(PoolSettings("Mi pool", customUrl), presets[0])) },
            enabled = customUrl.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
            Text("Usar este pool")
        }
    }
    if (!custom && error != null) Text(error!!, color = c.criticalText, style = MaterialTheme.typography.bodySmall)
    Text("Los cambios de pool, dirección o núcleos reinician la minería unos segundos para aplicarse.",
        style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
}
