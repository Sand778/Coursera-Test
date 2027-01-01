package com.rutamall.creador.pantallas.malls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.datos.dias
import com.rutamall.nucleo.datos.hora
import com.rutamall.nucleo.datos.horarioTexto
import com.rutamall.nucleo.ui.comun.Interruptor

private typealias Semana = List<List<Int>?>

/** Horario propio del local. Sin uno propio se usa el del mall. */
@Composable
internal fun Horario(propio: Semana?, delMall: Semana, cambia: (Semana?) -> Unit) {
    val base = if (delMall.size == DIAS) delMall else List(DIAS) { listOf(10 * 60, 20 * 60) }
    Column {
        Interruptor(
            "El mismo del mall",
            horarioTexto(base).joinToString("\n") { "${it.first}: ${it.second}" },
            propio == null,
        ) {
            cambia(if (it) null else base)
        }
        propio?.forEachIndexed { i, h ->
            Dia(dias()[i], h) { n -> cambia(propio.toMutableList().also { it[i] = n }) }
        }
        if (propio != null)
            TextButton({ cambia(List(DIAS) { propio[0] }) }, Modifier.padding(horizontal = 12.dp)) {
                Text("Copiar el lunes a toda la semana")
            }
    }
}

private enum class Extremo {
    ABRE,
    CIERRA,
}

@Composable
private fun Dia(nombre: String, h: List<Int>?, cambia: (List<Int>?) -> Unit) {
    var elige by remember { mutableStateOf<Extremo?>(null) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(nombre, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        if (h != null) {
            TextButton({ elige = Extremo.ABRE }) { Text(hora(h[0])) }
            Text("a")
            TextButton({ elige = Extremo.CIERRA }) { Text(hora(h[1])) }
        } else Text("Cerrado", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Switch(
            h != null,
            { cambia(if (it) listOf(10 * 60, 20 * 60) else null) },
            Modifier.semantics { contentDescription = "Abre el $nombre" },
        )
    }
    elige?.let { e ->
        val actual = h ?: return@let
        Reloj(if (e == Extremo.ABRE) actual[0] else actual[1], { elige = null }) { n ->
            // un cierre a las 12 de la noche es el final de ese mismo día
            val abre = if (e == Extremo.ABRE) n else actual[0]
            val cierra = if (e == Extremo.CIERRA) n.takeIf { it > 0 } ?: MEDIANOCHE else actual[1]
            if (cierra > abre) cambia(listOf(abre, cierra))
        }
    }
}

/** Escoge una hora del día, en minutos desde la medianoche. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Reloj(minutos: Int, cerrar: () -> Unit, elige: (Int) -> Unit) {
    val e = rememberTimePickerState(minutos / 60 % 24, minutos % 60, false)
    AlertDialog(
        cerrar,
        {
            TextButton({
                elige(e.hour * 60 + e.minute)
                cerrar()
            }) {
                Text("Aceptar")
            }
        },
        dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
        text = { TimePicker(e) },
    )
}

private const val DIAS = 7
private const val MEDIANOCHE = 24 * 60
