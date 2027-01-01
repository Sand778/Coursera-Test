package com.rutamall.nucleo.pantallas.local

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Comentario
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.Avatar
import com.rutamall.nucleo.ui.comun.Ejemplo
import com.rutamall.nucleo.ui.comun.Formulario
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.LocalReloj
import com.rutamall.nucleo.ui.comun.hace
import com.rutamall.nucleo.ui.tema.Tono
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.coroutines.flow.take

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
fun FormularioPrecio(cerrar: () -> Unit, modifier: Modifier = Modifier, listo: (String, Long) -> Unit) {
    var p by rememberSaveable { mutableStateOf("") }
    var c by rememberSaveable { mutableStateOf("") }
    val v = aCentavos(c)
    Formulario(
        txt(R.string.local_agregar_un_precio),
        txt(R.string.comun_agregar),
        p.isNotBlank() && v != null,
        cerrar,
        { if (v != null) listo(p, v) },
        modifier,
    ) {
        OutlinedTextField(
            p,
            { p = it.take(60) },
            Modifier.fillMaxWidth().testTag("precio-producto"),
            label = { Text(txt(R.string.local_producto)) },
            placeholder = { Text(txt(R.string.local_combo_de_tacos)) },
            singleLine = true,
        )
        OutlinedTextField(
            c,
            { c = it.take(9) },
            Modifier.fillMaxWidth().testTag("precio-valor"),
            label = { Text(txt(R.string.local_precio)) },
            prefix = { Text("$") },
            singleLine = true,
            isError = c.isNotEmpty() && v == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
    }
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
internal fun FilaComentario(
    k: Comentario,
    yo: String?,
    responder: (() -> Unit)?,
    reportar: (Comentario) -> Unit,
    borrar: () -> Unit,
) =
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
                    hace(k.fecha, LocalReloj.current.millis()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (k.oficial) Insignia(txt(R.string.local_del_local), Tono.Turquesa)
                if (k.demo) Ejemplo()
            }
            Text(k.texto, style = MaterialTheme.typography.bodyMedium)
            if (responder != null)
                TextButton(responder, contentPadding = PaddingValues(0.dp)) { Text(txt(R.string.local_responder)) }
        }
        if (k.usuarioId == yo)
            IconButton(borrar) { Icon(Icons.Rounded.DeleteOutline, txt(R.string.comun_borrar), Modifier.size(20.dp)) }
        else if (!k.demo) BotonReportar { reportar(k) }
    }
