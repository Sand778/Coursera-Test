package com.rutamall.creador.pantallas.comercial

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.pantallas.EligeMall
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.Selva
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.mallDe
import com.rutamall.creador.pantallas.malls.estado
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Publica
import com.rutamall.nucleo.datos.TipoEspacio
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.comun.encima
import com.rutamall.nucleo.ui.tema.Tono
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

class EspaciosModelo(t: Taller) : EscaparateModelo(t) {
    fun guarda(e: Espacio, foto: ByteArray?, listo: () -> Unit) =
        cambia(if (e.estado == Publica.BORRADOR) "Borrador guardado." else "Publicado.", listo) { it.guarda(e, foto) }

    fun termina(e: Espacio) =
        cambia("Terminó. El espacio queda libre.") { it.guarda(e.copy(estado = Publica.TERMINADO)) }

    fun borra(e: Espacio) = cambia("Borrador borrado.") { it.borra(e) }
}

/** El lunes de esa semana: los anuncios de inicio se venden de lunes a domingo. */
internal fun LocalDate.lunes(): LocalDate = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

private const val SEMANAS = 5

/** Qué está vendido y qué está libre en un mall, semana por semana. */
@Composable
fun PantallaEspacios(t: Taller, nav: NavHostController) {
    val m = modeloDe { EspaciosModelo(t) }
    LaunchedEffect(Unit) { m.carga() }
    var mallId by rememberSaveable { mutableStateOf(m.malls.first().id) }
    var primera by rememberSaveable { mutableStateOf(m.hoy().lunes().toString()) }
    val mall = m.mallDe(mallId)
    val semanas = List(SEMANAS) { LocalDate.parse(primera).plusWeeks(it.toLong()) }
    val mios = m.todo?.espacios?.filter { it.mallId == mallId }
    fun nuevo(tipo: TipoEspacio, clave: String, desde: LocalDate) =
        nav.navigate("espacio/$mallId?tipo=${tipo.name}&clave=${Uri.encode(clave)}&desde=$desde")
    Hoja("Destacados y anuncios", { nav.popBackStack() }) {
        item { EligeMall(m.malls, mallId) { mallId = it } }
        m.error?.let { e ->
            item { Vacio(Icons.Rounded.CloudOff, "No se pudo cargar", e, boton = "Intentar otra vez") { m.carga() } }
        }
        // sin saber qué está vendido, decir «Libre» sería mentir
        if (mios == null) return@Hoja
        item {
            Semanario(semanas, mios, mall, { primera = semanas.first().plusWeeks(it).toString() }, ::nuevo) {
                nav.navigate("espacio/$mallId?id=${it.id}")
            }
        }
        item {
            BotonSol("Apartar un espacio", Icons.Rounded.Add, Modifier.fillMaxWidth().padding(16.dp)) {
                nav.navigate("espacio/$mallId")
            }
        }
        val hoy = m.hoy().toString()
        val (viejos, vigentes) = mios.partition { it.estado == Publica.TERMINADO || it.hasta < hoy }
        items(vigentes, { it.id }) { e -> TarjetaEspacio(m, e, mall, nav) }
        if (viejos.isNotEmpty()) item { Seccion("Terminados") }
        items(viejos.asReversed().take(20), { it.id }) { e -> TarjetaEspacio(m, e, mall, nav) }
    }
}

/** Una línea por cada lugar que se vende. El anuncio de inicio siempre está: es el que se ofrece primero. */
@Composable
private fun Semanario(
    semanas: List<LocalDate>,
    l: List<Espacio>,
    mall: Mall?,
    mueve: (Long) -> Unit,
    nuevo: (TipoEspacio, String, LocalDate) -> Unit,
    abre: (Espacio) -> Unit,
) = Tarjeta {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton({ mueve(-SEMANAS.toLong()) }) { Icon(Icons.Rounded.ChevronLeft, "Semanas anteriores") }
        Text(
            "${corta(semanas.first())} al ${corta(semanas.last().plusDays(6))}",
            Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
        IconButton({ mueve(SEMANAS.toLong()) }) { Icon(Icons.Rounded.ChevronRight, "Semanas siguientes") }
    }
    val aVista = l.filter {
        it.estado != Publica.TERMINADO &&
            it.desde <= semanas.last().plusDays(6).toString() &&
            it.hasta >= semanas.first().toString()
    }
    val lineas = (listOf(TipoEspacio.INICIO to "") + aVista.map { it.tipo to it.clave }).distinct()
    lineas.forEach { (tipo, clave) ->
        val suyos = aVista.filter { it.tipo == tipo && it.clave == clave }
        Text(
            suyos.firstOrNull()?.lugar(mall) ?: tipo.titulo,
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleSmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            semanas.forEach { s ->
                val fin = s.plusDays(6).toString()
                val e = suyos.firstOrNull { it.desde <= fin && it.hasta >= s.toString() }
                Celda(s, e, Modifier.weight(1f)) { if (e == null) nuevo(tipo, clave, s) else abre(e) }
            }
        }
    }
    Leyenda()
}

@Composable
private fun Celda(semana: LocalDate, e: Espacio?, modifier: Modifier, toca: () -> Unit) {
    val forma = RoundedCornerShape(10.dp)
    val color = e?.color ?: Color.Transparent
    val quien =
        when (e?.estado) {
            null -> "libre"
            Publica.BORRADOR -> "apartada para ${e.titulo}"
            else -> "vendida a ${e.titulo}"
        }
    val dice = "Semana del ${corta(semana)}: $quien"
    Column(
        modifier
            .heightIn(min = 52.dp)
            .clip(forma)
            .background(color)
            .then(if (e == null) Modifier.border(1.dp, MaterialTheme.colorScheme.outline, forma) else Modifier)
            .clickable(role = Role.Button, onClick = toca)
            .semantics { contentDescription = dice }
            .padding(5.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        val tinta = if (e == null) MaterialTheme.colorScheme.onSurfaceVariant else color.encima()
        val mudo = Modifier.clearAndSetSemantics {}
        Text(corta(semana), mudo, color = tinta, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        Text(
            e?.titulo ?: "Libre",
            mudo,
            color = tinta,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val Espacio.color
    get() = if (estado == Publica.BORRADOR) Tono.Sol else Selva

@Composable
private fun Leyenda() =
    Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        listOf("Publicado" to Selva, "Borrador" to Tono.Sol).forEach { (n, c) ->
            Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(c))
            Text(n, style = MaterialTheme.typography.bodySmall)
        }
    }

internal fun corta(d: LocalDate): String =
    d.format(DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es"))).replace(".", "")

@Composable
private fun TarjetaEspacio(m: EspaciosModelo, e: Espacio, mall: Mall?, nav: NavHostController) = Tarjeta {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(e.titulo, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Estado(e.estado, e.desde, e.hasta, m.hoy().toString())
    }
    Text(e.lugar(mall) + "\n" + fechas(e.desde, e.hasta), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Acciones(e.estado, { nav.navigate("espacio/${e.mallId}?id=${e.id}") }, { m.termina(e) }) { m.borra(e) }
}
