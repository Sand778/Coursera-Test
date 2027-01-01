package com.rutamall.nucleo.pantallas.ruta

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.mapa.BotonMapa
import com.rutamall.nucleo.ui.mapa.Camara
import com.rutamall.nucleo.ui.mapa.Marca
import com.rutamall.nucleo.ui.mapa.Plano
import com.rutamall.nucleo.ui.mapa.SelectorPiso
import com.rutamall.nucleo.ui.mapa.Yo
import com.rutamall.nucleo.ui.modelo
import kotlin.math.PI
import kotlinx.coroutines.flow.map

/** Primero pregunta dónde está la persona y enseguida la guía, un paso a la vez. */
@Composable
fun PantallaRuta(z: Piezas, nav: NavHostController, id: String) {
    val m = modelo { RutaModelo(z, id) }
    val estado by m.estado.collectAsStateWithLifecycle()
    var cambia by rememberSaveable { mutableStateOf(false) }
    when (val e = estado) {
        RutaModelo.Cargando -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        RutaModelo.SinDestino ->
            Column {
                Encabezado(txt(R.string.comun_como_llegar), { nav.popBackStack() })
                Vacio(
                    Icons.Rounded.SearchOff,
                    txt(R.string.ruta_ese_lugar_ya_no_esta),
                    txt(R.string.ruta_cambio_en_la_ultima_actualizacion),
                    boton = txt(R.string.ruta_buscar),
                ) {
                    nav.popBackStack()
                    nav.navigate("buscar")
                }
            }
        is RutaModelo.Lista ->
            if (e.origen == null || cambia)
                ElegirOrigen(
                    z,
                    e.abierto,
                    e.destino.nombre,
                    { if (e.origen != null) cambia = false else nav.popBackStack() },
                ) {
                    z.malls.origen = it
                    cambia = false
                }
            else Guia(z, m, e, nav) { cambia = true }
    }
}

@Composable
private fun Guia(
    z: Piezas,
    m: RutaModelo,
    e: RutaModelo.Lista,
    nav: NavHostController,
    cambiarOrigen: () -> Unit,
) {
    val origen = e.origen ?: return
    val ruta = e.ruta
    val act = m.actual
    val (pisoRuta, punto, direccion) = ruta?.en(m.avance) ?: Triple(origen.piso, origen.punto ?: Punto(0.0, 0.0), 0.0)
    val pisoYo = act?.piso ?: pisoRuta
    var piso by remember(ruta) { mutableIntStateOf(pisoYo) }
    var libre by remember { mutableStateOf(false) }
    val rumbo by remember { z.ubicacion.rumbo() }.collectAsStateWithLifecycle(null)
    val gps by remember { z.ubicacion.gps() }.collectAsStateWithLifecycle(null)
    val cam = remember { Camara() }
    with(LocalDensity.current) {
        cam.margenArriba = 200.dp.toPx()
        cam.margenAbajo = 210.dp.toPx()
        cam.margenDerecha = 62.dp.toPx()
    }
    PantallaEncendida()
    Avisar(z, m, e)
    LaunchedEffect(gps) { gps?.let { m.corregirCon(it) } }
    LaunchedEffect(pisoYo) { piso = pisoYo }
    LaunchedEffect(ruta, m.paso) { libre = false }
    val empezo = m.avance > 0 || m.paso > 0
    LaunchedEffect(ruta, (m.avance / 3).toInt(), m.paso, libre, piso, cam.tam) {
        if (ruta == null || libre || cam.tam == Size.Zero) return@LaunchedEffect
        // primero se ve el camino completo del piso; al caminar, la cámara acompaña a la persona
        if (empezo) cam.vuelaA(punto.x, punto.y, 8.5, direccion - Math.PI / 2, 480)
        else {
            val tramo = ruta.puntos.filter { it.piso == piso }.map { Offset(it.x.toFloat(), it.y.toFloat()) }
            if (cam.lista) cam.vuelaA(tramo, 60f, 12.0) else cam.encuadra(tramo, 60f, 12.0)
        }
    }
    Box(Modifier.fillMaxSize()) {
        Plano(
            e.mall,
            piso,
            cam,
            elegido = e.destino.localId,
            ruta = ruta,
            avance = m.avance,
            yo = Yo(pisoYo, punto.x, punto.y, rumbo ?: direccion),
            marcas =
                listOfNotNull(
                    e.destino.punto?.let {
                        val auto = e.destino.localId == null && it == z.malls.auto("")?.punto
                        Marca(e.destino.piso, it.x, it.y, if (auto) "auto" else "destino")
                    }
                ),
            alMover = { libre = true },
        ) {}
        Column(Modifier.fillMaxSize()) {
            Indicacion(z, m, e) { nav.popBackStack() }
            Box(Modifier.weight(1f).fillMaxWidth().padding(12.dp)) {
                SelectorPiso(
                    e.mall,
                    piso,
                    Modifier.align(Alignment.CenterEnd).verticalScroll(rememberScrollState()),
                    ruta?.puntos?.map { it.piso }?.toSet().orEmpty(),
                ) {
                    piso = it
                    libre = true
                }
                if (libre)
                    BotonMapa(
                        Icons.Rounded.MyLocation,
                        txt(R.string.ruta_volver_a_mi_posicion),
                        Modifier.align(Alignment.BottomStart),
                    ) {
                        libre = false
                        piso = pisoYo
                    }
            }
            PanelRuta(z, m, e, nav, cambiarOrigen)
        }
    }
}

/** Mantiene la pantalla encendida mientras se camina. */
@Composable
private fun PantallaEncendida() {
    val vista = LocalView.current
    DisposableEffect(Unit) {
        vista.keepScreenOn = true
        onDispose { vista.keepScreenOn = false }
    }
}

/** Voz, vibración y cuenta de pasos. */
@Composable
private fun Avisar(z: Piezas, m: RutaModelo, e: RutaModelo.Lista) {
    val prefs by z.ajustes.valor.collectAsStateWithLifecycle()
    val voz = rememberVoz(prefs.voz)
    val vibra = LocalHapticFeedback.current
    LaunchedEffect(m.paso, e.ruta) {
        m.actual?.let { p -> e.textos?.let { voz(it.completa(p)) } }
        if (m.paso > 0) vibra.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    // con la pantalla apagada o en otra app se sigue contando: la persona suele guardar el teléfono al caminar
    LaunchedEffect(e.ruta, z.ubicacion.permisoPasos()) {
        z.ubicacion.pasos().collect { m.caminar(RutaModelo.PASO_M) }
    }
}
