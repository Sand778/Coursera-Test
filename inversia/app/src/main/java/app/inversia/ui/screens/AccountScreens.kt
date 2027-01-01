package app.inversia.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.inversia.core.Market
import app.inversia.core.Mode
import app.inversia.ui.Amounts
import app.inversia.ui.ConnectUi
import app.inversia.ui.components.LinkButton
import app.inversia.ui.components.ListPanel
import app.inversia.ui.components.ListRow
import app.inversia.ui.components.Notice
import app.inversia.ui.components.Panel
import app.inversia.ui.components.PrimaryButton
import app.inversia.ui.components.RowDivider
import app.inversia.ui.components.SecondaryButton
import app.inversia.ui.components.SectionTitle
import java.math.BigDecimal

object Links {
    const val ALPACA_APP = "https://app.alpaca.markets/"
    /** La misma página sirve para crear la cuenta y para entrar. */
    const val ALPACA_SIGNUP = "https://app.alpaca.markets/account/login"
    const val ALPACA_FUNDING_HELP = "https://alpaca.markets/learn/fund-live-trading-account"
    const val KRAKEN = "https://www.kraken.com/"
    const val KRAKEN_PRO = "https://pro.kraken.com/"
    const val CLAUDE_KEYS = "https://platform.claude.com/settings/keys"
}

