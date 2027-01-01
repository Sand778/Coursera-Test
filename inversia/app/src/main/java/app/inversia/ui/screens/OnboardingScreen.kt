package app.inversia.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.inversia.data.Settings
import app.inversia.ui.components.Panel
import app.inversia.ui.components.PrimaryButton
import app.inversia.ui.components.SecondaryButton

@Composable
fun OnboardingScreen(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onFinish: () -> Unit, startAt: Int = 0) {
    var step by rememberSaveable { mutableIntStateOf(startAt) }
    BackHandler(step > 0) { step-- }
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(36.dp))
            when (step) {
                0 -> Welcome()
                1 -> {
                    Title("¿Cómo llevas las caídas?", "La bolsa baja fuerte cada cierto tiempo. Elige lo que aguantarías sin vender; lo puedes cambiar después.")
                    Panel { ProfilePicker(settings.profile) { p -> onChange { it.copy(profile = p) } } }
                }
                else -> {
                    Title("¿En qué crees a largo plazo?", "La mayor parte irá siempre al S&P 500. Estos temas reciben una parte más pequeña, con un tope.")
                    Panel {
                        ThemePicker(settings.themes) { t -> onChange { it.copy(themes = t) } }
                        Spacer(Modifier.height(16.dp))
                        BudgetField(settings.budgetUsd) { b -> onChange { it.copy(budgetUsd = b) } }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Una vez al mes la app buscará ideas sola y te avisará para que las apruebes. Puedes cambiarlo en Ajustes.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        Row(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step > 0) SecondaryButton("Atrás", { step-- }, Modifier.weight(1f))
            PrimaryButton(
                if (step < 2) "Siguiente" else "Empezar",
                { if (step < 2) step++ else onFinish() },
                Modifier.weight(2f),
            )
        }
    }
}

@Composable
private fun Title(text: String, body: String) {
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(8.dp))
    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(20.dp))
}

@Composable
private fun Welcome() {
    Title("Invierte a largo plazo, con tu permiso en cada paso", "InversIA te propone en qué invertir y te explica por qué. Tú decides.")
    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        Point(Icons.Outlined.Insights, "Ideas con números claros", "Cuánto invertir, por qué, y cuánto podrías ganar o perder en 3 meses, 1 año y 5 años.")
        Point(Icons.Outlined.TouchApp, "Nada se compra solo", "Cada compra o venta espera a que toques aprobar.")
        Point(Icons.Outlined.AccountBalance, "Tu dinero está a tu nombre", "Las acciones quedan en tu cuenta de Alpaca y las criptomonedas en la de Kraken. La app nunca guarda tu dinero ni puede sacarlo.")
        Point(Icons.Outlined.WarningAmber, "Puedes perder dinero", "Nadie sabe qué hará la bolsa en 3 meses. Invierte solo lo que no vayas a necesitar en varios años.")
    }
    Spacer(Modifier.height(24.dp))
    Text(
        "Empiezas en modo ejemplo, con dinero y precios inventados.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Point(icon: ImageVector, title: String, body: String) {
    Row(Modifier.fillMaxWidth()) {
        Icon(icon, null, Modifier.padding(top = 2.dp).size(26.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
