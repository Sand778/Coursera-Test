package com.rutamall.nucleo.ui.pantallas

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
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*
import java.time.LocalTime
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaInicio(e: Estado, nav: NavHostController) {
    val u by e.usuario.collectAsStateWithLifecycle()
    val man by e.manifiesto.collectAsStateWithLifecycle()
    val ab by e.abierto.collectAsStateWithLifecycle()
    val prefs by e.prefs.collectAsStateWithLifecycle()
    val puntos by e.puntos.collectAsStateWithLifecycle()
    val promos by e.promos.collectAsStateWithLifecycle()
    val res by e.resumenes.collectAsStateWithLifecycle()
    val favs by e.favoritos.collectAsStateWithLifecycle()
    val cierres by e.cierres.collectAsStateWithLifecycle()
    val mall = ab?.mall
    val id = prefs.mallId ?: "albrook"
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                    .background(Tono.Tinta)
                    .mola()
                    .statusBarsPadding()
                    .padding(top = 16.dp, bottom = 22.dp)
            ) {
                val h = LocalTime.now(ZONA_PANAMA).hour
                val saludo = if (h < 12) "Buenos días" else if (h < 18) "Buenas tardes" else "Buenas noches"
                Text(
                    "$saludo, ${u?.usuario.orEmpty()}",
                    Modifier.padding(horizontal = 20.dp),
                    color = Color(0xFFD5DEFA),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "¿A qué local\nquieres llegar?",
                    Modifier.padding(horizontal = 20.dp).semantics { heading() },
                    color = Color.White,
                    style = MaterialTheme.typography.displaySmall,
                )
                Surface(
                    { nav.navigate("buscar") },
                    Modifier.padding(horizontal = 20.dp).padding(top = 18.dp).fillMaxWidth().testTag("buscar"),
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    contentColor = Tono.Tinta,
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = Tono.Cobalto)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Busca en ${mall?.short ?: "el mall"}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color(0xFF4A5878),
                        )
                    }
                }
                LazyRow(
                    Modifier.padding(top = 16.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(man.malls, key = { it.id }) { m ->
                        val on = m.id == id
                        Surface(
                            { e.abrirMall(m.id) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (on) Tono.Sol else Tono.Tinta2,
                            contentColor = if (on) Tono.Tinta else Color.White,
                            modifier =
                                Modifier.semantics {
                                    selected = on
                                    role = Role.Tab
                                },
                        ) {
                            Column(Modifier.padding(horizontal = 15.dp, vertical = 9.dp)) {
                                Text(m.short, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${m.stores} locales",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (on) Tono.Tinta.copy(alpha = .78f) else Color(0xFFBCC8EC),
                                )
                            }
                        }
                    }
                }
            }
        }
        cierres.firstOrNull()?.let { c ->
            item {
                Surface(
                    Modifier.padding(horizontal = 20.dp).padding(top = 18.dp).fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = Tono.Turquesa,
                    contentColor = Tono.Tinta,
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Tus puntos de ${c.anio} ahora son cupones", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Cerraste el año con ${miles(c.sobrante)} puntos: " +
                                "${Puntos.cupones(c.sobrante).joinToString(" + ") { "$it %" }} de descuento. Úsalos antes del 30 de abril.",
                            Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                {
                                    e.cierreVisto(c)
                                    nav.pestana("puntos")
                                },
                                colors = ButtonDefaults.buttonColors(Tono.Tinta, Color.White),
                            ) {
                                Text("Ver mis cupones")
                            }
                            TextButton(
                                { e.cierreVisto(c) },
                                colors = ButtonDefaults.textButtonColors(contentColor = Tono.Tinta),
                            ) {
                                Text("Entendido")
                            }
                        }
                    }
                }
            }
        }
        mall?.let { m ->
            item {
                Row(
                    Modifier.padding(start = 20.dp, end = 12.dp, top = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(m.name, style = MaterialTheme.typography.headlineMedium)
                        apertura(m.hours)?.let {
                            Text(
                                it.texto,
                                style = MaterialTheme.typography.labelMedium,
                                color =
                                    if (it.abierto) MaterialTheme.colorScheme.tertiary
                                    else MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                    val ctx = LocalContext.current
                    FilledTonalButton({ comoLlegarAlMall(ctx, m) }) {
                        Icon(Icons.Rounded.DirectionsCar, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ir al mall")
                    }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                fun ver(s: String) {
                    e.servicioPedido = s
                    e.categoriaPedida = null
                    nav.pestana("mapa")
                }
                Atajo("Baños", Icons.Rounded.Wc, colorServicio("wc")) { ver("wc") }
                Atajo("Cajeros", Icons.Rounded.LocalAtm, colorServicio("atm")) { ver("atm") }
                Atajo("Elevador", Icons.Rounded.Elevator, colorServicio("elevator")) { ver("elevator") }
                Atajo("Comer", Icons.Rounded.Restaurant, Tono.CoralOscuro) {
                    e.categoriaPedida = Categoria.COMIDA
                    e.servicioPedido = null
                    nav.pestana("mapa")
                }
                Atajo("Salidas", Icons.Rounded.MeetingRoom, colorServicio("exit")) { ver("exit") }
                if (e.lugarAuto() != null)
                    Atajo("Mi auto", Icons.Rounded.DirectionsCar, Tono.Tinta2) { nav.navigate("ruta/auto") }
            }
        }
        item {
            Surface(
                { nav.pestana("puntos") },
                Modifier.padding(horizontal = 20.dp).padding(top = 18.dp).fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = Tono.Sol,
                contentColor = Tono.Tinta,
            ) {
                Row(
                    Modifier.mola(listOf(Tono.Coral, Tono.Tinta, Tono.Turquesa), 5.dp, .9f).padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${miles(contando(puntos))} puntos", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            if (puntos >= 1000) "Valen ${dolares(Puntos.descuentoCentavos(puntos))} de descuento"
                            else "Cada centavo que compras es un punto",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            { nav.navigate("factura") },
                            Modifier.padding(top = 10.dp),
                            colors = ButtonDefaults.buttonColors(Tono.Tinta, Color.White),
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Registrar factura")
                        }
                    }
                }
            }
        }
        val aqui = promos.filter { it.mallId == mall?.id && it.hasta > System.currentTimeMillis() }
        if (mall != null && aqui.isNotEmpty()) {
            item { Seccion("Promociones en ${mall.short}", accion = "Ver todas") { nav.pestana("promos") } }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(aqui.take(8), key = { it.id }) { p ->
                        mall.porId[p.localId]?.let { l ->
                            TarjetaPromo(p, l, null, Modifier.width(258.dp)) { nav.navigate("local/${l.id}") }
                        }
                    }
                }
            }
        }
        if (mall != null) {
            item { Seccion("Explora por categoría") }
            item {
                val hay = mall.locales.groupingBy { it.categoria }.eachCount()
                FlowRow(
                    Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Categoria.entries
                        .filter { it in hay }
                        .sortedByDescending { hay[it] }
                        .forEach { c ->
                            Surface(
                                {
                                    e.categoriaPedida = c
                                    nav.navigate("buscar")
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                            ) {
                                Row(
                                    Modifier.padding(start = 6.dp, end = 13.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                ) {
                                    Redondel(c.icono, c.tinte, 32.dp)
                                    Text(c.titulo, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        "${hay[c]}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                }
            }
            val mios = favs.mapNotNull { mall.porId[it.localId] }
            if (mios.isNotEmpty()) {
                item { Seccion("Tus favoritos") }
                items(mios, key = { "f" + it.id }) {
                    FilaLocal(it, mall, resumen = res[it.id], alTocar = { nav.navigate("local/${it.id}") })
                }
            }
            val rec = prefs.recientes.mapNotNull { mall.porId[it] }.take(5)
            if (rec.isNotEmpty()) {
                item { Seccion("Vistos hace poco") }
                items(rec, key = { "r" + it.id }) {
                    FilaLocal(it, mall, resumen = res[it.id], alTocar = { nav.navigate("local/${it.id}") })
                }
            }
        }
    }
}

@Composable
private fun Atajo(t: String, i: androidx.compose.ui.graphics.vector.ImageVector, c: Color, f: () -> Unit) =
    Column(
        Modifier.clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = f)
            .padding(4.dp)
            .widthIn(min = 62.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Redondel(i, c, 54.dp)
        Text(t, style = MaterialTheme.typography.labelMedium)
    }

fun comoLlegarAlMall(ctx: android.content.Context, m: Mall) {
    val g = android.net.Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${m.lat0},${m.lon0}")
    val elegir =
        android.content.Intent.createChooser(
            android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(
                    "geo:${m.lat0},${m.lon0}?q=${m.lat0},${m.lon0}(${android.net.Uri.encode(m.name)})"
                ),
            ),
            "Ir a ${m.name}",
        )
    runCatching { ctx.startActivity(elegir) }
        .recoverCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, g)) }
}

@Composable
fun TarjetaPromo(p: Promo, l: Local, donde: String?, modifier: Modifier = Modifier, alTocar: () -> Unit) {
    val fondo = listOf(Tono.Coral, Tono.Turquesa, Tono.Sol, Color(0xFF8FA6FF))[(p.id.hashCode() and 0x7fffffff) % 4]
    Surface(alTocar, modifier, shape = MaterialTheme.shapes.large, color = fondo, contentColor = Tono.Tinta) {
        Column(
            Modifier.mola(listOf(Color.White), 5.dp, .34f).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (p.soloApp) Insignia("SOLO EN LA APP", Tono.Tinta)
                if (p.demo) Insignia("EJEMPLO", Color.White, frente = Tono.Tinta)
            }
            Text(p.resumen(), style = MaterialTheme.typography.displaySmall)
            Text(
                p.titulo,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(l.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (donde != null)
                Text(donde, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val dias =
                ChronoUnit.DAYS.between(
                    java.time.LocalDate.now(ZONA_PANAMA),
                    java.time.Instant.ofEpochMilli(p.hasta).atZone(ZONA_PANAMA).toLocalDate(),
                )
            Text(
                when {
                    dias <= 0L -> "Termina hoy"
                    dias == 1L -> "Termina mañana"
                    else -> "Quedan $dias días"
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun PantallaPromos(e: Estado, nav: NavHostController) {
    val ab by e.abierto.collectAsStateWithLifecycle()
    val todas by e.promos.collectAsStateWithLifecycle()
    val mall = ab?.mall
    val l = todas.filter { it.mallId == mall?.id && it.hasta > System.currentTimeMillis() }
    Column(Modifier.fillMaxSize()) {
        Encabezado(if (mall != null) "Promos en ${mall.short}" else "Promos")
        if (mall != null && l.isEmpty())
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Vacio(
                    Icons.Rounded.LocalOffer,
                    "Todavía no hay promociones aquí",
                    "Aparecerán cuando los locales de ${mall.short} publiquen las suyas.",
                    boton = "Ver con ejemplos",
                ) {
                    e.demo(true)
                }
                Surface(
                    { nav.navigate("comercio") },
                    Modifier.padding(20.dp).fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Redondel(Icons.Rounded.Storefront, Tono.Turquesa)
                        Column {
                            Text("¿Tienes un local?", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Publica descuentos para quienes usan la app.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        else
            LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (mall != null)
                    items(l, key = { it.id }) { p ->
                        mall.porId[p.localId]?.let { s ->
                            TarjetaPromo(p, s, s.donde(mall), Modifier.fillMaxWidth()) { nav.navigate("local/${s.id}") }
                        }
                    }
            }
    }
}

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
