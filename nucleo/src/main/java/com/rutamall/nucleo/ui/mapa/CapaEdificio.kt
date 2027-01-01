package com.rutamall.nucleo.ui.mapa

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.comun.tinte
import com.rutamall.nucleo.ui.tema.LocalColoresMapa
import com.rutamall.nucleo.ui.tema.Tono
import kotlin.math.*

/** El trazo se vuelve a grabar cuando el acercamiento cambia un 15 %: el grosor nunca se aleja más de un 7 %. */
private const val PASO = .14

/**
 * Edificio, pasillos y locales. Se graba una sola vez en metros; al mover, girar o acercar solo cambia la
 * transformación de la capa.
 */
@Composable
internal fun CapaEdificio(d: Dibujo, camara: Camara, elegido: String?, filtro: Categoria?, pines: Set<String>) {
    val col = LocalColoresMapa.current
    val escala by remember(camara) { derivedStateOf { exp(round(ln(camara.zoom) / PASO) * PASO).toFloat() } }
    Canvas(
        Modifier.fillMaxSize().graphicsLayer {
            val o = camara.aPantalla(0.0, 0.0)
            val z = camara.zoom.toFloat()
            transformOrigin = TransformOrigin(0f, 0f)
            translationX = o.x
            translationY = o.y
            rotationZ = Math.toDegrees(camara.giro).toFloat()
            scaleX = z
            scaleY = -z
        }
    ) {
        val z = escala
        translate(1.6f, -1.6f) { drawPath(d.contorno, Color.Black.copy(alpha = .08f)) }
        drawPath(d.contorno, col.edificio)
        drawPath(d.contorno, col.borde, style = Stroke(1.6.dp.toPx() / z))
        drawPath(d.vacios, col.vacio)
        d.suelos.forEach { drawPath(it, col.suelo) }
        d.comidas.forEach { drawPath(it, Categoria.COMIDA.tinte.copy(alpha = .13f)) }
        for (f in d.formas) {
            val base = f.local.categoria.tinte
            val activo = filtro == null || f.local.categoria == filtro
            val c =
                lerp(
                    base,
                    col.edificio,
                    if (elegido == f.local.id || activo && f.local.id in pines) 0f
                    else if (!activo) .84f else .22f + col.mezcla * .5f,
                )
            drawPath(f.camino, c)
            drawPath(f.camino, col.suelo, style = Stroke((if (f.local.kiosk) .8.dp else 1.2.dp).toPx() / z))
            if (f.local.id in pines) drawPath(f.camino, Tono.SolOscuro, style = Stroke(2.6.dp.toPx() / z))
            if (elegido == f.local.id)
                drawPath(
                    f.camino,
                    if (col === com.rutamall.nucleo.ui.tema.MapaOscuro) Color.White else Tono.Tinta,
                    style = Stroke(3.dp.toPx() / z),
                )
        }
    }
}
