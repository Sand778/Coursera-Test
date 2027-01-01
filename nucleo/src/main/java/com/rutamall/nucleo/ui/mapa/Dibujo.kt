package com.rutamall.nucleo.ui.mapa

import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.ui.comun.*
import kotlin.math.*

internal fun camino(l: List<Float>, p: Path = Path()): Path {
    p.moveTo(l[0], l[1])
    var i = 2
    while (i < l.size) {
        p.lineTo(l[i], l[i + 1])
        i += 2
    }
    p.close()
    return p
}

fun esquinas(p: Piso) = (0 until p.outline.size / 2).map { Offset(p.outline[2 * it], p.outline[2 * it + 1]) }

internal class Forma(
    val local: Local,
    val poly: List<Float>,
    val camino: Path,
    val cx: Double,
    val cy: Double,
    val ancho: Float,
    val area: Float,
    val alterna: Boolean,
)

internal class Dibujo(
    val contorno: Path,
    val suelos: List<Path>,
    val vacios: Path,
    val comidas: List<Path>,
    val formas: List<Forma>,
)

internal fun preparar(m: Mall, p: Piso): Dibujo {
    val suelos =
        p.walk.map { s ->
            Path().apply {
                fillType = PathFillType.EvenOdd
                camino(s.ext, this)
                s.holes.forEach { camino(it, this) }
            }
        }
    fun forma(l: Local, poly: List<Float>, x: Double, y: Double, alt: Boolean): Forma {
        var a = 0f
        val n = poly.size / 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            a += poly[2 * i] * poly[2 * j + 1] - poly[2 * j] * poly[2 * i + 1]
        }
        a = abs(a) / 2
        val xs = poly.filterIndexed { i, _ -> i % 2 == 0 }
        return Forma(l, poly, camino(poly), x, y, xs.max() - xs.min(), a, alt)
    }
    val formas =
        m.locales
            .flatMap { l ->
                (if (l.piso == p.id) listOf(forma(l, l.poly, l.x, l.y, false)) else emptyList()) +
                    l.alt.filter { it.piso == p.id }.map { forma(l, it.poly, it.x, it.y, true) }
            }
            .sortedByDescending { it.area }
    return Dibujo(
        camino(p.outline),
        suelos,
        Path().also { v -> p.blocks.forEach { camino(it, v) } },
        p.areas.map { camino(it.poly) },
        formas,
    )
}

internal fun dentro(l: List<Float>, x: Double, y: Double): Boolean {
    var c = false
    val n = l.size / 2
    var j = n - 1
    for (i in 0 until n) {
        val xi = l[2 * i]
        val yi = l[2 * i + 1]
        val xj = l[2 * j]
        val yj = l[2 * j + 1]
        if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) c = !c
        j = i
    }
    return c
}
