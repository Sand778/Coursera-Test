package app.inversia.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.inversia.ui.components.LinkButton
import app.inversia.ui.components.Panel
import app.inversia.ui.components.SectionTitle

/** Lo que cambia por invertir desde Panamá. Datos revisados en enero de 2027. */
@Composable
fun PanamaScreen(onBack: () -> Unit, onOpenLink: (String) -> Unit) {
    SubScreen("Invertir desde Panamá", onBack) {
        Text(
            "Revisado en enero de 2027. Alpaca y Kraken pueden cambiar sus reglas: lo que diga su página al registrarte es lo que vale.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Topic(
            "Abrir tus cuentas",
            "Bolsa: Alpaca tiene previsto el RUC panameño en su registro, así que lo más probable es que te acepte. Lo sabrás con seguridad al llenar el formulario. Te pedirá cédula o pasaporte y dirección.",
            "Criptomonedas: Alpaca no las ofrece en Panamá. Por eso la app usa Kraken, que sí atiende al país.",
            "Abre las dos con tu nombre tal como sale en tu cédula y en tu banco. Si no coincide, devuelven los depósitos.",
        )
        Topic(
            "Depositar",
            "El ACH de Panamá no llega a Alpaca ni a Kraken: solo mueve dinero entre bancos panameños. El ACH que ellos aceptan es el de bancos de Estados Unidos.",
            "Lo que funciona es una transferencia internacional en dólares desde tu banco. Como el balboa vale un dólar, no pierdes en el cambio. Pregunta antes cuánto cobra tu banco: conviene enviar montos grandes y pocas veces.",
            "Con tarjeta solo puedes comprar criptomonedas, en la página de Kraken, y sale más caro.",
        )
        Topic(
            "Retirar",
            "Se hace en la página de Alpaca o de Kraken, por transferencia a una cuenta a tu nombre. Esta app no puede sacar dinero, a propósito.",
        )
        Topic(
            "Impuestos",
            "Al abrir la cuenta firmas el formulario W-8BEN, que dice que no vives en Estados Unidos.",
            "Dividendos: Estados Unidos descuenta 30 % antes de pagártelos, porque no tiene tratado con Panamá. Alpaca lo hace solo.",
            "Ganancias al vender: por lo general Estados Unidos no cobra a quien vive fuera, y Panamá no grava lo que se gana en el exterior.",
            "Herencia: si tienes más de $60,000 en acciones de Estados Unidos, tu familia podría tener que declararlas allá.",
            "Confírmalo con un contador: depende de tu caso.",
        )
        Topic(
            "Horarios",
            "La bolsa abre de lunes a viernes. De noviembre a marzo, de 9:30 a. m. a 4:00 p. m. hora de Panamá; el resto del año, de 8:30 a. m. a 3:00 p. m. Cambia porque Estados Unidos mueve su reloj y Panamá no.",
            "Si compras con la bolsa cerrada, la orden espera a que abra. Las criptomonedas se negocian a toda hora.",
        )
        Spacer(Modifier.height(16.dp))
        LinkButton("Abrir Alpaca", { onOpenLink(Links.ALPACA_SIGNUP) })
        LinkButton("Abrir Kraken", { onOpenLink(Links.KRAKEN) })
    }
}

@Composable
private fun Topic(title: String, vararg lines: String) {
    SectionTitle(title)
    Panel {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
        }
    }
}
