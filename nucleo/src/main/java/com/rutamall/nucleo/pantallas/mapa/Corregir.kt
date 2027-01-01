package com.rutamall.nucleo.pantallas.mapa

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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

/** La persona toca el lugar real del local y su mapa se corrige. */
@Composable
fun PantallaCorregir(e: Estado, nav: NavHostController, id: String) {
    val ab by e.abierto.collectAsStateWithLifecycle()
    val a = ab ?: return
    val l = a.mall.porId[id] ?: return
    var piso by rememberSaveable { mutableIntStateOf(l.piso) }
    var p by remember { mutableStateOf<Punto?>(null) }
    val cam = remember {
        Camara()
    }
        .apply {
            margenArriba = with(LocalDensity.current) { 60.dp.toPx() }
            margenAbajo = with(LocalDensity.current) { 60.dp.toPx() }
        }
    LaunchedEffect(cam.tam, piso) {
        if (cam.tam != Size.Zero && !cam.lista) {
            cam.encuadra(
                listOf(Offset(l.x.toFloat() - 40, l.y.toFloat() - 40), Offset(l.x.toFloat() + 40, l.y.toFloat() + 40))
            )
        }
    }
    Column(Modifier.fillMaxSize()) {
        Encabezado("Corregir ${l.name}", { nav.popBackStack() })
        Box(Modifier.weight(1f)) {
            Plano(
                a.mall,
                piso,
                cam,
                elegido = l.id,
                marcas = listOfNotNull(p?.let { Marca(piso, it.x, it.y, "corregir") }),
                alTocarPunto = { p = it },
            ) {}
            Surface(
                Modifier.padding(12.dp).align(Alignment.TopCenter),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 5.dp,
            ) {
                Text(
                    if (p == null) "Toca en el plano dónde está de verdad."
                    else "¿Es aquí? Toca otra vez para moverlo.",
                    Modifier.padding(14.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            SelectorPiso(a.mall, piso, Modifier.align(Alignment.CenterEnd).padding(12.dp)) {
                piso = it
                p = null
            }
            p?.let { q ->
                BotonSol(
                    "Guardar posición",
                    Icons.Rounded.Check,
                    Modifier.align(Alignment.BottomCenter).padding(16.dp).navigationBarsPadding().fillMaxWidth(),
                ) {
                    e.corregir(l, piso, q) { nav.popBackStack() }
                }
            }
        }
    }
}
