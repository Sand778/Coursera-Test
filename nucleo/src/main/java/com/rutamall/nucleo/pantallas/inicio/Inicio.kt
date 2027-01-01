package com.rutamall.nucleo.pantallas.inicio

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.CierreAnual
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.Resumen
import com.rutamall.nucleo.datos.ResumenMall
import com.rutamall.nucleo.datos.apertura
import com.rutamall.nucleo.datos.nombre
import com.rutamall.nucleo.pantallas.ofertas.TarjetaPromo
import com.rutamall.nucleo.pantallas.ruta.icono
import com.rutamall.nucleo.puntos.Puntos
import com.rutamall.nucleo.puntos.ReglaPuntos
import com.rutamall.nucleo.puntos.miles
import com.rutamall.nucleo.rutas.Aqui
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.PedidoMapa
import com.rutamall.nucleo.ui.abrirAqui
import com.rutamall.nucleo.ui.comun.Cabecera
import com.rutamall.nucleo.ui.comun.CajaBuscar
import com.rutamall.nucleo.ui.comun.FilaLocal
import com.rutamall.nucleo.ui.comun.LecturaQr
import com.rutamall.nucleo.ui.comun.Redondel
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.colorServicio
import com.rutamall.nucleo.ui.comun.icono
import com.rutamall.nucleo.ui.comun.iconoServicio
import com.rutamall.nucleo.ui.comun.letraGrande
import com.rutamall.nucleo.ui.comun.rememberLectorQr
import com.rutamall.nucleo.ui.comun.resumen
import com.rutamall.nucleo.ui.comun.tinte
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.ofertas
import com.rutamall.nucleo.ui.pestana
import com.rutamall.nucleo.ui.resumenes
import com.rutamall.nucleo.ui.tema.Tono
import java.time.ZonedDateTime
import kotlin.math.min
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch

@Composable
fun PantallaInicio(z: Piezas, nav: NavHostController) {
    val m = modelo { InicioModelo(z) }
    val ab by m.abierto.collectAsStateWithLifecycle()
    val config by z.config.valor.collectAsStateWithLifecycle()
    val funciones by z.funciones.collectAsStateWithLifecycle()
    val ofertas by m.ofertas.collectAsStateWithLifecycle()
    val favoritos by m.favoritos.collectAsStateWithLifecycle()
    val recientes by m.recientes.collectAsStateWithLifecycle()
    val origen by m.origen.collectAsStateWithLifecycle()
    val cierres by m.cierres.collectAsStateWithLifecycle()
    val res by m.resumenes.collectAsStateWithLifecycle()
    val vitrina by m.vitrina.collectAsStateWithLifecycle()
    val prefs by z.ajustes.valor.collectAsStateWithLifecycle()
    var eligeMall by rememberSaveable { mutableStateOf(false) }
    val mall = ab?.mall
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            CabeceraInicio(z, nav, mall, origen, "buscador" in config.inicio, Funcion.QR_UBICACION in funciones) {
                eligeMall = true
            }
        }
        if (Funcion.PUNTOS in funciones)
            cierres.firstOrNull()?.let { c ->
                item {
                    AvisoCierre(c, z.config.actual.puntos, { m.cierreVisto(c) }) {
                        m.cierreVisto(c)
                        nav.navigate("puntos")
                    }
                }
            }
        if (Funcion.MEDICION in funciones && prefs.medir == null) item { PreguntaMedicion(z) }
        // los dueños deciden el orden desde la configuración; lo que no conozca esta versión se ignora
        for (s in config.inicio) when (s) {
            "atajos" -> item { Atajos(z, mall, nav) }
            "avisos" -> if (vitrina.avisos.isNotEmpty()) item { AvisosMall(vitrina.avisos) }
            "anuncio" -> vitrina.anuncio?.let { e -> item { AnuncioInicio(z, e, nav) } }
            "mall" -> mall?.let { item { MasEnElMall(vitrina, it, nav) } }
            "ofertas" ->
                if (Funcion.PROMOS in funciones && mall != null && ofertas.isNotEmpty()) {
                    item {
                        Seccion(txt(R.string.comun_ofertas), accion = txt(R.string.inicio_ver_todas)) {
                            nav.pestana("ofertas")
                        }
                    }
                    item { CarruselOfertas(ofertas, nav) }
                }
            "categorias" ->
                if (mall != null) {
                    item { Seccion(txt(R.string.inicio_que_buscas)) }
                    item {
                        Categorias(mall) {
                            z.puente.categoria = it
                            nav.navigate("buscar")
                        }
                    }
                }
            "favoritos" -> lista(txt(R.string.inicio_tus_favoritos), "f", favoritos, mall, res, funciones, nav)
            "recientes" ->
                lista(
                    txt(R.string.inicio_vistos_hace_poco),
                    "r",
                    recientes.filter { it !in favoritos },
                    mall,
                    res,
                    funciones,
                    nav,
                )
        }
    }
    if (eligeMall) HojaMalls(z) { eligeMall = false }
}

