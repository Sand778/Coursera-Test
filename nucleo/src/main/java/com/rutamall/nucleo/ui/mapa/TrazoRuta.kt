package com.rutamall.nucleo.ui.mapa

import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.rutas.Ruta
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.tema.Tono
import kotlin.math.*

internal fun DrawScope.estrella(s: Offset) {
    drawCircle(Color.White, 7.dp.toPx(), s)
    drawCircle(Tono.Coral, 5.5.dp.toPx(), s)
    drawCircle(Tono.Sol, 2.2.dp.toPx(), s)
}

internal fun DrawScope.dibujaRuta(r: Ruta, piso: Int, cam: Camara, avance: Double, fase: Float, halo: Color) {
    val g = 7.dp.toPx()
    var i = 0
    while (i < r.puntos.size) {
        if (r.puntos[i].piso != piso) {
            i++
            continue
        }
        var j = i
        while (j + 1 < r.puntos.size && r.puntos[j + 1].piso == piso) j++
        if (j > i) {
            val todo = Path()
            val hecho = Path()
            var hayHecho = false
            for (k in i..j) {
                val s = cam.aPantalla(r.puntos[k].x, r.puntos[k].y)
                if (k == i) todo.moveTo(s.x, s.y) else todo.lineTo(s.x, s.y)
            }
            if (avance > r.acumulado[i]) {
                hayHecho = true
                val a = cam.aPantalla(r.puntos[i].x, r.puntos[i].y)
                hecho.moveTo(a.x, a.y)
                for (k in i + 1..j) {
                    if (r.acumulado[k] <= avance) {
                        val s = cam.aPantalla(r.puntos[k].x, r.puntos[k].y)
                        hecho.lineTo(s.x, s.y)
                    } else {
                        val (_, q, _) = r.en(avance)
                        val s = cam.aPantalla(q.x, q.y)
                        hecho.lineTo(s.x, s.y)
                        break
                    }
                }
            }
            drawPath(todo, halo, style = Stroke(g * 1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(todo, Tono.Cobalto, style = Stroke(g, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(
                todo,
                Tono.Sol,
                style =
                    Stroke(
                        g * .42f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(g * .2f, g * 2.4f), -fase * g * 2.6f),
                    ),
            )
            if (hayHecho)
                drawPath(hecho, Color(0xFF9AA7C4), style = Stroke(g, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        i = j + 1
    }
    r.puntos
        .first()
        .takeIf { it.piso == piso }
        ?.let {
            val s = cam.aPantalla(it.x, it.y)
            drawCircle(Color.White, 9.dp.toPx(), s)
            drawCircle(Tono.TurquesaOscuro, 6.dp.toPx(), s)
        }
}
