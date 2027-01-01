package com.rutamall.nucleo.pantallas.comercio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Precio
import com.rutamall.nucleo.datos.porSeccion
import com.rutamall.nucleo.pantallas.local.aCentavos
import com.rutamall.nucleo.pantallas.local.opiniones
import com.rutamall.nucleo.pantallas.local.precios
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.puntos.enDolares
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Formulario
import com.rutamall.nucleo.ui.comun.pie
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

class MisPreciosModelo(z: Piezas, id: String) : DelComercio(z, id) {
    val precios =
        deEste
            .flatMapLatest { q.precios(it.localId) }
            .map { l -> l.filter { it.oficial && !it.demo }.porSeccion() }
            .mantener(emptyList())
    /** Lo que se está escribiendo. Con id, cambia uno que ya estaba. */
    var edita by mutableStateOf<Edita?>(null)

    data class Edita(val precio: Precio?)

    fun guardar(c: Comercio, producto: String, centavos: Long, seccion: String) = hacer {
        z.opiniones.precioOficial(c, producto, centavos, seccion, edita?.precio?.id)
        edita = null
    }

    fun borrar(p: Precio) = hacer { z.opiniones.borrar(p) }

    /** Cambia el producto de lugar con su vecino de la misma sección. */
    fun mover(p: Precio, pasos: Int) = hacer {
        val l = precios.value
        val i = l.indexOfFirst { it.id == p.id }
        val j = i + pasos
        if (l.getOrNull(j)?.seccion == p.seccion) z.opiniones.ordenar(l.toMutableList().apply { add(j, removeAt(i)) })
    }

    fun moverSeccion(s: String, pasos: Int) = hacer {
        val grupos = precios.value.groupBy { it.seccion }
        val orden = grupos.keys.filter { it.isNotEmpty() }.toMutableList()
        val i = orden.indexOf(s)
        if (i + pasos !in orden.indices) return@hacer
        orden.add(i + pasos, orden.removeAt(i))
        z.opiniones.ordenar(grupos[""].orEmpty() + orden.flatMap { grupos.getValue(it) })
    }
}

@Composable
internal fun MisPrecios(m: MisPreciosModelo) {
    val comercio by m.comercio.collectAsStateWithLifecycle()
    val precios by m.precios.collectAsStateWithLifecycle()
    val c = comercio ?: return
    val secciones = precios.map { it.seccion }.filter { it.isNotEmpty() }.distinct()
    LazyColumn(contentPadding = PaddingValues(top = 16.dp, bottom = pie(16.dp))) {
        item {
            val e = m.edita
            if (e == null)
                BotonSol(
                    txt(R.string.comercio_agregar_un_producto),
                    Icons.Rounded.Add,
                    Modifier.padding(horizontal = 20.dp).fillMaxWidth().testTag("agregar-producto"),
                ) {
                    m.edita = MisPreciosModelo.Edita(null)
                }
            else
                key(e) {
                    FormularioProducto(e.precio, secciones, { m.edita = null }) { p, k, s -> m.guardar(c, p, k, s) }
                }
        }
        precios
            .groupBy { it.seccion }
            .forEach { (s, l) ->
                if (s.isNotEmpty())
                    item(key = "s-$s") {
                        Row(
                            Modifier.padding(start = 20.dp, top = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                s,
                                Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.titleLarge,
                            )
                            if (secciones.size > 1)
                                Flechas(s, s != secciones.first(), s != secciones.last()) {
                                    m.moverSeccion(s, it)
                                }
                        }
                    }
                itemsIndexed(l, key = { _, p -> p.id }) { i, p ->
                    FilaProducto(
                        p,
                        i > 0,
                        i < l.lastIndex,
                        { m.mover(p, it) },
                        { m.edita = MisPreciosModelo.Edita(p) },
                    ) {
                        m.borrar(p)
                    }
                }
            }
    }
}

@Composable
private fun FilaProducto(
    p: Precio,
    sube: Boolean,
    baja: Boolean,
    mover: (Int) -> Unit,
    editar: () -> Unit,
    borrar: () -> Unit,
) =
    Row(
        Modifier.padding(start = 20.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(p.producto, style = MaterialTheme.typography.titleSmall)
            Text(dolares(p.centavos), style = MaterialTheme.typography.bodyMedium)
        }
        Flechas(p.producto, sube, baja, mover)
        IconButton(editar) { Icon(Icons.Rounded.Edit, txt(R.string.comercio_editar_algo, p.producto)) }
        IconButton(borrar) { Icon(Icons.Rounded.DeleteOutline, txt(R.string.comun_borrar_algo, p.producto)) }
    }

@Composable
private fun Flechas(que: String, sube: Boolean, baja: Boolean, mover: (Int) -> Unit) {
    IconButton({ mover(-1) }, enabled = sube) {
        Icon(Icons.Rounded.KeyboardArrowUp, txt(R.string.comercio_subir, que))
    }
    IconButton({ mover(1) }, enabled = baja) {
        Icon(Icons.Rounded.KeyboardArrowDown, txt(R.string.comercio_bajar, que))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormularioProducto(
    base: Precio?,
    secciones: List<String>,
    cerrar: () -> Unit,
    listo: (String, Long, String) -> Unit,
) {
    var p by rememberSaveable { mutableStateOf(base?.producto.orEmpty()) }
    var c by rememberSaveable { mutableStateOf(base?.centavos?.let(::enDolares).orEmpty()) }
    var s by rememberSaveable { mutableStateOf(base?.seccion.orEmpty()) }
    val v = aCentavos(c)
    Formulario(
        if (base == null) txt(R.string.comercio_agregar_un_producto)
        else txt(R.string.comercio_editar_algo, base.producto),
        txt(R.string.comun_guardar),
        p.isNotBlank() && v != null,
        cerrar,
        { if (v != null) listo(p, v, s) },
        Modifier.padding(horizontal = 20.dp),
    ) {
        val ancho = Modifier.fillMaxWidth()
        OutlinedTextField(
            p,
            { p = it.take(60) },
            ancho.testTag("precio-producto"),
            label = { Text(txt(R.string.local_producto)) },
            singleLine = true,
        )
        OutlinedTextField(
            c,
            { c = it.take(9) },
            ancho.testTag("precio-valor"),
            label = { Text(txt(R.string.local_precio)) },
            prefix = { Text("$") },
            singleLine = true,
            isError = c.isNotEmpty() && v == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        OutlinedTextField(
            s,
            { s = it.take(30) },
            ancho.testTag("precio-seccion"),
            label = { Text(txt(R.string.comercio_seccion_opcional)) },
            placeholder = { Text(txt(R.string.comercio_bebidas)) },
            singleLine = true,
        )
        if (secciones.isNotEmpty())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                secciones.forEach { x -> FilterChip(s == x, { s = x }, { Text(x) }) }
            }
    }
}
