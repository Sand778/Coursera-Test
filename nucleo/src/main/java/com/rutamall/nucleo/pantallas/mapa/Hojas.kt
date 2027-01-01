package com.rutamall.nucleo.pantallas.mapa

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material3.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.MallAbierto
import com.rutamall.nucleo.rutas.Rutas
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.comun.Presentado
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
                    "wc" -> txt(R.string.comun_banos)
                    "atm" -> txt(R.string.mapa_cajeros_automaticos)
                    "elevator" -> txt(R.string.comun_elevadores)
                    "escalator" -> txt(R.string.mapa_escaleras_electricas)
                    "exit" -> txt(R.string.mapa_entradas_y_salidas)
                    else -> txt(R.string.comun_servicios)
                },
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            IconButton(cerrar) { Icon(Icons.Rounded.Close, txt(R.string.comun_cerrar)) }
        }
        val vitrina by z.vitrina.collectAsStateWithLifecycle()
        Presentado(z, vitrina.presentaServicio(k))
        LazyColumn(Modifier.heightIn(max = 210.dp)) {
            items(l) { (i, s) ->
                val lejos = cost?.get(s.nodo)?.takeIf { it < Rutas.SIN_CAMINO }
                FilaMenu(
                    iconoServicio(k),
                    colorServicio(k),
                    s.name,
                    listOfNotNull(
                            m.nombrePiso(s.piso),
                            lejos?.let { txt(R.string.comun_a_distancia, Rutas.redondea(it.toInt().coerceAtLeast(1))) },
                            if (s.conf == 1) txt(R.string.mapa_ubicacion_aproximada) else null,
                        )
                        .joinToString(" · "),
                    fin = {
                        Icon(
                            Icons.Rounded.Directions,
                            txt(R.string.comun_como_llegar),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                ) {
                    ir(i)
                }
            }
        }
    }
}
