package com.rutamall.nucleo.pantallas.local

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.apertura
import com.rutamall.nucleo.datos.nombre
import com.rutamall.nucleo.pantallas.ofertas.TarjetaPromo
import com.rutamall.nucleo.pantallas.ruta.icono
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Motivo
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Cabecera
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.comun.abrir
import com.rutamall.nucleo.ui.comun.donde
import com.rutamall.nucleo.ui.comun.fuerte
import com.rutamall.nucleo.ui.comun.icono
import com.rutamall.nucleo.ui.comun.letraGrande
import com.rutamall.nucleo.ui.comun.pie
import com.rutamall.nucleo.ui.conCuenta
import com.rutamall.nucleo.ui.mapa.camino
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.ofertas
import com.rutamall.nucleo.ui.tema.Tono
import java.time.ZonedDateTime
import kotlin.math.min

private enum class Hoja {
    INFORMACION,
    PRECIOS,
    OPINIONES;

    val titulo
        get() =
            when (this) {
                INFORMACION -> txt(R.string.local_informacion)
                PRECIOS -> txt(R.string.local_precios)
                OPINIONES -> txt(R.string.local_opiniones)
            }
}

@Composable
fun PantallaLocal(z: Piezas, nav: NavHostController, id: String) {
    val m = modelo { LocalModelo(z, id) }
    val ab by m.abierto.collectAsStateWithLifecycle()
    val mall = ab?.mall ?: return
    val l = mall.porId[id]
    if (l == null)
        Column {
            Encabezado(txt(R.string.local_local), { nav.popBackStack() })
            Vacio(
                Icons.Rounded.SearchOff,
                txt(R.string.local_este_local_ya_no_aparece),
                txt(R.string.local_cambio_en_la_ultima_actualizacion),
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
    val vitrina by m.vitrina.collectAsStateWithLifecycle()
    var hoja by rememberSaveable { mutableStateOf(Hoja.INFORMACION) }
    val hojas = buildList {
        add(Hoja.INFORMACION)
        if (Funcion.PRECIOS in funciones) add(Hoja.PRECIOS)
        if (Funcion.RESENAS in funciones) add(Hoja.OPINIONES)
    }
    val visible = hoja.takeIf { it in hojas } ?: Hoja.INFORMACION
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = pie(40.dp))) {
        item { CabeceraLocal(z, m, l, mall, nav) }
        item {
            Column(
                Modifier.padding(horizontal = 20.dp).padding(top = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BotonSol(
                    camino?.let { txt(R.string.local_como_llegar_min_m, it.minutos, it.metros) }
                        ?: txt(R.string.comun_como_llegar),
                    Icons.Rounded.Directions,
                    Modifier.fillMaxWidth().testTag("como-llegar"),
                ) {
                    nav.navigate("ruta/${l.id}")
                }
                if (Funcion.PUNTOS in funciones || vitrina.campanas.any { it.participa(l.id) })
                    BotonBorde(
                        txt(R.string.local_registrar_compra),
                        Icons.Rounded.PhotoCamera,
                        Modifier.fillMaxWidth(),
                    ) {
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
            Hoja.INFORMACION -> item { Informacion(z, m, l, mall, nav) }
            Hoja.PRECIOS -> precios(z, m, mall.id, precios, yo, nav)
            Hoja.OPINIONES -> opiniones(z, m, l, mall, resenas, comentarios, yo, nav)
        }
    }
    if (m.reporte != null)
        DialogoReportar({ m.reporte = null }) { motivo ->
            nav.conCuenta(z, Motivo.OPINAR) { m.reportar(mall.id, motivo) }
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
    val vitrina by m.vitrina.collectAsStateWithLifecycle()
    val fav by m.favorito.collectAsStateWithLifecycle()
    val c = l.categoria
    Cabecera(c.fuerte, listOf(Color.White), .28f) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
            IconButton({ nav.popBackStack() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, txt(R.string.comun_volver))
            }
            Spacer(Modifier.weight(1f))
            IconButton({ m.marcar(l, mall.id) }, Modifier.testTag("favorito")) {
                Icon(
                    if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (fav) txt(R.string.local_quitar_de_favoritos) else txt(R.string.local_guardar_en_favoritos),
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
                Text(c.nombre, style = MaterialTheme.typography.labelLarge)
            }
            Text(l.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.displaySmall)
            Text(l.donde(mall), style = MaterialTheme.typography.bodyLarge)
            if (l.conf == 1) Text(txt(R.string.local_ubicacion_aproximada), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                apertura(l.hours ?: mall.hours, ZonedDateTime.now(z.reloj))?.let {
                    Insignia(
                        it.texto,
                        if (it.abierto) Tono.Tinta else Color.White,
                        frente = if (it.abierto) Color.White else Tono.Tinta,
                    )
                }
                if (l.id in vitrina.nuevos) Insignia(txt(R.string.comun_nuevo), Tono.Turquesa, frente = Tono.Tinta)
            }
        }
    }
}

@Composable
private fun MenuLocal(z: Piezas, l: Local, mall: Mall, nav: NavHostController) {
    val ctx = LocalContext.current
    var abierto by remember { mutableStateOf(false) }
    Box {
        IconButton({ abierto = true }) { Icon(Icons.Rounded.MoreVert, txt(R.string.local_mas_opciones)) }
        DropdownMenu(abierto, { abierto = false }) {
            DropdownMenuItem(
                { Text(txt(R.string.local_compartir)) },
                {
                    abierto = false
                    if (!compartir(ctx, l, mall)) z.puente.avisa(txt(R.string.local_no_hay_app_para_compartir))
                },
                leadingIcon = { Icon(Icons.Rounded.Share, null) },
            )
            DropdownMenuItem(
                { Text(txt(R.string.local_esta_mal_ubicado)) },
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
    val t = txt(R.string.local_mensaje_compartir, l.name, mall.name, l.donde(mall), l.lat, l.lon)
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
                txt(R.string.local_compra_minima, dolares(p.minimo)),
                Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        if (!p.demo)
            BotonBorde(txt(R.string.local_usar_esta_oferta), modifier = Modifier.fillMaxWidth(), alTocar = usar)
    }
