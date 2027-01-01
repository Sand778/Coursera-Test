package com.rutamall.nucleo.ui.mapa

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.pantallas.ruta.icono
import com.rutamall.nucleo.rutas.Ruta
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.comun.encima
import com.rutamall.nucleo.ui.comun.iconoServicio
import com.rutamall.nucleo.ui.tema.LocalColoresMapa
import com.rutamall.nucleo.ui.tema.Tono
import kotlin.math.*
import kotlin.math.PI
import kotlin.math.abs

@Composable
internal fun CapaRuta(ruta: Ruta, piso: Int, camara: Camara, avance: Double, fase: State<Float>) {
    val halo = LocalColoresMapa.current.halo
    Canvas(Modifier.fillMaxSize().graphicsLayer {}) { dibujaRuta(ruta, piso, camara, avance, fase.value, halo) }
}

/** Lo que va encima de todo: destino, auto, locales disponibles y dónde está la persona. */
@Composable
internal fun CapaMarcas(piso: Int, camara: Camara, marcas: List<Marca>, yo: Yo?, fase: State<Float>) {
    val col = LocalColoresMapa.current
    val pin = rememberVectorPainter(iconoServicio(""))
    val auto = rememberVectorPainter(Categoria.AUTOMOTRIZ.icono)
    val llave = rememberVectorPainter(Icons.Rounded.Key)
    Canvas(Modifier.fillMaxSize().graphicsLayer {}) {
        marcas
            .filter { it.piso == piso }
            .forEach { m ->
                val s = camara.aPantalla(m.x, m.y)
                if (m.tipo == "auto") insignia(s, auto, Tono.Tinta, 14.dp.toPx(), col.halo)
                else if (m.tipo == "disponible") insignia(s, llave, Tono.TurquesaOscuro, 12.dp.toPx(), col.halo)
                else {
                    val t = 44.dp.toPx()
                    val sube = abs(sin(fase.value * PI)).toFloat() * 5.dp.toPx()
                    drawOval(
                        Color.Black.copy(alpha = .22f),
                        s - Offset(9.dp.toPx(), 3.dp.toPx()),
                        Size(18.dp.toPx(), 6.dp.toPx()),
                    )
                    translate(s.x - t / 2, s.y - t * .92f - sube) {
                        with(pin) { draw(Size(t, t), colorFilter = ColorFilter.tint(Tono.CoralOscuro)) }
                    }
                }
            }
        yo?.takeIf { it.piso == piso }
            ?.let { y ->
                val s = camara.aPantalla(y.x, y.y)
                if (y.error > 3) drawCircle(Tono.Cobalto.copy(alpha = .13f), y.error * camara.zoom.toFloat(), s)
                y.rumbo?.let { r ->
                    rotateRad((-r + camara.giro).toFloat(), s) {
                        val c =
                            Path().apply {
                                moveTo(s.x, s.y)
                                arcTo(Rect(s, 38.dp.toPx()), -32f, 64f, false)
                                close()
                            }
                        drawPath(
                            c,
                            Brush.radialGradient(
                                listOf(Tono.Cobalto.copy(alpha = .5f), Color.Transparent),
                                s,
                                38.dp.toPx(),
                            ),
                        )
                    }
                }
                drawCircle(Color.Black.copy(alpha = .18f), 13.dp.toPx(), s + Offset(0f, 2f))
                drawCircle(Color.White, 12.dp.toPx(), s)
                drawCircle(Tono.Cobalto, 8.5.dp.toPx(), s)
            }
    }
}

/** Un ícono dentro de un círculo de color. */
internal fun DrawScope.insignia(s: Offset, icono: Painter, c: Color, r: Float, halo: Color) {
    drawCircle(halo, r + 1.8.dp.toPx(), s)
    drawCircle(c, r, s)
    val t = r * 1.24f
    translate(s.x - t / 2, s.y - t / 2) { with(icono) { draw(Size(t, t), colorFilter = ColorFilter.tint(c.encima())) } }
}
