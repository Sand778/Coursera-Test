package com.rutamall.nucleo.pantallas.mapa

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocationSearching
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.MallAbierto
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.nombre
import com.rutamall.nucleo.pantallas.mall.DatosPublicacion
import com.rutamall.nucleo.pantallas.ruta.icono
import com.rutamall.nucleo.rutas.Gps
import com.rutamall.nucleo.rutas.PERMISOS_GPS
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.CajaBuscar
import com.rutamall.nucleo.ui.comun.FilaLocal
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.icono
import com.rutamall.nucleo.ui.comun.iconoServicio
import com.rutamall.nucleo.ui.comun.resumen
import com.rutamall.nucleo.ui.mapa.BotonMapa
import com.rutamall.nucleo.ui.mapa.Camara
import com.rutamall.nucleo.ui.mapa.Marca
import com.rutamall.nucleo.ui.mapa.Plano
import com.rutamall.nucleo.ui.mapa.SelectorPiso
import com.rutamall.nucleo.ui.mapa.Yo
import com.rutamall.nucleo.ui.mapa.esquinas
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.ofertas
import com.rutamall.nucleo.ui.resumenes
import com.rutamall.nucleo.ui.tema.LocalColoresMapa
import com.rutamall.nucleo.ui.tema.Tono
import com.rutamall.nucleo.vitrina.Vitrina
import kotlin.math.max
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private fun filtros() =
    listOf(
        "wc" to txt(R.string.comun_banos),
        "atm" to txt(R.string.comun_cajeros),
        "elevator" to txt(R.string.comun_elevadores),
        "escalator" to txt(R.string.mapa_escaleras),
        "exit" to txt(R.string.mapa_entradas),
    )

@Composable
fun PantallaMapa(z: Piezas, nav: NavHostController) {
    val m = modelo { MapaModelo(z) }
    val ab by m.abierto.collectAsStateWithLifecycle()
    val a = ab
    if (a == null) Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() } else Mapa(z, m, a, nav)
}

