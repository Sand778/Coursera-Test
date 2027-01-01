package com.rutamall.nucleo.pantallas.local

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.pantallas.comercio.*
import com.rutamall.nucleo.pantallas.cuenta.*
import com.rutamall.nucleo.pantallas.inicio.*
import com.rutamall.nucleo.pantallas.mapa.*
import com.rutamall.nucleo.pantallas.ofertas.*
import com.rutamall.nucleo.pantallas.ruta.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*

fun aCentavos(t: String): Long? =
    t.trim()
        .removePrefix("$")
        .replace(',', '.')
        .toBigDecimalOrNull()
        ?.takeIf { it.signum() > 0 && it < java.math.BigDecimal(100_000) }
        ?.movePointRight(2)
        ?.setScale(0, java.math.RoundingMode.HALF_UP)
        ?.toLong()

@Composable
fun DialogoPrecio(cerrar: () -> Unit, listo: (String, Long) -> Unit) {
    var p by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }
    val v = aCentavos(c)
    AlertDialog(
        cerrar,
        title = { Text("Agregar un precio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    p,
                    { p = it.take(60) },
                    label = { Text("Producto") },
                    placeholder = { Text("Combo de tacos") },
                    singleLine = true,
                )
                OutlinedTextField(
                    c,
                    { c = it.take(9) },
                    label = { Text("Precio") },
                    prefix = { Text("$") },
                    singleLine = true,
                    isError = c.isNotEmpty() && v == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = { TextButton({ listo(p, v!!) }, enabled = p.isNotBlank() && v != null) { Text("Agregar") } },
        dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
    )
}

@Composable
internal fun Cifra(n: String, t: String, c: Color, modifier: Modifier) =
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = c, contentColor = Tono.Tinta) {
        Column(Modifier.padding(14.dp)) {
            Text(n, style = MaterialTheme.typography.headlineMedium)
            Text(t, style = MaterialTheme.typography.bodySmall)
        }
    }

@Composable
internal fun FilaComentario(k: Comentario, yo: String?, responder: (() -> Unit)?, borrar: () -> Unit) =
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Avatar(k.nombre, 30.dp)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    k.nombre,
                    Modifier.weight(1f, false),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    hace(k.fecha),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (k.demo) Ejemplo()
            }
            Text(k.texto, style = MaterialTheme.typography.bodyMedium)
            if (responder != null) TextButton(responder, contentPadding = PaddingValues(0.dp)) { Text("Responder") }
        }
        if (k.usuarioId == yo) IconButton(borrar) { Icon(Icons.Rounded.DeleteOutline, "Borrar", Modifier.size(20.dp)) }
    }
