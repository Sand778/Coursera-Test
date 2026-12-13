package com.minerobtc.android.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.minerobtc.android.core.Format
import com.minerobtc.android.core.LogLevel
import com.minerobtc.android.core.MinerLog
import kotlinx.coroutines.delay

private val FAQ = listOf(
    "¿Cuánto voy a ganar?" to
        "Siendo honestos: casi seguro, nada. La red de Bitcoin es tan grande que un teléfono tardaría, en promedio, " +
        "muchísimo más que la edad del universo en encontrar un bloque. MineroBTC es real y si ocurriera el premio " +
        "completo (más de 3 BTC) iría a tu billetera, pero tómalo como un boleto de lotería, no como un ingreso. " +
        "La calculadora te muestra los números exactos.",
    "¿Usa inteligencia artificial para minar más rápido?" to
        "La optimización automática sí aprende, pero conviene entender qué puede y qué no puede hacer. Minar Bitcoin es " +
        "probar números al azar con la función SHA-256, que está hecha a propósito para que no exista ningún atajo: " +
        "ninguna IA puede «aprender» a acertar antes, porque si pudiera, Bitcoin entero se rompería. Así que nada " +
        "acelera el cálculo en sí ni mejora tu probabilidad de encontrar un bloque. Lo que sí se puede optimizar es " +
        "cuánto trabaja el teléfono sin recalentarse: si va a tope, se calienta, el sistema baja la velocidad del " +
        "procesador o la minería se pausa, y la velocidad media baja. La optimización automática aprende cómo se " +
        "calienta TU teléfono y mantiene el punto justo por debajo del límite, donde la velocidad sostenida es la " +
        "mayor. Es como un termostato que se ajusta solo. Puedes activarla o apagarla en Ajustes.",
    "¿Puede minar con el teléfono apagado?" to
        "No. Minar es hacer cálculos y un teléfono apagado no calcula nada; ninguna app puede hacerlo. Lo que sí hace " +
        "MineroBTC es seguir minando con la pantalla apagada, volver a empezar sola al encender el teléfono (si lo " +
        "activas en Ajustes) y reanudar sola después de cada pausa.",
    "¿Daña mi teléfono?" to
        "Minar mantiene el procesador trabajando, y el calor es lo que más envejece la batería. Por eso, de serie, " +
        "MineroBTC solo mina mientras el teléfono carga, a media intensidad, con la mitad de los núcleos y se pausa " +
        "si la batería pasa de 40 °C o si Android avisa de calor. Si notas el teléfono muy caliente, baja la intensidad.",
    "¿Qué es una «acción» (share)?" to
        "Es una prueba de que tu teléfono está trabajando de verdad. El pool te pide resultados mucho más fáciles que " +
        "un bloque completo para comprobar que estás minando; no se pagan, pero muestran que todo funciona.",
    "¿Qué es la «mejor dificultad»?" to
        "Es el mejor resultado que ha conseguido tu teléfono. Para ganar un bloque haría falta una dificultad de " +
        "más de cien billones; ver cómo sube tu récord es la forma de seguir tu «boleto de lotería».",
    "¿Qué pasa si encuentro un bloque?" to
        "El pool lo envía a la red de Bitcoin y la recompensa (unos 3,1 BTC más comisiones, menos la comisión del pool) " +
        "se envía directamente a tu dirección. Verás un aviso en la actividad reciente. Las monedas se pueden gastar " +
        "después de 100 bloques (unas 17 horas).",
    "¿Por qué no está en Google Play?" to
        "Las reglas de Google Play no permiten apps que minen criptomonedas en el propio teléfono. Por eso MineroBTC " +
        "se instala descargando el archivo APK. Es normal que Android te pida permiso para instalar apps de esa fuente.",
    "¿Necesito una cuenta?" to
        "No. Solo tu dirección de Bitcoin, que puedes copiar de cualquier billetera (opción «Recibir»). Nunca te " +
        "pediremos claves privadas ni palabras de recuperación: si alguien te las pide, es una estafa.",
    "¿Cómo la detengo del todo?" to
        "Pulsa «Detener» en el Panel o en la notificación. Si activaste «Empezar al encender el teléfono», desactívalo " +
        "en Ajustes para que no vuelva a empezar sola al reiniciar.",
    "¿Cuántos datos móviles usa?" to
        "Muy pocos: la conexión con el pool envía y recibe mensajes pequeños, del orden de unos pocos megas al día.",
)

@Composable
fun HelpScreen(contentPadding: PaddingValues) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard("Preguntas frecuentes") {
            FAQ.forEachIndexed { i, (question, answer) ->
                if (i > 0) HorizontalDivider(color = Tokens.colors.gridline)
                FaqItem(question, answer)
            }
        }
        LogCard()
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun FaqItem(question: String, answer: String) {
    var open by rememberSaveable(question) { mutableStateOf(false) }
    val c = Tokens.colors
    Column(
        Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable(role = Role.Button, onClickLabel = if (open) "Ocultar respuesta" else "Ver respuesta") { open = !open }
            .padding(vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(question, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = c.textSecondary)
        }
        if (open) {
            Text(answer, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun LogCard() {
    var lines by rememberSaveable { mutableStateOf(listOf<String>()) }
    LaunchedEffect(Unit) {
        while (true) {
            lines = MinerLog.recent().take(60).map { line ->
                val level = when (line.level) {
                    LogLevel.ERROR -> "ERROR "
                    LogLevel.WARN -> "AVISO "
                    else -> ""
                }
                "${Format.time(line.timeMillis)} $level${line.message}"
            }
            delay(2_000)
        }
    }
    val clipboard = LocalClipboardManager.current
    SectionCard("Registro técnico", subtitle = "Útil si algo falla: puedes copiarlo y compartirlo.") {
        if (lines.isEmpty()) {
            Text("Todavía no hay mensajes.", style = MaterialTheme.typography.bodyMedium, color = Tokens.colors.textSecondary)
        } else {
            Text(lines.take(25).joinToString("\n"), style = MonoStyle, color = Tokens.colors.textPrimary)
            TextButton(onClick = { clipboard.setText(AnnotatedString(lines.joinToString("\n"))) }) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                Text("  Copiar registro")
            }
        }
    }
}
