package com.rutamall.nucleo.datos

import kotlin.math.hypot

/**
 * Une puntos nuevos al pasillo más cercano, partiendo el tramo donde toca. El mismo cálculo está en
 * `tools/correcciones.py`: la app debe mostrar lo mismo antes y después de publicar.
 */
class Injerto(m: Mall) {
    val nodos = m.nodos.toMutableList()
    val tramos = m.tramos.toMutableList()

    private class Cerca(val d: Double, val i: Int, val x: Double, val y: Double)

    fun une(p: Punto, piso: Int): Int? {
        val c =
            tramos.indices
                .filter {
                    tramos[it][2] == PASILLO && nodos[tramos[it][0]].piso == piso && nodos[tramos[it][1]].piso == piso
                }
                .map { proyecta(p, it) }
                .minByOrNull { it.d } ?: return null
        val (a, b) = tramos[c.i]
        listOf(a, b)
            .firstOrNull { hypot(nodos[it][1] - c.x, nodos[it][2] - c.y) < JUNTA }
            ?.let {
                return it
            }
        nodos += listOf(piso.toDouble(), c.x, c.y)
        val n = nodos.lastIndex
        tramos[c.i] = listOf(a, n, PASILLO)
        tramos += listOf(n, b, PASILLO)
        return n
    }

    private fun proyecta(p: Punto, i: Int): Cerca {
        val a = nodos[tramos[i][0]]
        val b = nodos[tramos[i][1]]
        val dx = b[1] - a[1]
        val dy = b[2] - a[2]
        val largo2 = dx * dx + dy * dy
        val k = if (largo2 == 0.0) 0.0 else (((p.x - a[1]) * dx + (p.y - a[2]) * dy) / largo2).coerceIn(0.0, 1.0)
        val x = a[1] + k * dx
        val y = a[2] + k * dy
        return Cerca(hypot(x - p.x, y - p.y), i, x, y)
    }

    /** Una escalera o un elevador se lleva su conexión con el otro piso. */
    fun muda(viejo: Int, nuevo: Int, tipos: Set<Int>) {
        for (i in tramos.indices) {
            val (a, b, t) = tramos[i]
            if (t in tipos) tramos[i] = listOf(if (a == viejo) nuevo else a, if (b == viejo) nuevo else b, t)
        }
    }

    private val List<Double>.piso
        get() = this[0].toInt()

    private companion object {
        const val PASILLO = 0
        /** A menos de esto de un cruce no se crea otro. */
        const val JUNTA = 1.2
    }
}

/** El mall con las posiciones que corrigió la gente o los dueños. */
fun Mall.conCorrecciones(l: List<Correccion>): Mall {
    if (l.isEmpty()) return this
    val m = l.associateBy { it.localId }
    val inj = Injerto(this)
    val nuevos = locales.map { s ->
        val k = m[s.id]?.takeIf { co -> pisos.any { it.id == co.piso } } ?: return@map s
        s.movido(this, inj, k.piso, Punto(k.x, k.y))
    }
    return copy(locales = nuevos, nodos = inj.nodos, tramos = inj.tramos)
}

/** Lo pone en su sitio, unido al pasillo más cercano. Si casi no se movió, conserva su forma y su entrada. */
fun Local.movido(m: Mall, inj: Injerto, nuevoPiso: Int, p: Punto): Local {
    val lejos = nuevoPiso != piso || hypot(p.x - x, p.y - y) >= 3
    val (la, lo) = m.aGps(p)
    val s = copy(piso = nuevoPiso, x = p.x, y = p.y, lat = la, lon = lo, conf = 4)
    return if (!lejos) s else s.copy(nodo = inj.une(p, nuevoPiso) ?: nodo, poly = cuadro(p), alt = emptyList())
}

private fun cuadro(p: Punto, r: Double = 3.0) =
    listOf(p.x - r, p.y - r, p.x + r, p.y - r, p.x + r, p.y + r, p.x - r, p.y + r).map { it.toFloat() }
