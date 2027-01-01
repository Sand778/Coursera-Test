package com.rutamall.nucleo.pantallas.ruta

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.MallAbierto
import com.rutamall.nucleo.datos.lugar
import com.rutamall.nucleo.rutas.Aqui
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.PERMISOS_GPS
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.FilaLocal
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.comun.LecturaQr
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.colorServicio
import com.rutamall.nucleo.ui.comun.rememberLectorQr
import com.rutamall.nucleo.ui.tema.Tono
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** «¿Dónde estás?»: una tienda que se ve cerca, el GPS, un código QR o una entrada. */
@Composable
fun ElegirOrigen(z: Piezas, a: MallAbierto, destino: String, volver: () -> Unit, alElegir: (Lugar) -> Unit) {
    val m = a.mall
    val funciones by z.funciones.collectAsStateWithLifecycle()
    var t by rememberSaveable { mutableStateOf("") }
    val l = remember(t, a) { if (t.isBlank()) emptyList() else a.buscador.buscar(t, limite = 25) }
    BackHandler(onBack = volver)
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        Encabezado("A $destino", volver)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 20.dp, bottom = 32.dp)) {
            item {
                Text(
                    "¿Dónde estás?",
                    Modifier.padding(horizontal = 20.dp).semantics { heading() },
                    style = MaterialTheme.typography.displaySmall,
                )
                Text(
                    "Escribe una tienda que tengas al frente.",
                    Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
            if (t.isNotBlank()) {
                items(l, key = { it.id }) { FilaLocal(it, m, alTocar = { alElegir(Lugar.de(it)) }) }
                if (l.isEmpty())
                    item {
                        Text(
                            "No encontramos “$t”. Prueba con otra tienda cercana.",
                            Modifier.padding(20.dp),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                return@LazyColumn
            }
            item { PorGps(z, a, alElegir) }
            if (Funcion.QR_UBICACION in funciones) item { PorQr(z, m, alElegir) }
            z.malls.auto("Tu auto")?.let { c ->
                item {
                    FilaMenu(
                        Icons.Rounded.DirectionsCar,
                        Tono.TurquesaOscuro,
                        c.nombre,
                        z.ajustes.valor.value.estacionado?.nota?.ifEmpty { null } ?: m.nombrePiso(c.piso),
                    ) {
                        alElegir(c)
                    }
                }
            }
            item { Seccion("En una entrada") }
            items(m.servicios.filter { it.kind == "exit" }) { s ->
                FilaMenu(Icons.Rounded.MeetingRoom, colorServicio("exit"), s.name, m.nombrePiso(s.piso)) {
                    alElegir(s.lugar())
                }
            }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
    }
}

@Composable
private fun PorGps(z: Piezas, a: MallAbierto, alElegir: (Lugar) -> Unit) {
    val m = a.mall
    val alcance = rememberCoroutineScope()
    var nota by remember { mutableStateOf<String?>(null) }
    fun buscar() {
        if (!z.ubicacion.gpsEncendido()) {
            nota = "Enciende la ubicación del teléfono o escribe una tienda que tengas al frente."
            return
        }
        nota = "Buscando señal…"
        alcance.launch {
            val g = z.ubicacion.mejor(8_000)
            val f = m.pisos.first { it.id >= 1 }.id
            val p = g?.let { m.aMetros(it.lat, it.lon) }
            val d = p?.let { a.rutas.distancia(it, f) } ?: 0.0
            when {
                g == null || p == null -> nota = "No llega señal aquí adentro. Escribe una tienda que tengas al frente."
                d > 150 -> nota = "Estás a ${lejos(d)} de ${m.short}. Para planear, elige una entrada."
                g.error > 35 -> nota = "La señal es débil. Mejor escribe una tienda que tengas al frente."
                else -> alElegir(Lugar("Tu ubicación", listOf(a.rutas.nodoCercano(p, f)), p, f))
            }
        }
    }
    val pedir =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (z.ubicacion.permisoGps()) buscar()
            else nota = "Sin permiso de ubicación. Escribe una tienda que tengas al frente."
        }
    FilaMenu(
        Icons.Rounded.MyLocation,
        Tono.Cobalto,
        "Usar mi ubicación",
        nota ?: "Funciona mejor cerca de las entradas",
        fin = null,
    ) {
        if (z.ubicacion.permisoGps()) buscar() else pedir.launch(PERMISOS_GPS)
    }
}

private fun lejos(metros: Double) = if (metros > 2000) "${(metros / 1000).toInt()} km" else "${metros.toInt()} m"

@Composable
private fun PorQr(z: Piezas, m: Mall, alElegir: (Lugar) -> Unit) {
    var nota by remember { mutableStateOf<String?>(null) }
    val leer = rememberLectorQr { r ->
        nota =
            when (r) {
                LecturaQr.SinCamara -> "No encontramos la cámara. Escribe una tienda que tengas al frente."
                LecturaQr.SinCodigo -> "No vimos un código en la foto. Acércate más y prueba otra vez."
                is LecturaQr.Leido -> {
                    val aqui = Aqui.de(r.texto)
                    val s = aqui?.let { q -> m.servicios.firstOrNull { it.id == q.punto } }
                    when {
                        aqui == null -> "Ese código no es de RutaMall+. Busca el letrero «Usted está aquí»."
                        aqui.mall != m.id -> "Ese código es de otro mall."
                        s == null -> "No conocemos ese punto. Escribe una tienda que tengas al frente."
                        else -> {
                            alElegir(s.lugar())
                            null
                        }
                    }
                }
            }
    }
    FilaMenu(
        Icons.Rounded.QrCodeScanner,
        Tono.Coral,
        "Escanear un código QR",
        nota ?: "Busca el letrero «Usted está aquí»",
        fin = null,
        alTocar = leer,
    )
}
