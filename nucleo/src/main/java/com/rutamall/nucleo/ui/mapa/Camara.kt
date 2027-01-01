package com.rutamall.nucleo.ui.mapa

import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.ui.comun.*
import kotlin.math.*

/** Cámara del plano: centro en metros, escala en píxeles por metro y giro en radianes. */
@Stable
class Camara {
    var cx by mutableDoubleStateOf(0.0)
    var cy by mutableDoubleStateOf(0.0)
    var zoom by mutableDoubleStateOf(3.0)
    var giro by mutableDoubleStateOf(0.0)
    var tam by mutableStateOf(Size.Zero)
    var margenArriba = 0f
    var margenAbajo = 0f
    var margenDerecha = 0f
    var lista by mutableStateOf(false)

    /**
     * Hasta dónde puede ir el centro al mover el plano con el dedo, en metros: así el edificio no se pierde de vista.
     */
    var limites: Rect? = null
    private val medioX
        get() = (tam.width - margenDerecha) / 2

    private val medioY
        get() = (tam.height + margenArriba - margenAbajo) / 2

    fun aPantalla(x: Double, y: Double): Offset {
        val dx = (x - cx) * zoom
        val dy = -(y - cy) * zoom
        val c = cos(giro)
        val s = sin(giro)
        return Offset((dx * c - dy * s + medioX).toFloat(), (dx * s + dy * c + medioY).toFloat())
    }

    fun aMetros(o: Offset): Punto {
        val px = o.x - medioX
        val py = o.y - medioY
        val c = cos(-giro)
        val s = sin(-giro)
        return Punto(cx + (px * c - py * s) / zoom, cy - (px * s + py * c) / zoom)
    }

    fun mueve(foco: Offset, pan: Offset, factor: Float, rot: Float) {
        val antes = aMetros(foco)
        zoom = (zoom * factor).coerceIn(.25, 60.0)
        giro += Math.toRadians(rot.toDouble())
        val d = aMetros(foco + pan)
        cx += antes.x - d.x
        cy += antes.y - d.y
        limites?.let {
            cx = cx.coerceIn(it.left.toDouble(), it.right.toDouble())
            cy = cy.coerceIn(it.top.toDouble(), it.bottom.toDouble())
        }
    }

    private data class Vista(val x: Double, val y: Double, val z: Double, val g: Double)

    private fun encuadre(pts: List<Offset>, relleno: Float, max: Double, g: Double): Vista {
        val c = cos(g)
        val s = sin(g)
        val r = pts.map {
            Offset((it.x * c + it.y * s).toFloat(), (-it.x * s + it.y * c).toFloat())
        } // ejes de pantalla (y hacia arriba)
        val x0 = r.minOf { it.x }
        val x1 = r.maxOf { it.x }
        val y0 = r.minOf { it.y }
        val y1 = r.maxOf { it.y }
        val w = tam.width - margenDerecha - 2 * relleno
        val h = tam.height - margenArriba - margenAbajo - 2 * relleno
        val z = min(w / max(1f, x1 - x0), h / max(1f, y1 - y0)).toDouble().coerceIn(.25, max)
        val mx = (x0 + x1) / 2
        val my = (y0 + y1) / 2
        return Vista((mx * c - my * s), (mx * s + my * c), z, g)
    }

    fun encuadra(pts: List<Offset>, relleno: Float = 40f, max: Double = 24.0, g: Double = 0.0) {
        if (tam == Size.Zero || pts.isEmpty()) return
        val v = encuadre(pts, relleno, max, g)
        cx = v.x
        cy = v.y
        zoom = v.z
        giro = v.g
        lista = true
    }

    suspend fun vuelaA(pts: List<Offset>, relleno: Float = 60f, max: Double = 24.0, g: Double = 0.0) {
        if (tam == Size.Zero || pts.isEmpty()) return
        vuela(encuadre(pts, relleno, max, g))
    }

    suspend fun vuelaA(x: Double, y: Double, z: Double = zoom, g: Double = giro, ms: Int = 550) =
        vuela(Vista(x, y, z, g), ms)

    private suspend fun vuela(f: Vista, ms: Int = 650) {
        val i = Vista(cx, cy, zoom, giro)
        val dg = com.rutamall.nucleo.rutas.Rutas.normal(f.g - i.g)
        lista = true
        animate(0f, 1f, animationSpec = tween(ms, easing = FastOutSlowInEasing)) { t, _ ->
            cx = i.x + (f.x - i.x) * t
            cy = i.y + (f.y - i.y) * t
            zoom = exp(ln(i.z) + (ln(f.z) - ln(i.z)) * t)
            giro = i.g + dg * t
        }
    }
}