private fun LazyListScope.lista(
    titulo: String,
    clave: String,
    l: List<Local>,
    mall: Mall?,
    res: Map<String, Resumen>,
    funciones: Set<Funcion>,
    nav: NavHostController,
) {
    if (l.isEmpty()) return
    item { Seccion(titulo) }
    items(l, key = { clave + it.id }) {
        val r = res[it.id].takeIf { Funcion.RESENAS in funciones }
        FilaLocal(it, mall, resumen = r, alTocar = { nav.navigate("local/${it.id}") })
    }
}

@Composable
private fun CabeceraInicio(
    z: Piezas,
    nav: NavHostController,
    mall: Mall?,
    origen: String?,
    conBuscador: Boolean,
    conQr: Boolean,
    elegir: () -> Unit,
) = Cabecera {
    Surface(
        elegir,
        Modifier.padding(start = 20.dp, end = 72.dp, top = 14.dp).testTag("elegir-mall"),
        shape = RoundedCornerShape(16.dp),
        color = Tono.Sol,
        contentColor = Tono.Tinta,
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp).heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f, false)) {
                Text(
                    mall?.name ?: txt(R.string.inicio_abriendo_el_mapa),
                    style = MaterialTheme.typography.titleMedium,
                )
                apertura(mall?.hours.orEmpty(), ZonedDateTime.now(z.reloj))?.let {
                    Text(it.texto, style = MaterialTheme.typography.labelSmall)
                }
            }
            Icon(Icons.Rounded.ExpandMore, txt(R.string.inicio_cambiar_de_mall), Modifier.padding(start = 6.dp))
        }
    }
    Text(
        txt(R.string.inicio_a_donde_quieres_ir),
        Modifier.padding(horizontal = 20.dp).padding(top = 20.dp).semantics { heading() },
        style = MaterialTheme.typography.displayMedium,
    )
    origen?.let {
        Text(
            txt(R.string.inicio_estas_en, it),
            Modifier.padding(horizontal = 20.dp).padding(top = 8.dp).testTag("estas-en"),
            color = Tono.Sol,
            style = MaterialTheme.typography.titleMedium,
        )
    }
    if (conBuscador)
        Row(
            Modifier.padding(horizontal = 20.dp).padding(top = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CajaBuscar(
                txt(R.string.inicio_busca_una_tienda_o_un),
                Color.White,
                Tono.Tinta,
                Modifier.weight(1f).testTag("buscar"),
            ) {
                nav.navigate("buscar")
            }
            if (conQr) BotonQr(z, nav)
        }
    Spacer(Modifier.height(24.dp))
}

