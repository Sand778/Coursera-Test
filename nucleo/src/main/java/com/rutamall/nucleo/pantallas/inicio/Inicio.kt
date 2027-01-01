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
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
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
import com.rutamall.nucleo.ui.pestana
import com.rutamall.nucleo.ui.tema.*
import java.time.LocalTime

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
                                Puntos.cupones(c.sobrante, e.regla).joinToString(" + ") { "${it.porcentaje} %" } +
                                " de descuento. " +
                                "Úsalos antes del 30 de abril.",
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
                            if (puntos >= e.regla.puntosPorDolarDescuento)
                                "Valen ${dolares(Puntos.descuentoCentavos(puntos, e.regla))} de descuento"
                            else "Cada dólar que compras suma ${miles(e.regla.puntosPorDolar.toLong())}",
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
