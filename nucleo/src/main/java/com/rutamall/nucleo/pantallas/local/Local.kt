package com.rutamall.nucleo.pantallas.local

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.apertura
import com.rutamall.nucleo.pantallas.ofertas.TarjetaPromo
import com.rutamall.nucleo.pantallas.ruta.icono
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.ui.Motivo
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Cabecera
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.comun.donde
import com.rutamall.nucleo.ui.comun.fuerte
import com.rutamall.nucleo.ui.comun.icono
import com.rutamall.nucleo.ui.comun.letraGrande
import com.rutamall.nucleo.ui.conCuenta
import com.rutamall.nucleo.ui.mapa.camino
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.ofertas
import com.rutamall.nucleo.ui.tema.Tono
import java.time.ZonedDateTime
import kotlin.math.min

private enum class Hoja(val titulo: String) {
    INFORMACION("Información"),
    PRECIOS("Precios"),
    OPINIONES("Opiniones"),
}

@Composable
fun PantallaLocal(z: Piezas, nav: NavHostController, id: String) {
    val m = modelo { LocalModelo(z, id) }
    val ab by m.abierto.collectAsStateWithLifecycle()
    val mall = ab?.mall ?: return
    val l = mall.porId[id]
    if (l == null)
        Column {
            Encabezado("Local", { nav.popBackStack() })
            Vacio(
                Icons.Rounded.SearchOff,
                "Este local ya no aparece",
                "Cambió en la última actualización del directorio.",
            )
        }
    else Ficha(z, m, l, mall, nav)
}

@Composable
private fun Ficha(z: Piezas, m: LocalModelo, l: Local, mall: Mall, nav: NavHostController) {
    val funciones by m.funciones.collectAsStateWithLifecycle()
    val camino by m.camino.collectAsStateWithLifecycle()
    val ofertas by m.ofertas.collectAsStateWithLifecycle()
    val resenas by m.resenas.collectAsStateWithLifecycle()
    val comentarios by m.comentarios.collectAsStateWithLifecycle()
    val precios by m.precios.collectAsStateWithLifecycle()
    val yo by m.yo.collectAsStateWithLifecycle()
    var hoja by rememberSaveable { mutableStateOf(Hoja.INFORMACION) }
    val hojas = buildList {
        add(Hoja.INFORMACION)
        if (Funcion.PRECIOS in funciones) add(Hoja.PRECIOS)
        if (Funcion.RESENAS in funciones) add(Hoja.OPINIONES)
    }
    val visible = hoja.takeIf { it in hojas } ?: Hoja.INFORMACION
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item { CabeceraLocal(z, m, l, mall, nav) }
        item {
            Column(
                Modifier.padding(horizontal = 20.dp).padding(top = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BotonSol(
                    camino?.let { "Cómo llegar · ${it.minutos} min · ${it.metros} m" } ?: "Cómo llegar",
                    Icons.Rounded.Directions,
                    Modifier.fillMaxWidth().testTag("como-llegar"),
                ) {
                    nav.navigate("ruta/${l.id}")
                }
                if (Funcion.PUNTOS in funciones)
                    BotonBorde("Registrar compra", Icons.Rounded.PhotoCamera, Modifier.fillMaxWidth()) {
                        nav.conCuenta(z, Motivo.FACTURA) { navigate("factura/${l.id}") }
                    }
            }
        }
        if (Funcion.PROMOS in funciones)
            items(ofertas, key = { it.id }) { p ->
                OfertaVigente(p, l) {
                    nav.conCuenta(z, Motivo.CODIGO) { m.usar(p) { k -> navigate("codigo/${k.id}") } }
                }
            }
        if (hojas.size > 1)
            item {
                Pestanas(hojas, visible) { hoja = it }
            }
        when (visible) {
            Hoja.INFORMACION -> item { Informacion(z, l, mall, nav) }
            Hoja.PRECIOS -> precios(z, m, mall.id, precios, yo, nav)
            Hoja.OPINIONES -> opiniones(z, m, l, mall, resenas, comentarios, yo, nav)
        }
    }
}

