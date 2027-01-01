package com.rutamall.creador.pantallas.comercial

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.oficina.Estudio
import com.rutamall.creador.oficina.FilaEstudio
import com.rutamall.creador.oficina.ReporteMall
import com.rutamall.creador.pantallas.EligeMall
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Par
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.comparte
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.puntos.miles
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Ejemplo
import com.rutamall.nucleo.ui.comun.Vacio
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Desde qué mes se cuenta. Siempre incluye el mes de hoy, menos «Mes pasado». */
enum class Periodo(val titulo: String, private val atras: Long, private val meses: Long) {
    ESTE("Este mes", 0, 1),
    PASADO("Mes pasado", 1, 1),
    TRES("3 meses", 2, 3),
    ANO("12 meses", 11, 12);

    fun fechas(hoy: LocalDate): Pair<LocalDate, LocalDate> {
        val desde = hoy.withDayOfMonth(1).minusMonths(atras)
        return desde to desde.plusMonths(meses).minusDays(1)
    }
}

class ReportesModelo(t: Taller) : ModeloTaller(t) {
    val malls
        get() = t.mapas.manifiesto.value.malls

    var reporte by mutableStateOf<ReporteMall?>(null)
        private set

    var estudio by mutableStateOf<List<FilaEstudio>?>(null)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    val minimo
        get() = t.publicada.actual.limites.minimoReporte

    /** Con los datos de ejemplo cargados, estas cifras son inventadas y hay que decirlo. */
    val deEjemplo
        get() = t.modoLocal && t.lab.piezas.ajustes.valor.value.demo

    fun hoy(): LocalDate = LocalDate.now(t.reloj)

    private suspend fun eventos(p: Periodo) = p.fechas(hoy()).let { (d, h) -> t.escaparate.eventos(d, h) }

    fun delMall(id: String, p: Periodo) {
        reporte = null
        hacer({ error = it }) {
            val l = eventos(p)
            reporte = ReporteMall(l, t.repaso.mall(id).first().mall, minimo)
            error = null
        }
    }

    fun deMercado(p: Periodo) {
        estudio = null
        hacer({ error = it }) {
            val l = eventos(p)
            val m = malls.map { t.repaso.mall(it.id).first().mall }
            estudio = withContext(Dispatchers.Default) { Estudio.filas(l, m, minimo) }
            error = null
        }
    }
}

@Composable
private fun Periodos(actual: Periodo, elige: (Periodo) -> Unit) =
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(Periodo.entries) { FilterChip(actual == it, { elige(it) }, { Text(it.titulo) }) }
    }

@Composable
private fun SinCifras(m: ReportesModelo) =
    Nota(
        "Todavía no hay visitas que contar. Se cuentan solo cuando «Medición anónima» está encendida y la persona " +
            "acepta. Lo que pasa menos de ${m.minimo} veces no se detalla."
    )

@Composable
fun PantallaReporteMall(t: Taller, nav: NavHostController) {
    val m = modeloDe { ReportesModelo(t) }
    val ctx = LocalContext.current
    var mallId by rememberSaveable { mutableStateOf(m.malls.first().id) }
    var periodo by rememberSaveable { mutableStateOf(Periodo.ESTE) }
    LaunchedEffect(mallId, periodo) { m.delMall(mallId, periodo) }
    Hoja("Reporte del mall", { nav.popBackStack() }) {
        item { EligeMall(m.malls, mallId) { mallId = it } }
        item { Periodos(periodo) { periodo = it } }
        m.error?.let { e ->
            item {
                Vacio(Icons.Rounded.CloudOff, "No se pudo cargar", e, boton = "Intentar otra vez") {
                    m.delMall(mallId, periodo)
                }
            }
        }
        val r = m.reporte ?: return@Hoja
        if (r.vacio) {
            item { SinCifras(m) }
            return@Hoja
        }
        if (m.deEjemplo) item { Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { Ejemplo() } }
        item {
            Tarjeta {
                Par("Fichas vistas", cifra(r.vistas, m.minimo), true)
                Par("Rutas pedidas", cifra(r.rutasPedidas, m.minimo), true)
                Par("Llegadas", cifra(r.llegadas, m.minimo), true)
            }
        }
        item { Horas(r.horas, m.minimo) }
        item { Ranking("Locales más buscados", r.buscados, m.minimo) }
        item { Ranking("Rutas más pedidas", r.visitados, m.minimo) }
        item { Ranking("Categorías más vistas", r.categorias, m.minimo) }
        item { Ranking("Lo que no encuentran", r.sinEncontrar, m.minimo) }
        item {
            BotonSol("Exportar", Icons.Rounded.TableChart, Modifier.fillMaxWidth().padding(16.dp)) {
                comparte(ctx, "reporte-$mallId.csv", "text/csv", r.csv(periodo.titulo).toByteArray())
            }
        }
    }
}

