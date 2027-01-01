package com.rutamall.nucleo.pantallas.inicio

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.pantallas.comercio.*
import com.rutamall.nucleo.pantallas.cuenta.*
import com.rutamall.nucleo.pantallas.local.*
import com.rutamall.nucleo.pantallas.mapa.*
import com.rutamall.nucleo.pantallas.ofertas.*
import com.rutamall.nucleo.pantallas.ruta.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*

@Composable
fun PantallaBuscar(e: Estado, nav: NavHostController) {
    val ab by e.abierto.collectAsStateWithLifecycle()
    val res by e.resumenes.collectAsStateWithLifecycle()
    val promos by e.promos.collectAsStateWithLifecycle()
    val prefs by e.prefs.collectAsStateWithLifecycle()
    val man by e.manifiesto.collectAsStateWithLifecycle()
    var t by rememberSaveable { mutableStateOf("") }
    var cat by remember { mutableStateOf(e.categoriaPedida) }
    var piso by remember { mutableStateOf<Int?>(null) }
    val foco = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) {
        val pedida = e.categoriaPedida != null
        e.categoriaPedida = null
        if (!pedida) runCatching { foco.requestFocus() }
    }
    val a = ab
    val lista = remember(a, t, cat, piso) { a?.buscador?.buscar(t, cat, piso, 500).orEmpty() }
    val conPromo = promos.map { it.localId }.toSet()
    val costos = remember(a, e.origen) { e.origen?.let { a?.rutas?.costos(it) } }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        Surface(color = Tono.Tinta, contentColor = Color.White) {
            Column(Modifier.statusBarsPadding().padding(bottom = 10.dp)) {
                Row(
                    Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton({ nav.popBackStack() }) {
                        Icon(androidx.compose.material.icons.Icons.Rounded.Close, "Cerrar búsqueda")
                    }
                    TextField(
                        t,
                        { t = it },
                        Modifier.weight(1f).focusRequester(foco).testTag("campo-buscar"),
                        placeholder = { Text("Nombre, producto o número de local") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = {
                            if (t.isNotEmpty()) IconButton({ t = "" }) { Icon(Icons.Rounded.Cancel, "Borrar texto") }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        colors =
                            TextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                                focusedTextColor = Tono.Tinta,
                                unfocusedTextColor = Tono.Tinta,
                                focusedPlaceholderColor = Color(0xFF4A5878),
                                unfocusedPlaceholderColor = Color(0xFF4A5878),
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
        }
        LazyRow(
            Modifier.padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            cat?.let { c ->
                item {
                    FilterChip(
                        true,
                        { cat = null },
                        { Text(c.titulo) },
                        leadingIcon = { Icon(c.icono, null, Modifier.size(18.dp)) },
                        trailingIcon = { Icon(Icons.Rounded.Close, "Quitar filtro", Modifier.size(16.dp)) },
                    )
                }
            }
            a?.mall?.pisos?.forEach { p ->
                item { FilterChip(piso == p.id, { piso = if (piso == p.id) null else p.id }, { Text(p.name) }) }
            }
        }
        LazyColumn(Modifier.weight(1f)) {
            item {
                Text(
                    if (lista.size == 1) "1 local en ${a?.mall?.short}"
                    else "${lista.size} locales en ${a?.mall?.short.orEmpty()}",
                    Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(lista, key = { it.id }) { l ->
                FilaLocal(
                    l,
                    a?.mall,
                    extra =
                        costos
                            ?.get(l.nodo)
                            ?.takeIf { it < 1e6 }
                            ?.let { "A ${Rutas.redondea(it.toInt().coerceAtLeast(1))}" },
                    resumen = res[l.id],
                    promo = l.id in conPromo,
                    alTocar = { nav.navigate("local/${l.id}") },
                ) {
                    FilledTonalIconButton({ nav.navigate("ruta/${l.id}") }) {
                        Icon(Icons.Rounded.Directions, "Cómo llegar a ${l.name}")
                    }
                }
            }
            if (a != null && lista.isEmpty())
                item {
                    Vacio(
                        Icons.Rounded.SearchOff,
                        "No encontramos “$t” en ${a.mall.short}",
                        "Prueba con otra palabra, o busca en otro mall:",
                    )
                }
            if (a != null && lista.isEmpty())
                item {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        man.malls
                            .filter { it.id != a.mall.id }
                            .forEach { m -> AssistChip({ e.abrirMall(m.id) }, { Text(m.short) }) }
                    }
                }
            item { Spacer(Modifier.navigationBarsPadding().height(20.dp)) }
        }
    }
}
