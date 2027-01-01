package com.rutamall.nucleo.pantallas.local

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Precio
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Motivo
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.Ejemplo
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.LocalReloj
import com.rutamall.nucleo.ui.comun.hace
import com.rutamall.nucleo.ui.conCuenta
import com.rutamall.nucleo.ui.tema.Tono
import kotlinx.coroutines.flow.map

internal fun LazyListScope.precios(
    z: Piezas,
    m: LocalModelo,
    mallId: String,
    precios: List<Precio>,
    yo: String?,
    nav: NavHostController,
) {
    item {
        Column(
            Modifier.padding(horizontal = 20.dp).padding(top = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Promedios(m, precios)
            if (m.agregaPrecio) FormularioPrecio({ m.agregaPrecio = false }) { p, c -> m.precio(mallId, p, c) }
            else
                BotonBorde(txt(R.string.local_agregar_un_precio), Icons.Rounded.Add, Modifier.fillMaxWidth()) {
                    nav.conCuenta(z, Motivo.OPINAR) { m.agregaPrecio = true }
                }
        }
    }
    // la lista de la tienda va por secciones, como un menú; lo demás, debajo
    var seccion = ""
    precios.forEach { p ->
        if (p.oficial && p.seccion.isNotEmpty() && p.seccion != seccion) {
            seccion = p.seccion
            item(key = "s-$seccion") {
                Text(
                    p.seccion,
                    Modifier.padding(horizontal = 20.dp).padding(top = 14.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        item(key = p.id) {
            FilaPrecio(p, p.usuarioId == yo, { m.reporta("PRECIO", p.id) }) { m.hacer { z.opiniones.borrar(p) } }
        }
    }
}

@Composable
private fun FilaPrecio(p: Precio, mio: Boolean, reportar: () -> Unit, borrar: () -> Unit) =
    Row(Modifier.padding(horizontal = 20.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(p.producto, Modifier.weight(1f, false), style = MaterialTheme.typography.titleSmall)
                if (p.oficial) Insignia(txt(R.string.local_de_la_tienda), Tono.Turquesa)
                if (p.demo) Ejemplo()
            }
            Text(
                "${p.nombre} · ${hace(p.fecha, LocalReloj.current.millis())}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(dolares(p.centavos), style = MaterialTheme.typography.titleMedium)
        if (mio)
            IconButton(borrar) {
                Icon(Icons.Rounded.DeleteOutline, txt(R.string.comun_borrar_algo, p.producto), Modifier.size(20.dp))
            }
        else if (!p.oficial && !p.demo) BotonReportar(reportar)
    }

@Composable
private fun Promedios(m: LocalModelo, precios: List<Precio>) {
    val gasto by m.gasto.collectAsStateWithLifecycle()
    val g = gasto
    if (precios.isEmpty() && g == null) {
        Text(
            txt(R.string.local_todavia_no_hay_precios_de),
            style = MaterialTheme.typography.bodyLarge,
        )
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (precios.isNotEmpty())
            Cifra(
                dolares(precios.map { it.centavos }.average().toLong()),
                if (precios.size == 1) txt(R.string.local_precio_promedio_1_producto)
                else txt(R.string.local_precio_promedio_productos, precios.size),
                Tono.Turquesa,
                Modifier.weight(1f),
            )
        if (g != null)
            Cifra(
                dolares(g.promedio.toLong()),
                if (g.cuantos == 1) txt(R.string.local_gasto_por_visita_1_factura)
                else txt(R.string.local_gasto_por_visita_facturas, g.cuantos),
                Tono.Sol,
                Modifier.weight(1f),
            )
    }
}