@Composable
internal fun SubScreen(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        BackHeader(title, onBack)
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(12.dp))
            content()
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun DepositScreen(
    mode: Mode,
    market: Market,
    onBack: () -> Unit,
    onSimulated: (BigDecimal) -> Unit,
    onOpenLink: (String) -> Unit,
    onConnectReal: () -> Unit,
    onGuide: () -> Unit,
) {
    val coins = market == Market.CRIPTO
    SubScreen(if (coins) "Depositar para cripto" else "Depositar", onBack) {
        if (mode == Mode.EJEMPLO || (mode == Mode.PRACTICA && coins)) {
            Simulated(mode, onSimulated)
            SectionTitle("Cuando quieras usar dinero real")
        } else if (mode == Mode.PRACTICA) {
            Text(
                "Estás en modo práctica. Alpaca te da dinero virtual: no hace falta depositar. Para cambiar cuánto tienes, crea otra cuenta de práctica en su página.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(16.dp))
            SecondaryButton("Abrir Alpaca", { onOpenLink(Links.ALPACA_APP) }, Modifier.fillMaxWidth())
            SectionTitle("Con dinero real")
        } else {
            val name = if (coins) "Kraken" else "Alpaca"
            Text(
                "Tu dinero va directo a tu cuenta de $name; esta app nunca lo toca. Entra a su página, pide los datos para una transferencia en dólares y envíala desde tu banco.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Depositar en $name", { onOpenLink(if (coins) Links.KRAKEN else Links.ALPACA_APP) }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text(
                "Al volver, tu saldo aparece aquí en cuanto $name lo acredite.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SectionTitle("Desde Panamá")
        }
        if (coins) KrakenMethods() else AlpacaMethods()
        Spacer(Modifier.height(8.dp))
        LinkButton("Más sobre invertir desde Panamá", onGuide)
        if (mode != Mode.REAL) SecondaryButton("Conectar una cuenta real", onConnectReal, Modifier.fillMaxWidth())
        else if (!coins) LinkButton("Ver la guía de Alpaca", { onOpenLink(Links.ALPACA_FUNDING_HELP) })
    }
}

@Composable
private fun Simulated(mode: Mode, onAdd: (BigDecimal) -> Unit) {
    var text by remember { mutableStateOf("100") }
    Text(
        if (mode == Mode.EJEMPLO) "Estás en modo ejemplo. Este depósito es de mentira y sirve para probar la app."
        else "Estás practicando: el dinero es virtual y los precios son los de Kraken.",
        style = MaterialTheme.typography.bodyLarge,
    )
    Spacer(Modifier.height(16.dp))
    OutlinedTextField(
        text, { if (Amounts.accepts(it)) text = it }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text("Monto virtual") }, prefix = { Text("$") }, shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
    )
    Spacer(Modifier.height(12.dp))
    val amount = Amounts.parse(text)
    PrimaryButton("Agregar dinero virtual", { amount?.let(onAdd) }, Modifier.fillMaxWidth(), enabled = amount != null)
}

@Composable
private fun AlpacaMethods() {
    ListPanel {
        ListRow("Transferencia internacional", "En dólares, desde tu banco en Panamá. Es la forma que funciona aquí. Tu banco cobra por enviarla: pregunta cuánto.")
        RowDivider()
        ListRow("ACH de Panamá", "No llega a Alpaca. Solo mueve dinero entre bancos panameños.")
        RowDivider()
        ListRow("ACH de Estados Unidos", "Sin costo, pero solo si tienes una cuenta a tu nombre en un banco de allá.")
        RowDivider()
        ListRow("Tarjeta de crédito", "No se puede: Alpaca no la acepta. Además, invertir con deuda es riesgoso: los intereses suelen superar la ganancia.")
    }
    MethodsNote("la página de Alpaca")
}

@Composable
private fun KrakenMethods() {
    ListPanel {
        ListRow("Transferencia internacional (SWIFT)", "En dólares, desde tu banco en Panamá. Desde $100 no cobran; por montos menores, cerca de $3. Tarda de 1 a 5 días hábiles. Tu banco cobra aparte.")
        RowDivider()
        ListRow("Tarjeta Visa o Mastercard", "Desde $10, en la página de Kraken y solo para comprar monedas. Sale más caro, y no puedes retirarlas durante 72 horas.")
        RowDivider()
        ListRow("ACH de Panamá", "No llega a Kraken. Su ACH es solo para bancos de Estados Unidos.")
    }
    MethodsNote("la página de Kraken")
}

@Composable
private fun MethodsNote(where: String) {
    Spacer(Modifier.height(10.dp))
    Text(
        "La cuenta bancaria o la tarjeta debe estar a tu nombre. Revisado en enero de 2027; confirma costos y opciones en $where antes de enviar.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Step(number: Int, text: String, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.padding(vertical = 8.dp)) {
        Text("$number", Modifier.width(28.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            action?.invoke()
        }
    }
}

@Composable
private fun SecretField(label: String, value: String, onValue: (String) -> Unit, hidden: Boolean) {
    OutlinedTextField(
        value, { onValue(it.trim()) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
        visualTransformation = if (hidden) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Next),
        shape = MaterialTheme.shapes.medium,
    )
}

@Composable
fun ConnectAlpacaScreen(
    mode: Mode,
    connect: ConnectUi,
    hasDeviceLock: Boolean,
    onBack: () -> Unit,
    onOpenLink: (String) -> Unit,
    onConnect: (String, String) -> Unit,
) {
    // Las claves viven solo en memoria mientras se escriben: nunca en el estado guardado de la pantalla.
    var id by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    val real = mode == Mode.REAL
    SubScreen(if (real) "Conectar dinero real" else "Conectar modo práctica", onBack) {
        Text(
            if (real) {
                "Alpaca es el bróker de EE. UU. donde quedará tu dinero y tus acciones, a tu nombre. Esta app le envía solo las órdenes que apruebes."
            } else {
                "Alpaca es un bróker de EE. UU. Su modo práctica usa precios reales con dinero virtual: es la mejor forma de empezar."
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(8.dp))
        Step(1, if (real) "Abre una cuenta con tu cédula o pasaporte y tu RUC, activa su verificación en dos pasos y pide la cuenta real. Si Panamá no sale en su lista de residencia fiscal, solo podrás usar el modo práctica." else "Crea una cuenta gratis en Alpaca con tu correo y activa su verificación en dos pasos.") {
            LinkButton("Abrir Alpaca", { onOpenLink(Links.ALPACA_SIGNUP) })
        }
        Step(2, if (real) "En su página, elige tu cuenta real (Live), no la de práctica (Paper)." else "En su página, elige la cuenta de práctica (Paper).")
        Step(3, "En el inicio busca «API Keys», genera las claves y copia las dos. La secreta se muestra una sola vez.")
        Step(4, "Pégalas aquí. Se guardan cifradas en este teléfono.")
        Spacer(Modifier.height(8.dp))
        SecretField("Clave (Key)", id, { id = it }, hidden = false)
        Spacer(Modifier.height(8.dp))
        SecretField("Clave secreta (Secret)", secret, { secret = it }, hidden = true)
        connect.error?.let { Notice(it, Modifier.padding(top = 12.dp), isError = true) }
        Spacer(Modifier.height(16.dp))
        if (real) {
            Notice(
                if (hasDeviceLock) {
                    "En este modo las compras son reales y puedes perder dinero. Cada orden te pedirá tu huella o el PIN del teléfono. Estas claves sirven para comprar y vender, no para sacar dinero de tu cuenta."
                } else {
                    "Primero activa un bloqueo de pantalla (PIN, patrón o huella) en los ajustes del teléfono. Sin él, cualquiera que lo tome podría operar con tu dinero."
                },
                isError = !hasDeviceLock,
            )
            Spacer(Modifier.height(16.dp))
        }
        PrimaryButton(
            if (real) "Conectar y usar dinero real" else "Conectar y empezar a practicar", { onConnect(id, secret) }, Modifier.fillMaxWidth(),
            enabled = id.isNotBlank() && secret.isNotBlank() && (!real || hasDeviceLock), busy = connect.busy,
        )
    }
}

@Composable
fun ConnectKrakenScreen(connect: ConnectUi, hasDeviceLock: Boolean, onBack: () -> Unit, onOpenLink: (String) -> Unit, onConnect: (String, String) -> Unit) {
    var key by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    SubScreen("Conectar Kraken", onBack) {
        Text(
            "Kraken es la casa de cambio donde quedarán tus criptomonedas, a tu nombre. Atiende a Panamá.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(8.dp))
        Step(1, "Abre una cuenta, verifica tu identidad y activa su verificación en dos pasos.") {
            LinkButton("Abrir Kraken", { onOpenLink(Links.KRAKEN) })
        }
        Step(2, "Entra a Kraken Pro con la misma cuenta. En Settings, abre API y toca «Create API key».") {
            LinkButton("Abrir Kraken Pro", { onOpenLink(Links.KRAKEN_PRO) })
        }
        Step(3, "Marca solo estos permisos: «Query Funds», «Query Open Orders & Trades», «Query Closed Orders & Trades», «Modify Orders» y «Cancel/Close Orders».")
        Step(4, "No marques «Withdraw Funds». Ese permiso deja sacar tu dinero; si la clave lo tiene, la app la rechaza.")
        Step(5, "Genera la clave, copia las dos partes y pégalas aquí. Se guardan cifradas en este teléfono.")
        Spacer(Modifier.height(8.dp))
        SecretField("Clave (API key)", key, { key = it }, hidden = false)
        Spacer(Modifier.height(8.dp))
        SecretField("Clave privada (Private key)", secret, { secret = it }, hidden = true)
        connect.error?.let { Notice(it, Modifier.padding(top = 12.dp), isError = true) }
        Spacer(Modifier.height(16.dp))
        Notice(
            if (hasDeviceLock) {
                "Las compras serán reales y puedes perder dinero. Cada orden te pedirá tu huella o el PIN del teléfono."
            } else {
                "Primero activa un bloqueo de pantalla (PIN, patrón o huella) en los ajustes del teléfono. Sin él, cualquiera que lo tome podría operar con tu dinero."
            },
            isError = !hasDeviceLock,
        )
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            "Conectar y usar dinero real", { onConnect(key, secret) }, Modifier.fillMaxWidth(),
            enabled = key.isNotBlank() && secret.isNotBlank() && hasDeviceLock, busy = connect.busy,
        )
    }
}

/** Todas las cuentas que la app puede usar, y cómo olvidarlas. */
@Composable
fun AccountsScreen(
    connected: Set<Mode>,
    hasKraken: Boolean,
    onBack: () -> Unit,
    onConnectAlpaca: (Mode) -> Unit,
    onForgetAlpaca: (Mode) -> Unit,
    onConnectKraken: () -> Unit,
    onForgetKraken: () -> Unit,
) {
    SubScreen("Cuentas", onBack) {
        Text("Conecta solo las que vayas a usar. Las claves quedan cifradas en este teléfono.", style = MaterialTheme.typography.bodyLarge)
        SectionTitle("Dinero real")
        AccountPanel("Alpaca", "Acciones y fondos de la bolsa", Mode.REAL in connected, { onConnectAlpaca(Mode.REAL) }, { onForgetAlpaca(Mode.REAL) })
        Spacer(Modifier.height(12.dp))
        AccountPanel("Kraken", "Criptomonedas", hasKraken, onConnectKraken, onForgetKraken)
        SectionTitle("Práctica")
        AccountPanel("Alpaca, cuenta de práctica", "Acciones con precios reales y dinero virtual. Es gratis", Mode.PRACTICA in connected, { onConnectAlpaca(Mode.PRACTICA) }, { onForgetAlpaca(Mode.PRACTICA) })
        Spacer(Modifier.height(12.dp))
        Notice("Para practicar con criptomonedas no hace falta ninguna cuenta.")
    }
}

@Composable
private fun AccountPanel(name: String, what: String, connected: Boolean, onConnect: () -> Unit, onForget: () -> Unit) {
    Panel {
        Text(name, style = MaterialTheme.typography.titleMedium)
        Text(what, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        if (connected) {
            Text("Conectada", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            LinkButton("Olvidar sus claves", onForget)
        } else {
            SecondaryButton("Conectar", onConnect)
        }
    }
}

@Composable
fun ConnectClaudeScreen(connect: ConnectUi, onBack: () -> Unit, onOpenLink: (String) -> Unit, onConnect: (String) -> Unit) {
    var key by remember { mutableStateOf("") }
    SubScreen("Conectar la IA", onBack) {
        Text(
            "Con tu propia clave, Claude lee noticias recientes, elige en qué invertir dentro de los topes de tu plan y te explica por qué. También responde qué comprar para cualquier concepto.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(8.dp))
        Step(1, "Crea una cuenta en la plataforma de Claude y agrega saldo. Se paga por uso, aparte de cualquier suscripción de Claude: cada revisión y cada pregunta gasta un poco de ese saldo.") {
            LinkButton("Abrir la plataforma de Claude", { onOpenLink(Links.CLAUDE_KEYS) })
        }
        Step(2, "Crea una clave de API y cópiala.")
        Step(3, "Pégala aquí. Se guarda cifrada en este teléfono.")
        Spacer(Modifier.height(8.dp))
        SecretField("Clave de Claude", key, { key = it }, hidden = true)
        connect.error?.let { Notice(it, Modifier.padding(top = 12.dp), isError = true) }
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Conectar la IA", { onConnect(key) }, Modifier.fillMaxWidth(), enabled = key.isNotBlank(), busy = connect.busy)
        Spacer(Modifier.height(16.dp))
        Notice("En cada revisión se envían a Anthropic tus posiciones, tu efectivo, tu presupuesto y tu perfil. No se envían tu nombre, tus claves ni tus criptomonedas. Anthropic las conserva normalmente 30 días. La IA se puede equivocar: por eso cada compra espera tu permiso.")
    }
}
