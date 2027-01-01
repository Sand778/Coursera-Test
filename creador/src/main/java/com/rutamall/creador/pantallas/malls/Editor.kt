package com.rutamall.creador.pantallas.malls

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.pantallas.Selva
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.mapa.Camara
import com.rutamall.nucleo.ui.mapa.Plano
import com.rutamall.nucleo.ui.mapa.SelectorPiso
import com.rutamall.nucleo.ui.mapa.esquinas
import kotlin.math.roundToInt

/** Con qué se abre el editor: nada, un local para moverlo, una posición propuesta o un local nuevo. */
data class AlAbrir(
    val local: String? = null,
    val propuesta: Triple<Int, Double, Double>? = null,
    val nuevo: Boolean = false,
)

@Composable
fun PantallaEditor(t: Taller, nav: NavHostController, mallId: String, con: AlAbrir) {
    val m = modeloDe { EditorModelo(t, mallId, con.local, con.propuesta, con.nuevo) }
    val r = m.repasado.collectAsStateWithLifecycle().value?.takeIf { m.listo } ?: return
    val salir: () -> Unit = { nav.popBackStack() }
    BackHandler(m.colocando != null && con.local == null) { m.cancela() }
    Encuadra(m, r.mall)
    Column(Modifier.fillMaxSize().imePadding()) {
        Encabezado("Mapa de ${r.mall.short}", salir, Selva) {
            if (m.colocando == null) TextButton({ m.agregando = !m.agregando }) { Text("Agregar", color = Color.White) }
        }
        Box(Modifier.weight(1f)) {
            Plano(
                r.mall,
                m.piso,
                m.cam,
                elegido = m.elegido,
                servicio = m.servicio?.kind,
                alTocarServicio = m::toca,
                alTocarPunto = if (m.colocando == null || m.llenando) null else ({ m.pin = it }),
                alTocar = m::toca,
            )
            m.pin?.let { p -> Pin(m.cam, p, !m.llenando) { m.pin = it } }
            SelectorPiso(r.mall, m.piso, Modifier.align(Alignment.CenterEnd).padding(12.dp)) { m.piso = it }
        }
        Panel(m, r, nav, salir)
    }
}

@Composable
private fun Encuadra(m: EditorModelo, mall: Mall) {
    val cam = m.cam
    LaunchedEffect(cam.tam, m.piso) {
        if (cam.tam == Size.Zero || cam.lista) return@LaunchedEffect
        val p = m.pin
        if (p == null) cam.encuadra(esquinas(mall.piso(m.piso)))
        else {
            val x = p.x.toFloat()
            val y = p.y.toFloat()
            cam.encuadra(listOf(Offset(x - CERCA, y - CERCA), Offset(x + CERCA, y + CERCA)))
        }
    }
}

private const val CERCA = 35f

/** Un pin que se arrastra con el dedo. La punta marca el lugar exacto. */
@Composable
private fun Pin(cam: Camara, p: Punto, libre: Boolean, mueve: (Punto) -> Unit) {
    val actual by rememberUpdatedState(p)
    val pone by rememberUpdatedState(mueve)
    fun corre(dx: Double, dy: Double) =
        CustomAccessibilityAction(rumbo(dx, dy)) {
            pone(Punto(actual.x + dx, actual.y + dy))
            true
        }
    Box(
        Modifier.offset {
                val o = cam.aPantalla(p.x, p.y)
                // la punta del dibujo queda al 92 % de su altura
                IntOffset((o.x - PIN.toPx() / 2).roundToInt(), (o.y - PIN.toPx() * .92f).roundToInt())
            }
            .size(PIN)
            .testTag("pin")
            .semantics {
                contentDescription = "Pin del lugar"
                if (libre) customActions = listOf(corre(0.0, 1.0), corre(0.0, -1.0), corre(1.0, 0.0), corre(-1.0, 0.0))
            }
            .pointerInput(libre) {
                if (!libre) return@pointerInput
                detectDragGestures { c, d ->
                    c.consume()
                    pone(cam.aMetros(cam.aPantalla(actual.x, actual.y) + d))
                }
            }
    ) {
        // borde blanco: se distingue sobre cualquier color de local
        Icon(Icons.Rounded.Place, null, Modifier.size(PIN), tint = Color.White)
        Icon(Icons.Rounded.Place, null, Modifier.size(PIN).padding(5.dp), tint = Selva)
    }
}

private fun rumbo(dx: Double, dy: Double) =
    "Mover un metro al " +
        when {
            dy > 0 -> "norte"
            dy < 0 -> "sur"
            dx > 0 -> "este"
            else -> "oeste"
        }

private val PIN = 64.dp