@Composable
private fun Mapa(z: Piezas, m: MapaModelo, a: MallAbierto, nav: NavHostController) {
    val mall = a.mall
    val piso = m.piso(mall)
    val prefs by z.ajustes.valor.collectAsStateWithLifecycle()
    val ofertas by m.conOferta.collectAsStateWithLifecycle()
    val vitrina by m.vitrina.collectAsStateWithLifecycle()
    val alcance = rememberCoroutineScope()
    val cam = remember(mall.id) { Camara() }
    with(LocalDensity.current) {
        cam.margenArriba = 150.dp.toPx()
        cam.margenAbajo = 24.dp.toPx()
        cam.margenDerecha = 62.dp.toPx()
    }
    val yo = rememberMiPosicion(z)
    LaunchedEffect(z.puente.mapa, mall.id) {
        z.puente.mapa?.let { m.atender(mall, it) }
        z.puente.mapa = null
    }
    LaunchedEffect(mall.id, piso, cam.tam) {
        if (cam.tam == Size.Zero || m.elegido != null) return@LaunchedEffect
        val todo = esquinas(mall.piso(piso))
        if (cam.lista) cam.vuelaA(todo, 24f) else cam.encuadra(todo, 24f)
    }
    LaunchedEffect(m.elegido, cam.tam) {
        val l = mall.porId[m.elegido] ?: return@LaunchedEffect
        if (cam.tam != Size.Zero) cam.vuelaA(l.x, l.y, maxOf(cam.zoom, 6.5))
    }
    val aqui = yo.en(mall, piso)
    LaunchedEffect(yo.gps, yo.siguiendo) {
        if (aqui == null || !yo.siguiendo) return@LaunchedEffect
        if (a.rutas.distancia(Punto(aqui.x, aqui.y), piso) < 180) cam.vuelaA(aqui.x, aqui.y, maxOf(cam.zoom, 4.0))
        else {
            yo.siguiendo = false
            z.puente.avisa(txt(R.string.mapa_estas_fuera_de, mall.name))
        }
    }
    Box(Modifier.fillMaxSize()) {
        Plano(
            mall,
            piso,
            cam,
            elegido = m.elegido,
            filtro = m.categoria,
            servicio = m.servicio,
            promos = ofertas,
            pines = vitrina.pines,
            yo = aqui,
            marcas =
                listOfNotNull(
                    prefs.estacionado?.takeIf { it.mallId == mall.id }?.let { Marca(it.piso, it.x, it.y, "auto") }
                ) + vitrina.disponibles.mapNotNull { it.marca() },
            alTocarMarca = { k -> if (k.id.isNotEmpty()) m.verDisponible(k.id) },
            alMover = { yo.siguiendo = false },
            alTocarServicio = { m.verServicio(mall, it.kind) },
        ) {
            m.elegir(it?.id)
        }
        BarraMapa(m, mall) { nav.navigate("buscar") }
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SelectorPiso(mall, piso) { m.verPiso(mall, it) }
            BotonMapa(
                if (yo.siguiendo) Icons.Rounded.MyLocation else Icons.Rounded.LocationSearching,
                txt(R.string.mapa_mostrar_mi_ubicacion),
                f = yo::pedir,
            )
            BotonMapa(Icons.Rounded.ZoomOutMap, txt(R.string.mapa_ver_todo_el_piso)) {
                yo.siguiendo = false
                alcance.launch { cam.vuelaA(esquinas(mall.piso(piso)), 24f) }
            }
            BotonMapa(Icons.Rounded.DirectionsCar, txt(R.string.comun_mi_auto)) { nav.navigate("auto") }
        }
        AnimatedVisibility(
            m.elegido != null || m.servicio != null || m.disponible != null,
            Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            Surface(
                Modifier.padding(12.dp).fillMaxWidth().widthIn(max = 560.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
            ) {
                val l = mall.porId[m.elegido]
                val k = m.servicio
                val d = vitrina.disponibles.firstOrNull { it.id == m.disponible }
                if (d != null) FichaDisponible(z, d, mall, m::limpiar)
                else if (l != null) FichaCorta(m, l, mall, l.id in ofertas, vitrina, nav)
                else if (k != null) ListaServicios(z, a, k, m::limpiar) { nav.navigate("ruta/poi-$it") }
            }
        }
    }
    BackHandler(m.algo, m::limpiar)
}

/** Buscador y filtros sobre el plano. */
@Composable
private fun BarraMapa(m: MapaModelo, mall: Mall, buscar: () -> Unit) {
    val fondo = LocalColoresMapa.current.fondo
    Column(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(fondo, fondo.copy(alpha = .85f), Color.Transparent)))
            .statusBarsPadding()
    ) {
        CajaBuscar(
            txt(R.string.mapa_busca_en, mall.name),
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.onSurface,
            Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp),
            buscar,
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filtros().filter { k -> mall.servicios.any { it.kind == k.first } }) { (k, t) ->
                ChipMapa(t, iconoServicio(k), m.servicio == k) { m.verServicio(mall, k.takeIf { m.servicio != it }) }
            }
            items(Categoria.entries.filter { c -> mall.locales.any { it.categoria == c } }) { c ->
                ChipMapa(c.nombre, c.icono, m.categoria == c) {
                    m.verCategoria(mall, c.takeIf { m.categoria != it })
                }
            }
        }
    }
}

