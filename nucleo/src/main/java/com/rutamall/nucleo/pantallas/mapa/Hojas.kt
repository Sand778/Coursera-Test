package com.rutamall.nucleo.pantallas.mapa

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.datos.MallAbierto
import com.rutamall.nucleo.rutas.Rutas
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.comun.colorServicio
import com.rutamall.nucleo.ui.comun.iconoServicio
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Los servicios de un tipo: primero los más cercanos si se sabe dónde está la persona. */
@Composable
internal fun ListaServicios(z: Piezas, a: MallAbierto, k: String, cerrar: () -> Unit, ir: (Int) -> Unit) {
    val m = a.mall
    val org = z.malls.origen
    val cost by
        produceState<DoubleArray?>(null, org, a) {
            value = org?.let { withContext(Dispatchers.Default) { a.rutas.costos(it) } }
        }
    val l =
        remember(a, k, cost) {
            m.servicios
                .withIndex()
                .filter { it.value.kind == k }
                .sortedBy { cost?.get(it.value.nodo) ?: it.value.piso.toDouble() }
        }
    Column(Modifier.padding(vertical = 10.dp)) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (k) {
                    "wc" -> "Baños"
                    "atm" -> "Cajeros automáticos"
                    "elevator" -> "Elevadores"
                    "escalator" -> "Escaleras eléctricas"
                    "exit" -> "Entradas y salidas"
                    else -> "Servicios"
                },
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            IconButton(cerrar) { Icon(Icons.Rounded.Close, "Cerrar") }
        }
        LazyColumn(Modifier.heightIn(max = 210.dp)) {
            items(l) { (i, s) ->
                val lejos = cost?.get(s.nodo)?.takeIf { it < Rutas.SIN_CAMINO }
                FilaMenu(
                    iconoServicio(k),
                    colorServicio(k),
                    s.name,
                    listOfNotNull(
                            m.nombrePiso(s.piso),
                            lejos?.let { "A ${Rutas.redondea(it.toInt().coerceAtLeast(1))}" },
                            if (s.conf == 1) "Ubicación aproximada" else null,
                        )
                        .joinToString(" · "),
                    fin = { Icon(Icons.Rounded.Directions, "Cómo llegar", tint = MaterialTheme.colorScheme.primary) },
                ) {
                    ir(i)
                }
            }
        }
    }
}
