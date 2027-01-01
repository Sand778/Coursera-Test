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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.inversia.PhoneStatus
import app.inversia.data.DAILY_LIMITS
import app.inversia.data.Firewall
import app.inversia.data.Settings
import app.inversia.ui.Format
import app.inversia.ui.components.LinkButton
import app.inversia.ui.components.ListPanel
import app.inversia.ui.components.ListRow
import app.inversia.ui.components.Panel
import app.inversia.ui.components.PrimaryButton
import app.inversia.ui.components.RowDivider
import app.inversia.ui.components.SectionTitle
import java.math.BigDecimal
import java.time.LocalDate

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    LaunchedEffect(Unit) { onUnlock() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Outlined.Lock, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(20.dp))
            Text("InversIA está bloqueada", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("Usa tu huella, tu cara o el PIN del teléfono.", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(28.dp))
            PrimaryButton("Desbloquear", onUnlock, Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun SecurityScreen(
    settings: Settings,
    phone: PhoneStatus,
    spentToday: BigDecimal,
    onBack: () -> Unit,
    onAppLock: (Boolean) -> Unit,
    onHideScreen: (Boolean) -> Unit,
    onDailyLimit: (Int) -> Unit,
    onOpenLink: (String) -> Unit,
    today: LocalDate = LocalDate.now(),
) {
    SubScreen("Seguridad", onBack) {
        Panel {
            Toggle(
                "Pedir huella o PIN al abrir", if (phone.hasLock) "Se bloquea tras 30 segundos fuera de la app" else "Necesita un bloqueo de pantalla en el teléfono",
                settings.appLock, onAppLock,
            )
            RowDivider()
            Toggle("Ocultar la pantalla", "No sale en capturas, grabaciones ni en la lista de apps abiertas", settings.hideScreen, onHideScreen)
        }

        SectionTitle("Tope de compras por día")
        Panel {
            Text("Con dinero real, sumando bolsa y criptomonedas. Las ventas no tienen tope.", style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DAILY_LIMITS.forEach { l -> FilterChip(l == settings.dailyLimitUsd, { onDailyLimit(l) }, { Text("$" + "%,d".format(java.util.Locale.US, l)) }) }
            }
            Text("Hoy has comprado ${Format.usd(spentToday)}.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionTitle("Revisión de este teléfono")
        ListPanel {
            Check(phone.hasLock, "Bloqueo de pantalla", "Activado", "Actívalo en los ajustes del teléfono: sin él no se puede usar dinero real", blocks = true)
            RowDivider()
            Check(phone.genuine, "App original", "La firma es la correcta: nadie la modificó", "Esta copia fue modificada. Desinstálala", blocks = true)
            RowDivider()
            Check(!phone.rooted, "Sistema sin modificar", "No hay señales de root", "El teléfono tiene root: otras apps podrían leer tus claves", blocks = true)
            RowDivider()
            Check(
                phone.hardwareKeys, "Claves protegidas", "Cifradas con una llave que no sale del chip seguro del teléfono",
                "Cifradas, pero este teléfono guarda la llave en su software y no en un chip aparte",
            )
            RowDivider()
            Check(!phone.usbDebugging, "Depuración USB", "Apagada", "Está encendida. Si no la usas, apágala en las opciones de desarrollador")
            RowDivider()
            Check(
                !phone.isPatchOld(today), "Parches de Android",
                phone.patchDate?.let { "El último es de ${Format.month(it.toEpochDay() * 86_400)}" } ?: "Android no informa la fecha",
                "El último es de ${phone.patchDate?.let { Format.month(it.toEpochDay() * 86_400) }}: más de un año. Busca una actualización del sistema",
            )
        }

        SectionTitle("Cortafuegos")
        Text(
            "La app solo puede conectarse a estas ${Firewall.hosts.size} direcciones, siempre con cifrado. Cualquier otra conexión se corta. No hay publicidad ni rastreadores.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(10.dp))
        ListPanel {
            Firewall.hosts.entries.forEachIndexed { i, (host, what) ->
                if (i > 0) RowDivider()
                ListRow(what, host)
            }
        }

        SectionTitle("Si pierdes el teléfono")
        Panel {
            Text("Desde otro aparato, borra las claves. Al instante dejan de servir, aunque alguien abra la app.", style = MaterialTheme.typography.bodyMedium)
            LinkButton("Claves de Alpaca", { onOpenLink(Links.ALPACA_APP) })
            LinkButton("Claves de Kraken", { onOpenLink(Links.KRAKEN_PRO) })
            LinkButton("Claves de Claude", { onOpenLink(Links.CLAUDE_KEYS) })
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Ninguna app es imposible de robar. Lo que más te protege es activar la verificación en dos pasos en Alpaca y Kraken, y no compartir tus claves con nadie, ni con quien diga ser soporte.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Check(ok: Boolean, title: String, good: String, bad: String, blocks: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(
            if (ok) Icons.Outlined.CheckCircle else if (blocks) Icons.Outlined.ErrorOutline else Icons.Outlined.WarningAmber,
            if (ok) "Bien" else "Atención", Modifier.padding(top = 2.dp).size(22.dp),
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(if (ok) good else bad, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun Toggle(title: String, subtitle: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(on, null)
    }
}