@Composable
private fun Pestanas(hojas: List<Hoja>, visible: Hoja, elegir: (Hoja) -> Unit) {
    val i = hojas.indexOf(visible)
    val fondo = MaterialTheme.colorScheme.background
    val pestanas: @Composable () -> Unit = {
        hojas.forEach { h ->
            Tab(h == visible, { elegir(h) }, Modifier.heightIn(min = 48.dp), text = { Text(h.titulo) })
        }
    }
    if (letraGrande())
        PrimaryScrollableTabRow(i, Modifier.padding(top = 12.dp), containerColor = fondo, tabs = pestanas)
    else PrimaryTabRow(i, Modifier.padding(top = 12.dp), containerColor = fondo, tabs = pestanas)
}

@Composable
private fun CabeceraLocal(z: Piezas, m: LocalModelo, l: Local, mall: Mall, nav: NavHostController) {
    val fav by m.favorito.collectAsStateWithLifecycle()
    val c = l.categoria
    Cabecera(c.fuerte, listOf(Color.White), .28f) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
            IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") }
            Spacer(Modifier.weight(1f))
            IconButton({ m.marcar(l, mall.id) }, Modifier.testTag("favorito")) {
                Icon(
                    if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (fav) "Quitar de favoritos" else "Guardar en favoritos",
                )
            }
            MenuLocal(z, l, mall, nav)
        }
        Column(
            Modifier.padding(horizontal = 20.dp).padding(top = 22.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(c.icono, null, Modifier.size(19.dp))
                Text(c.titulo, style = MaterialTheme.typography.labelLarge)
            }
            Text(l.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.displaySmall)
            Text(l.donde(mall), style = MaterialTheme.typography.bodyLarge)
            if (l.conf == 1) Text("Ubicación aproximada en este piso", style = MaterialTheme.typography.bodyMedium)
            apertura(l.hours ?: mall.hours, ZonedDateTime.now(z.reloj))?.let {
                Insignia(
                    it.texto,
                    if (it.abierto) Tono.Tinta else Color.White,
                    Modifier.padding(top = 4.dp),
                    if (it.abierto) Color.White else Tono.Tinta,
                )
            }
        }
    }
}

@Composable
private fun MenuLocal(z: Piezas, l: Local, mall: Mall, nav: NavHostController) {
    val ctx = LocalContext.current
    var abierto by remember { mutableStateOf(false) }
    Box {
        IconButton({ abierto = true }) { Icon(Icons.Rounded.MoreVert, "Más opciones") }
        DropdownMenu(abierto, { abierto = false }) {
            DropdownMenuItem(
                { Text("Compartir") },
                {
                    abierto = false
                    if (!compartir(ctx, l, mall)) z.puente.avisa("No hay una app para compartir.")
                },
                leadingIcon = { Icon(Icons.Rounded.Share, null) },
            )
            DropdownMenuItem(
                { Text("¿Está mal ubicado?") },
                {
                    abierto = false
                    nav.navigate("corregir/${l.id}")
                },
                leadingIcon = { Icon(Icons.Rounded.EditLocationAlt, null) },
            )
        }
    }
}

private fun compartir(ctx: Context, l: Local, mall: Mall): Boolean {
    val t =
        "${l.name} en ${mall.name}: ${l.donde(mall)}\n" +
            "https://www.google.com/maps/search/?api=1&query=${l.lat},${l.lon}"
    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t)
    return ctx.abrir(Intent.createChooser(i, null))
}

@Composable
private fun OfertaVigente(p: Promo, l: Local, usar: () -> Unit) =
    Column(
        Modifier.padding(horizontal = 20.dp).padding(top = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TarjetaPromo(p, l, null, Modifier.fillMaxWidth())
        if (p.detalle.isNotEmpty())
            Text(p.detalle, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium)
        if (p.minimo > 0)
            Text(
                "Compra mínima: ${dolares(p.minimo)}",
                Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        if (!p.demo) BotonBorde("Usar esta oferta", modifier = Modifier.fillMaxWidth(), alTocar = usar)
    }
