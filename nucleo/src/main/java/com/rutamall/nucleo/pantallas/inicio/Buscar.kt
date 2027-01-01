package com.rutamall.nucleo.pantallas.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.*
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.nombre
import com.rutamall.nucleo.pantallas.ruta.icono
import com.rutamall.nucleo.rutas.Rutas
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.FilaLocal
import com.rutamall.nucleo.ui.comun.Presentado
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.comun.VioAnuncio
import com.rutamall.nucleo.ui.comun.icono
import com.rutamall.nucleo.ui.comun.resumen
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.ofertas
import com.rutamall.nucleo.ui.resumenes
import com.rutamall.nucleo.ui.tema.Tono

@Composable
fun PantallaBuscar(z: Piezas, nav: NavHostController) {
    val m = modelo { BuscarModelo(z) }
    val r by m.resultado.collectAsStateWithLifecycle()
    val t by m.texto.collectAsStateWithLifecycle()
    val cat by m.categoria.collectAsStateWithLifecycle()
    val piso by m.piso.collectAsStateWithLifecycle()
    val res by m.resumenes.collectAsStateWithLifecycle()
    val ofertas by m.conOferta.collectAsStateWithLifecycle()
    val funciones by z.funciones.collectAsStateWithLifecycle()
    val vitrina by m.vitrina.collectAsStateWithLifecycle()
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (cat == null && t.isEmpty()) foco.requestFocus() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        CampoBuscar(t, { m.texto.value = it }, foco) { nav.popBackStack() }
        Filtros(r?.mall, cat, piso, { m.categoria.value = null }) { m.piso.value = it }
        LazyColumn(Modifier.weight(1f).testTag("resultados")) {
            val x = r ?: return@LazyColumn
            if (x.lista.isEmpty()) {
                item { SinResultados(z, x.texto, x.mall) }
                return@LazyColumn
            }
            item {
                cat?.let { Presentado(z, vitrina.presenta(it.name)) }
                Text(
                    if (x.lista.size == 1) txt(R.string.inicio_1_local_en, x.mall.short)
                    else txt(R.string.inicio_locales_en, x.lista.size, x.mall.short),
                    Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(x.lista, key = { it.local.id }) { h ->
                val (l, metros, anuncio) = h
                anuncio?.let { VioAnuncio(z, it) }
                FilaLocal(
                    l,
                    x.mall,
                    extra = metros?.let { txt(R.string.comun_a_distancia, Rutas.redondea(it.coerceAtLeast(1))) },
                    resumen = res[l.id].takeIf { Funcion.RESENAS in funciones },
                    oferta = l.id in ofertas && Funcion.PROMOS in funciones,
                    nuevo = l.id in vitrina.nuevos,
                    anuncio = anuncio != null,
                    alTocar = {
                        m.toco(h)
                        nav.navigate("local/${l.id}")
                    },
                ) {
                    FilledIconButton(
                        {
                            m.toco(h)
                            nav.navigate("ruta/${l.id}")
                        },
                        Modifier.size(48.dp),
                        shape = RoundedCornerShape(15.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(Tono.Sol, Tono.Tinta),
                    ) {
                        Icon(Icons.Rounded.Directions, txt(R.string.inicio_como_llegar_a, l.name))
                    }
                }
            }
            item { Spacer(Modifier.navigationBarsPadding().height(20.dp)) }
        }
    }
}

@Composable
private fun CampoBuscar(t: String, alEscribir: (String) -> Unit, foco: FocusRequester, cerrar: () -> Unit) =
    Surface(color = Tono.Tinta, contentColor = Color.White) {
        Row(
            Modifier.statusBarsPadding().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(cerrar) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, txt(R.string.comun_volver)) }
            val gris = Color(0xFF4A5878)
            TextField(
                t,
                alEscribir,
                Modifier.weight(1f).focusRequester(foco).testTag("campo-buscar"),
                placeholder = { Text(txt(R.string.inicio_tienda_producto_o_numero)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (t.isNotEmpty())
                        IconButton({ alEscribir("") }) { Icon(Icons.Rounded.Cancel, txt(R.string.inicio_borrar_texto)) }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                colors =
                    TextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedTextColor = Tono.Tinta,
                        unfocusedTextColor = Tono.Tinta,
                        focusedPlaceholderColor = gris,
                        unfocusedPlaceholderColor = gris,
                        focusedLeadingIconColor = Tono.Cobalto,
                        unfocusedLeadingIconColor = Tono.Cobalto,
                        focusedTrailingIconColor = Tono.Tinta,
                        unfocusedTrailingIconColor = Tono.Tinta,
                        cursorColor = Tono.Cobalto,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
            )
        }
    }

@Composable
private fun Filtros(mall: Mall?, cat: Categoria?, piso: Int?, quitar: () -> Unit, elegirPiso: (Int?) -> Unit) {
    val pisos = mall?.pisos.orEmpty()
    if (cat == null && pisos.size < 2) return
    LazyRow(
        Modifier.padding(vertical = 6.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (cat != null)
            item {
                FilterChip(
                    true,
                    quitar,
                    { Text(cat.nombre) },
                    leadingIcon = { Icon(cat.icono, null, Modifier.size(18.dp)) },
                    trailingIcon = {
                        Icon(Icons.Rounded.Close, txt(R.string.inicio_quitar_filtro), Modifier.size(16.dp))
                    },
                )
            }
        items(pisos, key = { it.id }) { p ->
            FilterChip(piso == p.id, { elegirPiso(if (piso == p.id) null else p.id) }, { Text(p.name) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SinResultados(z: Piezas, texto: String, mall: Mall) {
    val man by z.mapas.manifiesto.collectAsStateWithLifecycle()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Vacio(
            Icons.Rounded.SearchOff,
            txt(R.string.inicio_no_encontramos_en, texto, mall.short),
            txt(R.string.inicio_prueba_con_otra_palabra_o),
        )
        FlowRow(
            Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            man.malls
                .filter { it.id != mall.id }
                .forEach { o -> AssistChip({ z.malls.abrir(o.id) }, { Text(o.short) }) }
        }
    }
}
