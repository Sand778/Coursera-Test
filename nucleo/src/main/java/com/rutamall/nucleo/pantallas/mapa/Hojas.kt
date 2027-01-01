package com.rutamall.nucleo.pantallas.mapa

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
import com.rutamall.nucleo.pantallas.local.*
import com.rutamall.nucleo.pantallas.ofertas.*
import com.rutamall.nucleo.pantallas.ruta.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*

@Composable
internal fun ListaServicios(e: Estado, a: MallAbierto, k: String, cerrar: () -> Unit, ir: (Int) -> Unit) {
    val m = a.mall
    val org = e.origen
    val cost = remember(org, a) { org?.let { a.rutas.costos(it) } }
    val l =
        m.servicios
            .withIndex()
            .filter { it.value.kind == k }
            .sortedBy { cost?.get(it.value.nodo) ?: it.value.piso.toDouble() }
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
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
            )
            IconButton(cerrar) { Icon(Icons.Rounded.Close, "Cerrar") }
        }
        LazyColumn(Modifier.heightIn(max = 210.dp)) {
            items(l) { (i, s) ->
                Row(
                    Modifier.fillMaxWidth().clickable { ir(i) }.padding(horizontal = 20.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Redondel(iconoServicio(k), colorServicio(k), 36.dp)
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            m.nombrePiso(s.piso) +
                                (cost
                                    ?.get(s.nodo)
                                    ?.takeIf { it < 1e6 }
                                    ?.let { " · a ${Rutas.redondea(it.toInt().coerceAtLeast(1))}" } ?: "") +
                                if (s.conf == 1) " · por confirmar" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Rounded.Directions, "Cómo llegar", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
internal fun DialogoAuto(e: Estado, a: MallAbierto, piso: Int, yo: Yo?, cerrar: () -> Unit, ir: () -> Unit) {
    val m = a.mall
    val hay = e.lugarAuto()
    val ent = m.servicios.filter { it.kind == "exit" }
    var i by remember { mutableIntStateOf(0) }
    var nota by remember { mutableStateOf(e.prefs.value.estacionado?.nota.orEmpty()) }
    AlertDialog(
        cerrar,
        title = { Text("¿Dónde dejaste el auto?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Elige la entrada más cercana a tu puesto.", style = MaterialTheme.typography.bodyMedium)
                ent.forEachIndexed { k, s ->
                    Row(
                        Modifier.fillMaxWidth()
                            .selectable(i == k, role = Role.RadioButton) { i = k }
                            .heightIn(min = 44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(i == k, null)
                        Spacer(Modifier.width(10.dp))
                        Text(s.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                OutlinedTextField(
                    nota,
                    { nota = it.take(60) },
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    label = { Text("Nota (opcional)") },
                    placeholder = { Text("Nivel 2, columna C14") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton({
                ent.getOrNull(i)?.let { e.estacionar(Punto(it.x, it.y), it.piso, nota) }
                cerrar()
            }) {
                Text("Guardar")
            }
        },
        dismissButton = {
            if (hay != null)
                Row {
                    TextButton({
                        e.olvidarAuto()
                        cerrar()
                    }) {
                        Text("Olvidar")
                    }
                    TextButton({
                        cerrar()
                        ir()
                    }) {
                        Text("Llévame")
                    }
                }
            else TextButton(cerrar) { Text("Cancelar") }
        },
    )
}
