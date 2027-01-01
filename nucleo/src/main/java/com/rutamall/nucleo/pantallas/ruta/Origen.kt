package com.rutamall.nucleo.pantallas.ruta

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.rutamall.nucleo.pantallas.mapa.*
import com.rutamall.nucleo.pantallas.ofertas.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*
import kotlinx.coroutines.launch

@Composable
fun ElegirOrigen(e: Estado, a: MallAbierto, alElegir: (Lugar) -> Unit) {
    val m = a.mall
    var t by remember { mutableStateOf("") }
    var busca by remember { mutableStateOf(false) }
    var nota by remember { mutableStateOf<String?>(null) }
    val pedir =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (e.z.ubicacion.permisoGps()) busca = true
            else nota = "Sin permiso de ubicación. Elige una tienda que tengas al frente."
        }
    LaunchedEffect(busca) {
        if (!busca) return@LaunchedEffect
        nota = "Buscando señal…"
        if (!e.z.ubicacion.gpsEncendido()) {
            nota = "Enciende la ubicación del teléfono o elige una tienda que tengas al frente."
            busca = false
            return@LaunchedEffect
        }
        var mejor: Gps? = null
        kotlinx.coroutines.withTimeoutOrNull(8_000) {
            e.z.ubicacion.gps().collect { g -> if (mejor == null || g.error < mejor!!.error) mejor = g }
        }
        val g = mejor
        busca = false
        if (g == null) {
            nota = "No llega señal aquí adentro. Elige una tienda que tengas al frente."
            return@LaunchedEffect
        }
        val p = m.aMetros(g.lat, g.lon)
        val f = m.pisos.first { it.id >= 1 }.id
        val d = a.rutas.distancia(p, f)
        when {
            d > 150 ->
                nota =
                    "Estás a ${if (d > 2000) "${(d / 1000).toInt()} km" else "${d.toInt()} m"} de ${m.short}. " +
                        "Para planear, elige una entrada."
            g.error > 35 ->
                nota = "La señal es débil (±${g.error.toInt()} m). Mejor elige una tienda que tengas al frente."
            else -> alElegir(Lugar("Tu ubicación (±${g.error.toInt()} m)", listOf(a.rutas.nodoCercano(p, f)), p, f))
        }
    }
    val l = remember(t, a) { if (t.isBlank()) emptyList() else a.buscador.buscar(t, limite = 25) }
    LazyColumn(Modifier.fillMaxWidth().imePadding(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Text("¿Dónde estás?", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.headlineMedium)
            Text(
                "Mira a tu alrededor y busca la tienda que tienes al frente.",
                Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            OutlinedTextField(
                t,
                { t = it },
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).testTag("frente-a"),
                placeholder = { Text("Estoy frente a…") },
                leadingIcon = { Icon(Icons.Rounded.Storefront, null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
        }
        items(l, key = { it.id }) { FilaLocal(it, m, alTocar = { alElegir(Lugar.de(it)) }) }
        if (t.isBlank()) {
            item {
                Opcion(
                    Icons.Rounded.MyLocation,
                    Tono.Cobalto,
                    if (busca) "Buscando señal…" else "Usar mi ubicación",
                    nota ?: "Funciona mejor cerca de las entradas",
                ) {
                    if (e.z.ubicacion.permisoGps()) busca = true
                    else
                        pedir.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            )
                        )
                }
            }
            e.lugarAuto()?.let { c ->
                item {
                    Opcion(
                        Icons.Rounded.DirectionsCar,
                        Tono.Tinta2,
                        "Mi auto",
                        e.prefs.value.estacionado?.nota?.ifEmpty { null } ?: m.nombrePiso(c.piso),
                    ) {
                        alElegir(c)
                    }
                }
            }
            item { Seccion("Entradas") }
            items(m.servicios.filter { it.kind == "exit" }) { s ->
                Opcion(Icons.Rounded.MeetingRoom, colorServicio("exit"), s.name, m.nombrePiso(s.piso)) {
                    alElegir(s.lugar())
                }
            }
        }
    }
}

@Composable
private fun Opcion(i: ImageVector, c: Color, t: String, d: String, f: () -> Unit) =
    Row(
        Modifier.fillMaxWidth().clickable(onClick = f).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Redondel(i, c)
        Column {
            Text(t, style = MaterialTheme.typography.titleMedium)
            Text(d, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
