package com.rutamall.nucleo.pantallas.mapa

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.pantallas.local.opiniones
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.mapa.Camara
import com.rutamall.nucleo.ui.mapa.Marca
import com.rutamall.nucleo.ui.mapa.Plano
import com.rutamall.nucleo.ui.mapa.SelectorPiso
import kotlinx.coroutines.launch

/** La persona toca el lugar real del local y su mapa se corrige. */
@Composable
fun PantallaCorregir(z: Piezas, nav: NavHostController, id: String) {
    val ab by z.malls.abierto.collectAsStateWithLifecycle()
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
        Encabezado(txt(R.string.mapa_donde_esta, l.name), { nav.popBackStack() })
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
                    if (p == null) txt(R.string.mapa_toca_en_el_plano_donde)
                    else txt(R.string.mapa_es_aqui_toca_otra_vez),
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
                    txt(R.string.mapa_guardar_posicion),
                    Icons.Rounded.Check,
                    Modifier.align(Alignment.BottomCenter).padding(16.dp).navigationBarsPadding().fillMaxWidth(),
                ) {
                    z.alcance.launch {
                        z.opiniones.corregir(l, a.mall.id, piso, q)
                        z.puente.avisa(txt(R.string.mapa_gracias_movimos_en_tu_mapa, l.name))
                    }
                    nav.popBackStack()
                }
            }
        }
    }
}
