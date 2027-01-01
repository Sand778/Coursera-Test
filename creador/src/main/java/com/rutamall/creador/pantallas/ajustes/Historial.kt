package com.rutamall.creador.pantallas.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.datos.Anotacion
import com.rutamall.creador.datos.VersionConfig
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Selva
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.config.Configuraciones
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.datos.hora
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.tema.Tono
import java.time.Instant

class HistorialModelo(t: Taller) : ModeloTaller(t) {
    val versiones = t.ediciones.historial.mantener(null)
}

@Composable
fun PantallaHistorial(t: Taller, nav: NavHostController) {
    val m = modeloDe { HistorialModelo(t) }
    val l = m.versiones.collectAsStateWithLifecycle().value ?: return
    Hoja("Historial", { nav.popBackStack() }) {
        if (l.isEmpty()) item { Nota("Aquí quedará cada configuración que publiques o pases a Pruebas.") }
        val actuales = l.groupBy { it.canal }.map { it.value.first().id }.toSet()
        items(l, { it.id }) { v ->
            TarjetaVersion(v, v.id in actuales) { nav.navigate("publicar/${v.canal}?version=${v.id}") }
        }
    }
}

@Composable
private fun TarjetaVersion(v: VersionConfig, actual: Boolean, vuelve: () -> Unit) = Tarjeta {
    val publico = v.canal == Configuraciones.PUBLICO
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Versión ${v.version}", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        Insignia(if (publico) "Público" else "Pruebas", if (publico) Selva else Tono.Sol)
    }
    Text(v.nota.ifEmpty { "Configuración inicial" })
    Text(
        listOf(v.autor, cuando(v.fecha)).filter { it.isNotEmpty() }.joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (actual) Text("Es la que está puesta.", style = MaterialTheme.typography.titleSmall)
    else BotonBorde("Volver a esta versión", Icons.Rounded.History, Modifier.fillMaxWidth(), alTocar = vuelve)
}

internal fun cuando(ms: Long): String {
    val t = Instant.ofEpochMilli(ms).atZone(ZONA_PANAMA)
    return "${fechaLarga(t.toLocalDate().toString())}, ${hora(t.hour * 60 + t.minute)}"
}

class BitacoraModelo(t: Taller) : ModeloTaller(t) {
    var anotaciones by mutableStateOf<List<Anotacion>?>(null)
        private set

    init {
        hacer { anotaciones = t.oficina.bitacora() }
    }
}

@Composable
fun PantallaBitacora(t: Taller, nav: NavHostController) {
    val m = modeloDe { BitacoraModelo(t) }
    Hoja("Bitácora", { nav.popBackStack() }) {
        val l = m.anotaciones ?: return@Hoja
        if (l.isEmpty()) item { Nota("Aquí quedará quién hizo qué y cuándo.") }
        items(l, { it.id }) { a ->
            Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text(accion(a.accion), style = MaterialTheme.typography.titleMedium)
                if (a.detalle.isNotEmpty()) Text(a.detalle)
                Text(
                    "${a.quien.ifEmpty { "Panel de Supabase" }} · ${cuando(a.fecha)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** El servidor anota con una clave corta; en el teléfono ya viene escrito. */
internal fun accion(a: String) =
    when (a) {
        "CONFIG_PUBLICO" -> "Publicó la configuración"
        "CONFIG_PRUEBAS" -> "Pasó la configuración a Pruebas"
        "COMERCIO_APROBADO" -> "Aprobó un comercio"
        "COMERCIO_RECHAZADO" -> "Rechazó un comercio"
        "FACTURA_APROBADA" -> "Aprobó una factura"
        "FACTURA_RECHAZADA" -> "Rechazó una factura"
        "POSICION_FIJADA" -> "Aceptó una posición"
        "POSICION_DESCARTADA" -> "Descartó una posición"
        "PLAN" -> "Cambió un plan"
        "COBRO" -> "Registró un cobro"
        "COBRO_BORRADO" -> "Borró un cobro"
        "EQUIPO" -> "Cambió el equipo"
        "EQUIPO_QUITADO" -> "Quitó a alguien del equipo"
        else -> a
    }
