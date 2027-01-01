package com.rutamall.creador.pantallas.comercial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.config.pct
import com.rutamall.creador.oficina.EstadoCuenta
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Par
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.comparte
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun PantallaEstadoCuenta(t: Taller, nav: NavHostController) {
    val m = modeloDe { CobrosModelo(t) }
    LaunchedEffect(Unit) { m.carga() }
    val ctx = LocalContext.current
    var mall by rememberSaveable { mutableStateOf(m.malls.first().id) }
    var mes by rememberSaveable { mutableStateOf(YearMonth.from(m.hoy()).toString()) }
    val l = m.cobros
    val e =
        remember(l, mall, mes) {
            val nombre = m.malls.first { it.id == mall }.name
            EstadoCuenta(nombre, YearMonth.parse(mes), l.orEmpty().filter { it.mallId == mall }, m.config.parteMallPct)
        }
    Hoja("Estado de cuenta", { nav.popBackStack() }) {
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(m.malls) { FilterChip(mall == it.id, { mall = it.id }, { Text(it.name) }) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
                IconButton({ mes = e.mes.minusMonths(1).toString() }) {
                    Icon(Icons.Rounded.ChevronLeft, "Mes anterior")
                }
                Text(nombreMes(e.mes), style = MaterialTheme.typography.titleLarge)
                IconButton({ mes = e.mes.plusMonths(1).toString() }) {
                    Icon(Icons.Rounded.ChevronRight, "Mes siguiente")
                }
            }
        }
        item {
            Tarjeta {
                Par("Total cobrado", dolares(e.cobrado), true)
                Par("Parte del mall (${pct(e.partePct)})", dolares(e.parteMall), true)
                Par("Pendiente", dolares(e.pendiente))
            }
        }
        if (e.cobrados.isEmpty() && e.pendientes.isEmpty()) item { Nota("No hay cobros anotados en este mes.") }
        else
            item {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotonBorde("Hoja de cálculo", Icons.Rounded.TableChart, Modifier.weight(1f)) {
                        comparte(ctx, "${e.nombre}.csv", "text/csv", e.csv().toByteArray())
                    }
                    BotonSol("PDF", Icons.Rounded.PictureAsPdf, Modifier.weight(1f)) {
                        comparte(ctx, "${e.nombre}.pdf", "application/pdf", e.pdf())
                    }
                }
            }
        items(e.cobrados + e.pendientes, { it.id }) { c ->
            Tarjeta {
                Par(c.cliente, dolares(c.centavos))
                Text(
                    "${c.concepto}\n" +
                        (c.cobrado?.let { "Pagado el ${fechaLarga(it)}" } ?: "Vence el ${fechaLarga(c.vence)}"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

internal fun nombreMes(m: YearMonth) =
    m.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("es"))).replaceFirstChar { it.uppercase() }
