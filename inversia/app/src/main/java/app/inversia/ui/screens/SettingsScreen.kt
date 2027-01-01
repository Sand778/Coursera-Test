package app.inversia.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.inversia.core.Catalog
import app.inversia.core.CryptoPlanner
import app.inversia.core.Mode
import app.inversia.core.RiskProfile
import app.inversia.core.ThemeId
import app.inversia.data.ReviewEvery
import app.inversia.data.Settings
import app.inversia.ui.components.LinkButton
import app.inversia.ui.components.ListPanel
import app.inversia.ui.components.ListRow
import app.inversia.ui.components.Notice
import app.inversia.ui.components.Panel
import app.inversia.ui.components.RowDivider
import app.inversia.ui.components.SecondaryButton
import app.inversia.ui.components.SectionTitle

@Composable
fun SettingsScreen(
    settings: Settings,
    connected: Set<Mode>,
    hasKraken: Boolean,
    hasClaudeKey: Boolean,
    notificationsAllowed: Boolean,
    version: String,
    onBack: () -> Unit,
    onMode: (Mode) -> Unit,
    onAccounts: () -> Unit,
    onSecurity: () -> Unit,
    onPanama: () -> Unit,
    onConnectClaude: () -> Unit,
    onDisconnectClaude: () -> Unit,
    onChange: ((Settings) -> Settings) -> Unit,
    onReviewEvery: (ReviewEvery) -> Unit,
    onWipe: () -> Unit,
) {
    var confirmWipe by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        BackHeader("Ajustes", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            SectionTitle("Con qué dinero")
            Panel {
                Column(Modifier.selectableGroup()) {
                    ModeOption(Mode.EJEMPLO, settings.mode, "Ejemplo", "Precios y dinero inventados, para conocer la app", onMode)
                    ModeOption(Mode.PRACTICA, settings.mode, "Práctica", "Precios reales con dinero virtual", onMode)
                    val real = listOfNotNull("Alpaca".takeIf { Mode.REAL in connected }, "Kraken".takeIf { hasKraken })
                    ModeOption(
                        Mode.REAL, settings.mode, "Dinero real",
                        if (real.isEmpty()) "Compra y vende de verdad. Necesita una cuenta de Alpaca o de Kraken" else "Conectado a ${real.joinToString(" y ")}",
                        onMode,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            ListPanel {
                ListRow("Cuentas", "Conectar u olvidar Alpaca y Kraken", onClick = onAccounts)
                RowDivider()
                ListRow("Seguridad", "Bloqueo, tope por día y cortafuegos", onClick = onSecurity)
                RowDivider()
                ListRow("Invertir desde Panamá", "Registro, depósitos, impuestos y horarios", onClick = onPanama)
            }

            SectionTitle("Tu plan")
            Panel {
                ProfilePicker(settings.profile) { p -> onChange { it.copy(profile = p) } }
                RowDivider()
                Spacer(Modifier.height(14.dp))
                Text("Temas que te interesan", style = MaterialTheme.typography.titleMedium)
                ThemePicker(settings.themes) { t -> onChange { it.copy(themes = t) } }
                Spacer(Modifier.height(14.dp))
                BudgetField(settings.budgetUsd) { b -> onChange { it.copy(budgetUsd = b) } }
                Toggle(
                    "Incluir criptomonedas",
                    when (val cap = (CryptoPlanner.cap(settings.profile) * 100).toInt()) {
                        0 -> "Con tu perfil no se proponen compras, solo vender si tienes demasiado"
                        else -> "Solo Bitcoin y Ethereum, hasta $cap % de todo tu dinero"
                    },
                    settings.cryptoIdeas,
                ) { on -> onChange { it.copy(cryptoIdeas = on) } }
            }

            SectionTitle("Revisión automática")
            Panel {
                Text("La app revisa tu cartera sola y te avisa si tiene ideas. Siempre espera tu permiso para comprar o vender.", style = MaterialTheme.typography.bodyMedium)
                Column(Modifier.selectableGroup()) {
                    ReviewEvery.entries.forEach { r ->
                        Option(r == settings.reviewEvery, r.label, null) { onReviewEvery(r) }
                    }
                }
                if (settings.reviewEvery != ReviewEvery.NUNCA && !notificationsAllowed) {
                    Notice("Los avisos están bloqueados para esta app. Las ideas aparecerán aquí, pero no te llegará notificación. Puedes activarlos en los ajustes del teléfono.")
                }
            }

            SectionTitle("Inteligencia artificial")
            Panel {
                if (hasClaudeKey) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            .toggleable(settings.aiEnabled, role = Role.Switch) { on -> onChange { it.copy(aiEnabled = on) } },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Usar Claude en las revisiones", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Switch(settings.aiEnabled, null)
                    }
                    LinkButton("Olvidar la clave de Claude", onDisconnectClaude)
                } else {
                    Text("Sin la IA, las ideas salen de reglas fijas según tu perfil.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton("Conectar la IA", onConnectClaude)
                }
            }

            SectionTitle("Datos")
            Panel {
                Text("Borra claves, ideas y preferencias de este teléfono. Lo que tienes en Alpaca y en Kraken no cambia.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                SecondaryButton("Borrar todo de este teléfono", { confirmWipe = true })
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "InversIA $version. Herramienta personal: no es asesoría financiera registrada. Toda inversión puede perder valor.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(32.dp))
        }
    }
    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("¿Borrar todo de este teléfono?") },
            text = { Text("Tendrás que volver a pegar tus claves. Lo que tienes en Alpaca y en Kraken sigue igual.") },
            confirmButton = { TextButton({ confirmWipe = false; onWipe() }) { Text("Borrar") } },
            dismissButton = { TextButton({ confirmWipe = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun ModeOption(mode: Mode, current: Mode, title: String, subtitle: String, onMode: (Mode) -> Unit) =
    Option(mode == current, title, subtitle) { onMode(mode) }

@Composable
fun Option(selected: Boolean, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, null)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = if (subtitle != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
fun ProfilePicker(selected: RiskProfile, onSelect: (RiskProfile) -> Unit) {
    Column(Modifier.selectableGroup()) {
        RiskProfile.entries.forEach { p -> Option(p == selected, p.label, p.description) { onSelect(p) } }
    }
}

@Composable
fun ThemePicker(selected: Set<ThemeId>, onChange: (Set<ThemeId>) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Catalog.themes.filter { it.isSatellite }.forEach { t ->
            val on = t.id in selected
            FilterChip(
                selected = on, onClick = { onChange(if (on) selected - t.id else selected + t.id) }, label = { Text(t.title) },
                leadingIcon = if (on) { { Icon(Icons.Outlined.Check, null) } } else null,
            )
        }
    }
}

@Composable
fun BudgetField(budget: Int, onChange: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf(budget.toString()) }
    OutlinedTextField(
        text,
        { t ->
            if (t.length <= 6 && t.all(Char::isDigit)) {
                text = t
                t.toIntOrNull()?.takeIf { it > 0 }?.let(onChange)
            }
        },
        Modifier.fillMaxWidth(), singleLine = true, prefix = { Text("$") }, shape = MaterialTheme.shapes.medium,
        label = { Text("Máximo a invertir en cada revisión") },
        supportingText = { Text("Nunca usa más de lo que tengas disponible.") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
    )
}
