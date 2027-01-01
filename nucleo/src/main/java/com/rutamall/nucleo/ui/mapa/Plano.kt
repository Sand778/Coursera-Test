package com.rutamall.nucleo.ui.mapa

import androidx.compose.animation.core.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.Servicio
import com.rutamall.nucleo.rutas.Ruta
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.comun.sinMovimiento
import com.rutamall.nucleo.ui.tema.LocalColoresMapa
import kotlin.math.*
import kotlin.math.abs
import kotlin.math.hypot

data class Yo(val piso: Int, val x: Double, val y: Double, val rumbo: Double?, val error: Float = 0f)

/** `tipo`: «destino», «auto», «corregir» o «disponible». */
data class Marca(val piso: Int, val x: Double, val y: Double, val tipo: String, val id: String = "")

@Composable
fun Plano(
    mall: Mall,
    piso: Int,
    camara: Camara,
    modifier: Modifier = Modifier,
    elegido: String? = null,
    filtro: Categoria? = null,
    servicio: String? = null,
    promos: Set<String> = emptySet(),
    pines: Set<String> = emptySet(),
    ruta: Ruta? = null,
    avance: Double = 0.0,
    yo: Yo? = null,
    marcas: List<Marca> = emptyList(),
    alMover: () -> Unit = {},
    alTocarServicio: (Servicio) -> Unit = {},
    alTocarMarca: (Marca) -> Unit = {},
    alTocarPunto: ((Punto) -> Unit)? = null,
    alTocar: (Local?) -> Unit,
) {
    val p = remember(mall, piso) { mall.piso(piso) }
    val d = remember(mall, piso) { preparar(mall, p) }
    SideEffect { camara.limites = d.contorno.getBounds() }
    val fase =
        if (ruta != null && !sinMovimiento())
            rememberInfiniteTransition(label = "ruta")
                .animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "fase")
        else remember { mutableFloatStateOf(0f) }
    val poi = remember(mall, piso) { mall.servicios.filter { it.piso == piso } }
    val tocar by rememberUpdatedState(alTocar)
    val mover by rememberUpdatedState(alMover)
    val punto by rememberUpdatedState(alTocarPunto)
    val tocarS by rememberUpdatedState(alTocarServicio)
    val tocarM by rememberUpdatedState(alTocarMarca)
    val lasMarcas by rememberUpdatedState(marcas)
    val pedido by rememberUpdatedState(servicio)

    Box(
        modifier
            .fillMaxSize()
            .clipToBounds() // al acercar, el edificio es más grande que su espacio
            .background(LocalColoresMapa.current.fondo)
            .semantics {
                contentDescription = txt(R.string.comun_plano_de_usa_la_busqueda, mall.name, p.name)
            }
            .onSizeChanged { camara.tam = Size(it.width.toFloat(), it.height.toFloat()) }
            .pointerInput(mall, piso) {
                detectTransformGestures { c, pan, z, r ->
                    camara.mueve(c, pan, z, if (abs(z - 1f) > .002f || abs(r) > 1.2f) r else 0f)
                    mover()
                }
            }
            .pointerInput(mall, piso) {
                detectTapGestures(
                    onDoubleTap = {
                        camara.mueve(it, Offset.Zero, 1.8f, 0f)
                        mover()
                    }
                ) { o ->
                    val q = camara.aMetros(o)
                    punto?.let {
                        it(q)
                        return@detectTapGestures
                    }
                    val r = 20.dp.toPx()
                    lasMarcas
                        .firstOrNull {
                            it.piso == piso &&
                                it.id.isNotEmpty() &&
                                (camara.aPantalla(it.x, it.y) - o).getDistance() < r
                        }
                        ?.let {
                            tocarM(it)
                            return@detectTapGestures
                        }
                    val s =
                        poi.filter { camara.zoom > 1.5 || it.kind == pedido }
                            .minByOrNull { (camara.aPantalla(it.x, it.y) - o).getDistance() }
                            ?.takeIf { (camara.aPantalla(it.x, it.y) - o).getDistance() < r }
                    val dir = d.formas.lastOrNull { dentro(it.poly, q.x, q.y) }
                    if (s != null && (dir == null || dir.area > 60)) tocarS(s)
                    else
                        tocar(
                            dir?.local
                                ?: d.formas
                                    .minByOrNull { hypot(it.cx - q.x, it.cy - q.y) }
                                    ?.takeIf { hypot(it.cx - q.x, it.cy - q.y) * camara.zoom < r }
                                    ?.local
                        )
                }
            }
    ) {
        if (camara.tam == Size.Zero) return@Box
        // cada capa se redibuja solo cuando cambia lo suyo: mover el mapa no repinta los locales, y la línea que se
        // mueve sobre la ruta no repinta nada más
        CapaEdificio(d, camara, elegido, filtro, pines)
        if (ruta != null) CapaRuta(ruta, piso, camara, avance, fase)
        CapaRotulos(mall, p, d, poi, camara, elegido, filtro, servicio, promos, pines)
        if (yo != null || marcas.isNotEmpty()) CapaMarcas(piso, camara, marcas, yo, fase)
    }
}
