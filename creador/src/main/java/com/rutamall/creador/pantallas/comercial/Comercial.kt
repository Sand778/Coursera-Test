package com.rutamall.creador.pantallas.comercial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.oficina.Aliado
import com.rutamall.creador.pantallas.Campo
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.malls.estado
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.datos.Suscripcion
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.puntos.dolaresCortos
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.Calendario
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.comun.Formulario
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.tema.Tono
import java.time.LocalDate

class ComercialModelo(t: Taller) : ModeloTaller(t) {
    var aliados by mutableStateOf<List<Aliado>?>(null)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    val planes
        get() = t.publicada.actual.planes

    fun hoy(): LocalDate = LocalDate.now(t.reloj)

    fun carga() {
        hacer({ error = it }) {
            aliados = t.oficina.aliados()
            error = null
        }
    }

    fun guarda(s: Suscripcion, listo: () -> Unit) = hacer {
        t.oficina.guarda(s)
        aliados = t.oficina.aliados()
        listo()
    }
}

@Composable
fun PantallaComercial(t: Taller, nav: NavHostController, dueno: Boolean) {
    val m = modeloDe { ComercialModelo(t) }
    LaunchedEffect(Unit) { m.carga() }
    var cambia by rememberSaveable { mutableStateOf<String?>(null) }
    val l = m.aliados
    Hoja("Comercial") {
        if (dueno) {
            item {
                FilaMenu(
                    Icons.Rounded.Payments,
                    Tono.Sol,
                    "Cobros",
                    "Lo cobrado y lo pendiente. La app no mueve dinero: solo lleva la cuenta.",
                ) {
                    nav.navigate("cobros")
                }
            }
            item {
                FilaMenu(
                    Icons.Rounded.Receipt,
                    Tono.Turquesa,
                    "Estado de cuenta por mall",
                    "Total, parte del mall y archivo para enviar.",
                ) {
                    nav.navigate("estado")
                }
            }
        }
        item { Seccion("Locales aliados") }
        m.error?.let { e ->
            item { Vacio(Icons.Rounded.CloudOff, "No se pudo cargar", e, boton = "Intentar otra vez") { m.carga() } }
        }
        if (l != null && l.isEmpty()) item { Nota("Todavía no hay locales aliados. Sus solicitudes llegan a «Hoy».") }
        items(l.orEmpty(), { it.comercio.id }) { a ->
            TarjetaAliado(m, a, dueno, cambia == a.comercio.id) {
                cambia = if (cambia == a.comercio.id) null else a.comercio.id
            }
        }
    }
}

@Composable
private fun TarjetaAliado(m: ComercialModelo, a: Aliado, dueno: Boolean, abierta: Boolean, abre: () -> Unit) = Tarjeta {
    val c = a.comercio
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(c.nombre, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        when (c.estado) {
            "APROBADO" -> Insignia("Aprobado", Color(0xFF14804A))
            "PENDIENTE" -> Insignia("Espera respuesta", Tono.Sol)
            else -> Insignia("Rechazado", Color(0xFF8A1F1B))
        }
    }
    Text("Contacto: ${c.contacto}")
    val p = a.plan
    val nombre = p?.let { s -> m.planes.firstOrNull { it.id == s.plan }?.nombre ?: s.plan }
    if (c.estado == "APROBADO")
        Text(
            when {
                p == null -> "Sin plan"
                p.hasta < m.hoy().toString() -> "Plan $nombre, venció el ${fechaLarga(p.hasta)}"
                else -> "Plan $nombre hasta el ${fechaLarga(p.hasta)}"
            },
            style = MaterialTheme.typography.titleSmall,
        )
    if (!p?.nota.isNullOrEmpty()) Text(p.nota, style = MaterialTheme.typography.bodyMedium)
    if (dueno && c.estado == "APROBADO") {
        if (abierta) CambiaPlan(m, a, abre)
        else
            BotonBorde(
                if (p == null) "Poner un plan" else "Cambiar el plan",
                modifier = Modifier.fillMaxWidth(),
                alTocar = abre,
            )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CambiaPlan(m: ComercialModelo, a: Aliado, cierra: () -> Unit) {
    val hoy = m.hoy()
    var plan by rememberSaveable { mutableStateOf(a.plan?.plan ?: m.planes.first().id) }
    var desde by rememberSaveable { mutableStateOf(a.plan?.desde ?: hoy.toString()) }
    var hasta by rememberSaveable { mutableStateOf(a.plan?.hasta ?: hoy.plusMonths(1).toString()) }
    var nota by rememberSaveable { mutableStateOf(a.plan?.nota.orEmpty()) }
    Formulario(
        "Plan de ${a.comercio.nombre}",
        "Guardar",
        hasta >= desde,
        cierra,
        { m.guarda(Suscripcion(a.comercio.localId, a.comercio.mallId, plan, desde, hasta, nota.trim()), cierra) },
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            m.planes.forEach { p ->
                FilterChip(
                    plan == p.id,
                    { plan = p.id },
                    { Text("${p.nombre} · ${dolaresCortos(p.centavosMes)} al mes") },
                )
            }
        }
        Fecha("Desde", desde) { desde = it }
        Fecha("Hasta", hasta) { hasta = it }
        Campo("Nota", nota) { nota = it.take(300) }
    }
}

/** Una fecha que se escoge en el calendario. */
@Composable
internal fun Fecha(titulo: String, valor: String, cambia: (String) -> Unit) {
    var abre by remember { mutableStateOf(false) }
    BotonBorde("$titulo: ${fechaLarga(valor)}", Icons.Rounded.CalendarMonth, Modifier.fillMaxWidth()) { abre = true }
    if (abre) Calendario(LocalDate.parse(valor), { abre = false }) { cambia(it.toString()) }
}