private fun cifra(n: Long?, minimo: Int) = n?.let { miles(it) } ?: "Menos de $minimo"

/** Las diez primeras, con una barra que deja comparar de un vistazo. */
@Composable
private fun Ranking(titulo: String, l: ReporteMall.Lista, minimo: Int) {
    if (l.filas.isEmpty() && l.pequenas == 0) return
    Tarjeta {
        Text(titulo, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        val mayor = l.filas.firstOrNull()?.second ?: 1
        l.filas.take(10).forEach { (n, v) ->
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Par(n.replaceFirstChar { it.uppercase() }, miles(v))
                Box(
                    Modifier.padding(top = 3.dp, bottom = 5.dp)
                        .fillMaxWidth((v.toFloat() / mayor).coerceAtLeast(.02f))
                        .height(8.dp)
                        .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
        if (l.pequenas > 0)
            Text(
                if (l.pequenas == 1) "Y otro con menos de $minimo."
                else "Y otros ${l.pequenas} con menos de $minimo cada uno.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
    }
}

/** Una columna por hora. Solo se escribe la cifra de la hora más fuerte; las demás se leen al tocarlas. */
@Composable
private fun Horas(l: List<Long?>, minimo: Int) {
    val mayor = l.maxOf { it ?: 0 }
    if (mayor == 0L) return
    var tocada by rememberSaveable(l) { mutableIntStateOf(l.indexOf(mayor)) }
    Tarjeta {
        Text("A qué hora usan la app", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        Text("${hora(tocada)}: ${cifra(l[tocada], minimo)}", style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth().height(110.dp), Arrangement.spacedBy(2.dp), Alignment.Bottom) {
            l.forEachIndexed { h, n ->
                Box(
                    Modifier.weight(1f)
                        .fillMaxHeight()
                        .clickable(onClickLabel = "Ver la cifra") { tocada = h }
                        .semantics { contentDescription = "${hora(h)}: ${cifra(n, minimo)}" },
                    Alignment.BottomCenter,
                ) {
                    Box(
                        Modifier.fillMaxWidth()
                            .fillMaxHeight((n ?: 0).toFloat() / mayor)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = if (h == tocada) 1f else .55f))
                    )
                }
            }
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            listOf(0, 6, 12, 18, 23).forEach { Text(hora(it), style = MaterialTheme.typography.labelSmall) }
        }
    }
}

private fun hora(h: Int): String =
    LocalTime.of(h, 0).format(DateTimeFormatter.ofPattern("h a", Locale.forLanguageTag("es"))).replace(".", "")

@Composable
fun PantallaEstudio(t: Taller, nav: NavHostController) {
    val m = modeloDe { ReportesModelo(t) }
    val ctx = LocalContext.current
    var periodo by rememberSaveable { mutableStateOf(Periodo.TRES) }
    LaunchedEffect(periodo) { m.deMercado(periodo) }
    Hoja("Estudio de mercado", { nav.popBackStack() }) {
        item { Nota("Totales por categoría, mall y mes. No nombra locales ni personas.") }
        item { Periodos(periodo) { periodo = it } }
        m.error?.let { e ->
            item {
                Vacio(Icons.Rounded.CloudOff, "No se pudo cargar", e, boton = "Intentar otra vez") {
                    m.deMercado(periodo)
                }
            }
        }
        val l = m.estudio ?: return@Hoja
        if (l.isEmpty()) {
            item { SinCifras(m) }
            return@Hoja
        }
        if (m.deEjemplo) item { Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { Ejemplo() } }
        item {
            BotonSol("Exportar ${l.size} filas", Icons.Rounded.TableChart, Modifier.fillMaxWidth().padding(16.dp)) {
                comparte(ctx, "estudio-de-mercado.csv", "text/csv", Estudio.csv(l, m.minimo).toByteArray())
            }
        }
        items(l) { f ->
            Tarjeta {
                Text(f.categoria, style = MaterialTheme.typography.titleMedium)
                Text("${f.mall} · ${f.mes}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Estudio.columnas.zip(f.cifras).forEach { (c, n) -> Par(c.first, cifra(n, m.minimo)) }
            }
        }
    }
}
