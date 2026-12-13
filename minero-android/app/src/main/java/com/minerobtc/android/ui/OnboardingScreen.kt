package com.minerobtc.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minerobtc.android.core.Address
import com.minerobtc.android.service.AppState

/** Bienvenida en 3 pasos: qué es (con honestidad), la dirección y las protecciones. */
@Composable
fun OnboardingScreen(state: AppState, actions: MinerActions, initialStep: Int = 0) {
    var step by rememberSaveable { mutableIntStateOf(initialStep) }
    var address by rememberSaveable { mutableStateOf(state.settings.address) }
    var addressValid by rememberSaveable { mutableStateOf(Address.validate(state.settings.address).valid) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val c = Tokens.colors

    Column(
        Modifier
            .fillMaxSize()
            .background(c.page)
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp)
                .semantics { contentDescription = "Paso ${step + 1} de 3" },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(3) { i ->
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (i <= step) c.accent else c.gridline))
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (step) {
                0 -> {
                    Logo()
                    Text("Bienvenido a MineroBTC", style = MaterialTheme.typography.headlineMedium, color = c.textPrimary)
                    Text("Antes de empezar, lo importante, sin letra pequeña:", style = MaterialTheme.typography.bodyLarge,
                        color = c.textSecondary)
                    Point(Icons.Outlined.Speed, "Mina Bitcoin de verdad",
                        "Tu teléfono trabaja para la red de Bitcoin a través de un pool en modo «solo».")
                    Point(Icons.Outlined.Casino, "Es una lotería, no un sueldo",
                        "Un teléfono es millones de veces más lento que las máquinas profesionales. Lo más probable es no ganar nada; si aciertas un bloque, el premio es enorme y va entero a ti.")
                    Point(Icons.Outlined.PowerSettingsNew, "Con el teléfono apagado no se puede minar",
                        "Ninguna app puede. MineroBTC sigue con la pantalla apagada y puede volver a empezar sola al encender el teléfono.")
                    Point(Icons.Outlined.Thermostat, "Cuida tu teléfono",
                        "Minar calienta. Por eso viene configurada para minar solo mientras carga y pausarse si se calienta.")
                }
                1 -> {
                    Icon(Icons.Outlined.Wallet, contentDescription = null, tint = c.accent, modifier = Modifier.size(40.dp))
                    Text("¿A dónde enviamos el premio?", style = MaterialTheme.typography.headlineMedium, color = c.textPrimary)
                    Text(
                        "Pega la dirección de tu billetera de Bitcoin. No necesitas cuenta: si tu teléfono encuentra un " +
                            "bloque, el pool envía la recompensa directamente a esta dirección.",
                        style = MaterialTheme.typography.bodyLarge, color = c.textSecondary,
                    )
                    AddressEditor(
                        saved = address,
                        onSave = { null },
                        showSaveButton = false,
                        onChange = { text, valid -> address = text; addressValid = valid; error = null },
                    )
                    Banner(
                        "Abre cualquier app de billetera de Bitcoin, toca «Recibir» y copia la dirección (empieza por " +
                            "bc1, 1 o 3). Nunca escribas aquí tus palabras de recuperación ni claves privadas.",
                        Tone.INFO, title = "¿Dónde encuentro mi dirección?",
                    )
                    if (error != null) Banner(error!!, Tone.CRITICAL)
                }
                else -> {
                    Icon(Icons.Outlined.BatteryChargingFull, contentDescription = null, tint = c.accent, modifier = Modifier.size(40.dp))
                    Text("Así cuidamos tu teléfono", style = MaterialTheme.typography.headlineMedium, color = c.textPrimary)
                    Text("Ya viene configurado de forma segura. Puedes cambiarlo cuando quieras en Ajustes.",
                        style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
                    Point(Icons.Outlined.BatteryChargingFull, "Solo mientras carga", "No gasta tu batería: se pausa al desconectar el cargador y sigue al conectarlo.")
                    Point(Icons.Outlined.Thermostat, "Pausa si se calienta", "Si la batería pasa de ${state.settings.maxBatteryTemp} °C o Android avisa de calor, descansa hasta enfriarse.")
                    Point(Icons.Outlined.Speed, "Media intensidad", "Usa ${state.settings.threads} núcleo(s) al ${state.settings.intensity} % para que el teléfono siga fluido.")
                    Point(Icons.Outlined.Notifications, "Siempre a la vista", "Mientras mina verás una notificación con botones para pausar o detener. Android te pedirá permiso para mostrarla.")
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) {
                TextButton(onClick = { step-- }) { Text("Atrás") }
            }
            Spacer(Modifier.weight(1f))
            when (step) {
                0 -> PrimaryButton("Entendido, continuar") { step = 1 }
                1 -> PrimaryButton("Continuar", enabled = addressValid) {
                    error = actions.update { it.copy(address = Address.normalize(address)) }
                    if (error == null) step = 2
                }
                else -> {
                    OutlinedButton(onClick = { actions.update { it.copy(onboardingDone = true) } }) { Text("Más tarde") }
                    PrimaryButton("Empezar a minar") {
                        actions.update { it.copy(onboardingDone = true) }
                        actions.start()
                    }
                }
            }
        }
    }
}

@Composable
private fun Logo() {
    val c = Tokens.colors
    Box(Modifier.size(64.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
        Text("₿", color = androidx.compose.ui.graphics.Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Point(icon: ImageVector, title: String, text: String) {
    val c = Tokens.colors
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(c.accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        }
    }
}

@Composable
private fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Tokens.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
        modifier = Modifier.height(48.dp),
    ) { Text(text, style = MaterialTheme.typography.titleSmall) }
}
