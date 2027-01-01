package com.rutamall.creador.pantallas.comercial

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.TableChart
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.datos.hojaCsv
import com.rutamall.creador.oficina.BoletoVisto
import com.rutamall.creador.oficina.monto
import com.rutamall.creador.oficina.problema
import com.rutamall.creador.pantallas.Campo
import com.rutamall.creador.pantallas.EligeMall
import com.rutamall.creador.pantallas.EligeVarios
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.comparte
import com.rutamall.creador.pantallas.mallDe
import com.rutamall.creador.pantallas.malls.estado
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.datos.Campana
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Publica
import com.rutamall.nucleo.datos.normalizado
import com.rutamall.nucleo.datos.nuevoId
import com.rutamall.nucleo.pantallas.local.aCentavos
import com.rutamall.nucleo.pantallas.mall.nombres
import com.rutamall.nucleo.puntos.dolaresCortos
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Interruptor
import com.rutamall.nucleo.ui.comun.Vacio

class CampanasModelo(t: Taller) : EscaparateModelo(t) {
    fun guarda(c: Campana, listo: () -> Unit) =
        cambia(if (c.estado == Publica.BORRADOR) "Borrador guardado." else "Publicada.", listo) { it.guarda(c) }

    fun termina(c: Campana) =
        cambia("Terminó. Los boletos se conservan.") { it.guarda(c.copy(estado = Publica.TERMINADO)) }

    fun borra(c: Campana) = cambia("Borrador borrado.") { it.borra(c) }

    fun exporta(ctx: Context, c: Campana) = hacer {
        val l = t.escaparate.boletos(c)
        if (l.isEmpty()) t.avisa("Todavía no hay boletos.")
        else
            comparte(
                ctx,
                "boletos-${c.nombre.normalizado().replace(' ', '-')}.csv",
                "text/csv",
                csvBoletos(l).toByteArray(),
            )
    }
}

/** La lista que se le entrega al mall para su sorteo. Trae datos de personas: se comparte solo con quien sortea. */
internal fun csvBoletos(l: List<BoletoVisto>): String =
    hojaCsv(
        listOf(listOf("Usuario", "Correo", "Comercio", "Fecha de compra", "Monto", "Boletos")) +
            l.map { listOf(it.usuario, it.correo, it.comercio, it.fecha, monto(it.centavos), it.cuantos) }
    )

@Composable
fun PantallaCampanas(t: Taller, nav: NavHostController) {
    val m = modeloDe { CampanasModelo(t) }
    LaunchedEffect(Unit) { m.carga() }
    val ctx = LocalContext.current
    var mallId by rememberSaveable { mutableStateOf(m.malls.first().id) }
    val l = m.todo?.campanas?.filter { it.mallId == mallId }
    Hoja("Campañas", { nav.popBackStack() }) {
        item { EligeMall(m.malls, mallId) { mallId = it } }
        m.error?.let { e ->
            item { Vacio(Icons.Rounded.CloudOff, "No se pudo cargar", e, boton = "Intentar otra vez") { m.carga() } }
        }
        item {
            BotonSol("Agregar", Icons.Rounded.Add, Modifier.fillMaxWidth().padding(16.dp)) {
                nav.navigate("campana/$mallId")
            }
        }
        if (l != null && l.isEmpty())
            item { Nota("La app cuenta los boletos de cada compra y te da la lista. El sorteo lo hace el mall.") }
        items(l.orEmpty().sortedBy { it.estado }, { it.id }) { c ->
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.nombre, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Estado(c.estado, c.desde, c.hasta, m.hoy().toString())
                }
                Text(
                    fechas(c.desde, c.hasta) + "\nUn boleto por cada ${dolaresCortos(c.centavosBoleto)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (c.estado != Publica.BORRADOR)
                    BotonBorde("Exportar boletos", Icons.Rounded.TableChart, Modifier.fillMaxWidth()) {
                        m.exporta(ctx, c)
                    }
                Acciones(c.estado, { nav.navigate("campana/$mallId?id=${c.id}") }, { m.termina(c) }) { m.borra(c) }
            }
        }
    }
}

@Composable
fun PantallaCampana(t: Taller, nav: NavHostController, mallId: String, id: String?) {
    val m = modeloDe { CampanasModelo(t) }
    LaunchedEffect(Unit) { m.carga() }
    val mall = m.mallDe(mallId)
    val todo = m.todo
    Hoja(if (id == null) "Campaña nueva" else "Editar la campaña", { nav.popBackStack() }) {
        m.error?.let { e ->
            item { Vacio(Icons.Rounded.CloudOff, "No se pudo cargar", e, boton = "Intentar otra vez") { m.carga() } }
        }
        if (mall != null && todo != null)
            item {
                val inicial = remember {
                    val hoy = m.hoy()
                    todo.campanas.firstOrNull { it.id == id }
                        ?: Campana(
                            nuevoId(),
                            mallId,
                            "",
                            desde = hoy.toString(),
                            hasta = hoy.plusDays(29).toString(),
                            centavosBoleto = 2_000,
                        )
                }
                Edita(m, inicial, mall) { nav.popBackStack() }
            }
    }
}

@Composable
private fun Edita(m: CampanasModelo, inicial: Campana, mall: Mall, listo: () -> Unit) {
    var c by rememberSaveable(stateSaver = guardado(Campana.serializer())) { mutableStateOf(inicial) }
    var monto by rememberSaveable { mutableStateOf(monto(inicial.centavosBoleto)) }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Campo("Nombre", c.nombre) { c = c.copy(nombre = it.take(80)) }
        Campo("Premios y reglas", c.detalle, ayuda = "${c.detalle.length} de 600", lineas = 3) {
            c = c.copy(detalle = it.take(600))
        }
        Campo("Un boleto por cada", monto, teclado = KeyboardType.Decimal, antes = "$") {
            monto = it.take(10)
            c = c.copy(centavosBoleto = aCentavos(monto) ?: 0)
        }
        EligeVarios("¿Dónde participa?", mall, c.locales) { c = c.copy(locales = it) }
        Fecha("Desde", c.desde) { c = c.copy(desde = it) }
        Fecha("Hasta", c.hasta) { c = c.copy(hasta = it) }
        Text("Autorización", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
        Text(
            "Un sorteo necesita permiso de la Junta de Control de Juegos. La app cuenta boletos; no sortea.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Campo("Número de la autorización", c.permiso) { c = c.copy(permiso = it.take(60)) }
    }
    Interruptor("Tengo la autorización", "Confirmo que está vigente y que el número es correcto.", c.autorizada) {
        c = c.copy(autorizada = it)
    }
    if (c.nombre.isNotBlank()) Muestra(c, mall)
    Guardar(
        c.estado,
        c.problema(false),
        m.guardando,
        { m.guarda(c.copy(nombre = c.nombre.trim(), permiso = c.permiso.trim(), estado = it), listo) },
        c.problema(true),
    )
}

@Composable
private fun Muestra(c: Campana, mall: Mall) = VistaPrevia {
    Tarjeta {
        Text(c.nombre, style = MaterialTheme.typography.headlineSmall)
        Text("Un boleto por cada ${dolaresCortos(c.centavosBoleto)}.", style = MaterialTheme.typography.titleMedium)
        Text(fechas(c.desde, c.hasta))
        if (c.detalle.isNotEmpty()) Text(c.detalle)
        Text(
            if (c.locales.isEmpty()) "Participa todo ${mall.name}." else "Participan: ${mall.nombres(c.locales)}.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