/** Lee un letrero «Usted está aquí». Muchas cámaras no abren los códigos de la app: por eso también se leen aquí. */
@Composable
private fun BotonQr(z: Piezas, nav: NavHostController) {
    val alcance = rememberCoroutineScope()
    val leer = rememberLectorQr { r ->
        when (r) {
            LecturaQr.SinCamara -> z.puente.avisa(txt(R.string.inicio_no_encontramos_la_camara))
            LecturaQr.SinCodigo -> z.puente.avisa(txt(R.string.ruta_no_vimos_un_codigo_en))
            is LecturaQr.Leido ->
                when (val aqui = Aqui.de(r.texto)) {
                    null -> z.puente.avisa(txt(R.string.ruta_ese_codigo_no_es_de))
                    else -> alcance.launch { abrirAqui(z, nav, aqui) }
                }
        }
    }
    Surface(
        leer,
        Modifier.size(54.dp),
        shape = RoundedCornerShape(18.dp),
        color = Tono.Tinta2,
        contentColor = Tono.Sol,
    ) {
        Icon(Icons.Rounded.QrCodeScanner, txt(R.string.ruta_escanear_un_codigo_qr), Modifier.padding(13.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Atajos(z: Piezas, mall: Mall?, nav: NavHostController) {
    val servicios =
        listOf(
            "wc" to txt(R.string.comun_banos),
            "atm" to txt(R.string.comun_cajeros),
            "elevator" to txt(R.string.comun_elevadores),
        )
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 18.dp),
        maxItemsInEachRow = if (letraGrande()) 2 else 4,
    ) {
        servicios
            .filter { (k, _) -> mall == null || mall.servicios.any { it.kind == k } }
            .forEach { (k, t) ->
                Atajo(t, iconoServicio(k), colorServicio(k)) {
                    z.puente.mapa = PedidoMapa(servicio = k)
                    nav.pestana("mapa")
                }
            }
        Atajo(txt(R.string.comun_mi_auto), Icons.Rounded.DirectionsCar, Tono.TurquesaOscuro) { nav.navigate("auto") }
    }
}

@Composable
private fun RowScope.Atajo(t: String, i: ImageVector, c: Color, f: () -> Unit) =
    Column(
        Modifier.weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = f)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Redondel(i, c, 58.dp)
        Text(t, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }

@Composable
private fun CarruselOfertas(l: List<Pair<Promo, Local>>, nav: NavHostController) =
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(l.take(8), key = { it.first.id }) { (p, s) ->
            TarjetaPromo(p, s, null, Modifier.width(258.dp)) { nav.navigate("local/${s.id}") }
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Categorias(mall: Mall, elegir: (Categoria) -> Unit) {
    val hay = remember(mall) { mall.locales.groupingBy { it.categoria }.eachCount() }
    val orden = remember(hay) { hay.keys.sortedByDescending { hay[it] } }
    var todas by rememberSaveable { mutableStateOf(false) }
    FlowRow(
        Modifier.padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        (if (todas) orden else orden.take(8)).forEach { c ->
            Surface({ elegir(c) }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
                Row(
                    Modifier.padding(start = 6.dp, end = 13.dp, top = 6.dp, bottom = 6.dp).heightIn(min = 36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Redondel(c.icono, c.tinte, 32.dp)
                    Text(c.nombre, Modifier.weight(1f, false), style = MaterialTheme.typography.labelLarge)
                    Text(
                        "${hay[c]}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (!todas && orden.size > 8)
            TextButton({ todas = true }, Modifier.heightIn(min = 48.dp)) { Text(txt(R.string.inicio_ver_todas)) }
    }
}

@Composable
private fun AvisoCierre(c: CierreAnual, regla: ReglaPuntos, entendido: () -> Unit, verCupones: () -> Unit) =
    Surface(
        Modifier.padding(horizontal = 20.dp).padding(top = 18.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = Tono.Turquesa,
        contentColor = Tono.Tinta,
    ) {
        val cupones = Puntos.cupones(c.sobrante, regla).joinToString(" + ") { "${it.porcentaje} %" }
        Column(Modifier.padding(18.dp)) {
            Text(txt(R.string.inicio_tus_puntos_de_ahora_son, c.anio), style = MaterialTheme.typography.titleLarge)
            Text(
                txt(R.string.inicio_cerraste_el_ano_con_puntos, miles(c.sobrante), cupones),
                Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(verCupones, colors = ButtonDefaults.buttonColors(Tono.Tinta, Color.White)) {
                    Text(txt(R.string.inicio_ver_mis_cupones))
                }
                TextButton(entendido, colors = ButtonDefaults.textButtonColors(contentColor = Tono.Tinta)) {
                    Text(txt(R.string.comun_entendido))
                }
            }
        }
    }

/** Cambiar de mall, o pedirle a otra app de mapas el camino en auto. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HojaMalls(z: Piezas, cerrar: () -> Unit) {
    val man by z.mapas.manifiesto.collectAsStateWithLifecycle()
    val prefs by z.ajustes.valor.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    ModalBottomSheet(cerrar, sheetState = rememberModalBottomSheetState(true)) {
        LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                Text(
                    txt(R.string.inicio_elige_el_mall),
                    Modifier.padding(start = 24.dp, bottom = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            items(man.malls, key = { it.id }) { m ->
                TarjetaMall(
                    m,
                    m.id == prefs.mallId,
                    fin = {
                        IconButton({
                            if (!llegarEnAuto(ctx, m)) z.puente.avisa(txt(R.string.inicio_no_hay_una_app_de))
                        }) {
                            Icon(Icons.Rounded.DirectionsCar, txt(R.string.inicio_llegar_en_auto_a, m.name))
                        }
                    },
                ) {
                    z.malls.abrir(m.id)
                    cerrar()
                }
            }
        }
    }
}

/** Devuelve falso si el teléfono no tiene con qué abrir el camino. */
private fun llegarEnAuto(ctx: Context, m: ResumenMall): Boolean {
    val punto = "${m.lat},${m.lon}"
    val opciones =
        listOf(
            "geo:$punto?q=$punto(${Uri.encode(m.name)})",
            "https://www.google.com/maps/dir/?api=1&destination=$punto",
        )
    return opciones.any { u ->
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, u.toUri()))
            true
        } catch (e: ActivityNotFoundException) {
            Log.i("Inicio", "Sin app para $u", e)
            false
        }
    }
}