/** Lo esencial del local que se tocó en el plano. */
@Composable
private fun FichaCorta(
    m: MapaModelo,
    l: Local,
    mall: Mall,
    oferta: Boolean,
    vitrina: Vitrina,
    nav: NavHostController,
) {
    val res by m.resumenes.collectAsStateWithLifecycle()
    val funciones by m.funciones.collectAsStateWithLifecycle()
    Column(Modifier.padding(bottom = 14.dp)) {
        FilaLocal(
            l,
            mall,
            resumen = res[l.id].takeIf { Funcion.RESENAS in funciones },
            oferta = oferta,
            nuevo = l.id in vitrina.nuevos,
            anuncio = l.id in vitrina.pines,
            alTocar = { nav.navigate("local/${l.id}") },
        ) {
            IconButton({ m.elegir(null) }) { Icon(Icons.Rounded.Close, txt(R.string.comun_cerrar)) }
        }
        if (l.conf == 1)
            Text(
                txt(R.string.mapa_ubicacion_aproximada_en_este_piso),
                Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotonSol(txt(R.string.comun_como_llegar), Icons.Rounded.Directions, Modifier.weight(1f)) {
                nav.navigate("ruta/${l.id}")
            }
            BotonBorde(txt(R.string.comun_ver_local), modifier = Modifier.weight(1f)) { nav.navigate("local/${l.id}") }
        }
    }
}

/** Dónde queda en el plano, si el mall lo dijo. */
private fun Publicacion.marca(): Marca? {
    return Marca(piso ?: return null, x ?: return null, y ?: return null, "disponible", id)
}

@Composable
private fun FichaDisponible(z: Piezas, p: Publicacion, mall: Mall, cerrar: () -> Unit) =
    Row(Modifier.padding(start = 20.dp, top = 8.dp, bottom = 14.dp, end = 4.dp)) {
        Column(Modifier.weight(1f).padding(top = 8.dp)) {
            Insignia(txt(R.string.mapa_disponible), Tono.Turquesa)
            DatosPublicacion(z, p, mall)
        }
        IconButton(cerrar) { Icon(Icons.Rounded.Close, txt(R.string.comun_cerrar)) }
    }

@Composable
private fun ChipMapa(t: String, i: ImageVector, on: Boolean, f: () -> Unit) =
    Surface(
        f,
        Modifier.semantics { selected = on },
        shape = CircleShape,
        color = if (on) Tono.Tinta else MaterialTheme.colorScheme.surface,
        contentColor = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
        shadowElevation = 3.dp,
        border = if (on) BorderStroke(2.dp, Tono.Sol) else null,
    ) {
        Row(
            Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(i, null, Modifier.size(18.dp))
            Text(t, style = MaterialTheme.typography.labelLarge)
        }
    }

/** El punto azul del mapa. El GPS solo se enciende cuando la persona lo pide. */
@Stable
internal class MiPosicion(private val z: Piezas, private val lanzarPermiso: () -> Unit) {
    var gps by mutableStateOf<Gps?>(null)
    var rumbo by mutableStateOf<Double?>(null)
    var siguiendo by mutableStateOf(false)
    var permiso by mutableStateOf(z.ubicacion.permisoGps())

    fun en(m: Mall, piso: Int): Yo? = gps?.let {
        val p = m.aMetros(it.lat, it.lon)
        Yo(piso, p.x, p.y, rumbo, it.error)
    }

    fun pedir() {
        if (!permiso) lanzarPermiso()
        else if (!z.ubicacion.gpsEncendido()) z.puente.avisa(txt(R.string.mapa_enciende_la_ubicacion_del_telefono))
        siguiendo = true
    }
}

@Composable
private fun rememberMiPosicion(z: Piezas): MiPosicion {
    val lanza = remember { mutableStateOf({}) }
    val p = remember { MiPosicion(z) { lanza.value() } }
    val pedir =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            p.permiso = z.ubicacion.permisoGps()
            if (!p.permiso) z.puente.avisa(txt(R.string.mapa_sin_permiso_de_ubicacion_elige))
        }
    lanza.value = { pedir.launch(PERMISOS_GPS) }
    val ciclo = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(p.permiso, p.siguiendo, ciclo) {
        if (!p.siguiendo) return@LaunchedEffect
        ciclo.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (p.permiso) launch { z.ubicacion.gps().collect { p.gps = it } }
            launch { z.ubicacion.rumbo().collect { p.rumbo = it } }
        }
    }
    return p
}
