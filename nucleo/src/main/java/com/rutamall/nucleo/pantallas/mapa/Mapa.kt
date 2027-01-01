package com.rutamall.nucleo.pantallas.mapa

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.rutamall.nucleo.pantallas.inicio.*
import com.rutamall.nucleo.pantallas.local.*
import com.rutamall.nucleo.pantallas.ofertas.*
import com.rutamall.nucleo.pantallas.ruta.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*
import kotlinx.coroutines.launch

@Composable
fun PantallaMapa(e: Estado, nav: NavHostController) {
    val ab by e.abierto.collectAsStateWithLifecycle()
    val a = ab ?: return Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
    val m = a.mall
    val promos by e.promos.collectAsStateWithLifecycle()
    val res by e.resumenes.collectAsStateWithLifecycle()
    val prefs by e.prefs.collectAsStateWithLifecycle()
    val alcance = rememberCoroutineScope()
    val den = LocalDensity.current
    var piso by rememberSaveable(m.id) { mutableIntStateOf(m.pisos.first { it.id >= 1 }.id) }
    var elegido by rememberSaveable(m.id) { mutableStateOf<String?>(null) }
    var servicio by remember { mutableStateOf<String?>(null) }
    var cat by remember { mutableStateOf<Categoria?>(null) }
    var guardaAuto by remember { mutableStateOf(false) }
    val cam =
        remember(m.id) { Camara() }
            .apply {
                margenArriba = with(den) { 150.dp.toPx() }
                margenAbajo = with(den) { 24.dp.toPx() }
                margenDerecha = with(den) { 62.dp.toPx() }
            }
    var gps by remember { mutableStateOf<Gps?>(null) }
    var siguiendo by remember { mutableStateOf(false) }
    var conPermiso by remember { mutableStateOf(e.z.ubicacion.permisoGps()) }
    val pedir =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            conPermiso = e.z.ubicacion.permisoGps()
            if (!conPermiso) e.avisa("Sin permiso de ubicación. Puedes elegir a mano dónde estás.")
        }
    var rumbo by remember { mutableStateOf<Double?>(null) }
    LaunchedEffect(conPermiso, siguiendo) {
        if (conPermiso && siguiendo) launch { e.z.ubicacion.gps().collect { gps = it } }
        if (siguiendo) launch { e.z.ubicacion.rumbo().collect { rumbo = it } }
    }
    LaunchedEffect(e.servicioPedido, e.categoriaPedida, e.localPedido, m.id) {
        e.servicioPedido?.let {
            servicio = it
            cat = null
            elegido = null
            if (m.servicios.none { s -> s.kind == it && s.piso == piso })
                m.servicios.firstOrNull { s -> s.kind == it }?.let { s -> piso = s.piso }
            e.servicioPedido = null
        }
        e.categoriaPedida?.let {
            cat = it
            servicio = null
            elegido = null
            if (m.locales.none { l -> l.categoria == it && l.piso == piso })
                m.locales.firstOrNull { l -> l.categoria == it }?.let { l -> piso = l.piso }
            e.categoriaPedida = null
        }
        e.localPedido?.let { id ->
            m.porId[id]?.let { l ->
                piso = l.piso
                elegido = id
                cat = null
                servicio = null
            }
            e.localPedido = null
        }
    }
    LaunchedEffect(m.id, piso, cam.tam) {
        if (cam.tam != Size.Zero && elegido == null) {
            if (cam.lista) cam.vuelaA(esquinas(m.piso(piso)), 24f) else cam.encuadra(esquinas(m.piso(piso)), 24f)
        }
    }
    LaunchedEffect(elegido, cam.tam) {
        m.porId[elegido ?: return@LaunchedEffect]?.let { l ->
            if (cam.tam != Size.Zero) cam.vuelaA(l.x, l.y, maxOf(cam.zoom, 6.5))
        }
    }
    val yo = gps?.let {
        val p = m.aMetros(it.lat, it.lon)
        Yo(piso, p.x, p.y, rumbo, it.error)
    }
    LaunchedEffect(gps, siguiendo) {
        val y = yo ?: return@LaunchedEffect
        if (siguiendo) {
            if (a.rutas.distancia(Punto(y.x, y.y), piso) < 180) cam.vuelaA(y.x, y.y, maxOf(cam.zoom, 4.0))
            else {
                siguiendo = false
                e.avisa("Estás fuera de ${m.name}. Toca “Ir al mall” en Inicio para llegar.")
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Plano(
            m,
            piso,
            cam,
            elegido = elegido,
            filtro = cat,
            servicio = servicio,
            promos = promos.filter { it.mallId == m.id }.map { it.localId }.toSet(),
            yo = yo.takeIf { siguiendo || gps != null },
            marcas =
                listOfNotNull(
                    prefs.estacionado?.takeIf { it.mallId == m.id }?.let { Marca(it.piso, it.x, it.y, "auto") }
                ),
            alMover = { siguiendo = false },
            alTocarServicio = {
                servicio = it.kind
                elegido = null
            },
        ) {
            elegido = it?.id
        }
        Column(
            Modifier.fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            LocalColoresMapa.current.fondo,
                            LocalColoresMapa.current.fondo.copy(alpha = .85f),
                            Color.Transparent,
                        )
                    )
                )
                .statusBarsPadding()
        ) {
            Surface(
                { nav.navigate("buscar") },
                Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp).fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 5.dp,
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Busca en ${m.name}",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    listOf(
                            "wc" to "Baños",
                            "elevator" to "Elevadores",
                            "escalator" to "Escaleras",
                            "atm" to "Cajeros",
                            "exit" to "Entradas",
                        )
                        .filter { k -> m.servicios.any { it.kind == k.first } }
                ) { (k, t) ->
                    ChipMapa(t, iconoServicio(k), servicio == k) {
                        servicio = if (servicio == k) null else k
                        cat = null
                        elegido = null
                    }
                }
                items(Categoria.entries.filter { c -> m.locales.any { it.categoria == c } }) { c ->
                    ChipMapa(c.titulo, c.icono, cat == c) {
                        cat = if (cat == c) null else c
                        servicio = null
                        elegido = null
                    }
                }
            }
        }
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SelectorPiso(m, piso) {
                elegido = null
                piso = it
            }
            BotonMapa(
                if (siguiendo) Icons.Rounded.MyLocation else Icons.Rounded.LocationSearching,
                "Mostrar mi ubicación",
            ) {
                if (!conPermiso)
                    pedir.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                    )
                else if (!e.z.ubicacion.gpsEncendido()) e.avisa("Enciende la ubicación del teléfono.")
                siguiendo = true
            }
            BotonMapa(Icons.Rounded.ZoomOutMap, "Ver todo el piso") {
                siguiendo = false
                alcance.launch { cam.vuelaA(esquinas(m.piso(piso)), 24f) }
            }
            BotonMapa(Icons.Rounded.DirectionsCar, "Guardar dónde estacioné") { guardaAuto = true }
        }
        AnimatedVisibility(
            elegido != null || servicio != null,
            Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            val l = elegido?.let { m.porId[it] }
            Surface(
                Modifier.padding(12.dp).fillMaxWidth().widthIn(max = 560.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
            ) {
                if (l != null)
                    Column(Modifier.padding(bottom = 14.dp)) {
                        FilaLocal(
                            l,
                            m,
                            resumen = res[l.id],
                            promo = promos.any { it.localId == l.id },
                            alTocar = { nav.navigate("local/${l.id}") },
                        ) {
                            IconButton({ elegido = null }) { Icon(Icons.Rounded.Close, "Cerrar") }
                        }
                        if (l.conf == 1)
                            Text(
                                "Posición aproximada dentro del piso.",
                                Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BotonSol("Cómo llegar", Icons.Rounded.Directions, Modifier.weight(1f)) {
                                nav.navigate("ruta/${l.id}")
                            }
                            OutlinedButton(
                                { nav.navigate("local/${l.id}") },
                                Modifier.weight(1f).heightIn(min = 52.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text("Ver local")
                            }
                        }
                    }
                else
                    servicio?.let { k ->
                        ListaServicios(e, a, k, { servicio = null }) { i -> nav.navigate("ruta/poi-$i") }
                    }
            }
        }
    }
    BackHandler(elegido != null || servicio != null || cat != null) {
        elegido = null
        servicio = null
        cat = null
    }
    if (guardaAuto) DialogoAuto(e, a, piso, yo, { guardaAuto = false }) { nav.navigate("ruta/auto") }
}

@Composable
private fun ChipMapa(t: String, i: ImageVector, on: Boolean, f: () -> Unit) =
    Surface(
        f,
        shape = CircleShape,
        color = if (on) Tono.Tinta else MaterialTheme.colorScheme.surface,
        contentColor = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
        shadowElevation = 3.dp,
        border = if (on) BorderStroke(2.dp, Tono.Sol) else null,
        modifier = Modifier.semantics { selected = on },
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
