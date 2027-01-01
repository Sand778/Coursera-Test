package com.rutamall.nucleo.rutas

import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Punto
import java.util.PriorityQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

class Rutas(private val mall: Mall) {
    private class Arista(val a: Int, val tipo: Int, val costo: Double, val metros: Double)

    private val n = mall.nodos.size
    private val ady = Array(n) { ArrayList<Arista>(4) }

    init {
        for ((a, b, t) in mall.tramos) {
            val na = mall.nodos[a]
            val nb = mall.nodos[b]
            val d = hypot(na[1] - nb[1], na[2] - nb[2])
            // costo en metros equivalentes: el elevador penaliza la espera; las escaleras fijas, el esfuerzo
            val costo =
                when (t) {
                    0 -> d
                    1 -> 22.0
                    2 -> 48.0
                    else -> 30.0
                }
            ady[a].add(Arista(b, t, costo, if (t == 0) d else 0.0))
            ady[b].add(Arista(a, t, costo, if (t == 0) d else 0.0))
        }
    }

    fun nodoCercano(p: Punto, piso: Int): Int =
        mall.nodos.indices
            .filter { mall.nodos[it][0].toInt() == piso }
            .minBy { hypot(mall.nodos[it][1] - p.x, mall.nodos[it][2] - p.y) }

    fun distancia(p: Punto, piso: Int): Double {
        val k = mall.nodos[nodoCercano(p, piso)]
        return hypot(k[1] - p.x, k[2] - p.y)
    }

    /** Costos desde un lugar a todos los nodos (para ordenar "lo más cercano"). */
    fun costos(desde: Lugar, accesible: Boolean = false): DoubleArray =
        dijkstra(desde.nodos, accesible, emptySet()).first

    private fun dijkstra(ini: List<Int>, accesible: Boolean, meta: Set<Int>): Triple<DoubleArray, IntArray, Int> {
        val dist = DoubleArray(n) { Double.MAX_VALUE }
        val prev = IntArray(n) { -1 }
        val q = PriorityQueue<Pair<Double, Int>>(compareBy { it.first })
        ini.forEach {
            dist[it] = 0.0
            q.add(0.0 to it)
        }
        while (q.isNotEmpty()) {
            val (d, u) = q.poll()!!
            if (d > dist[u]) continue
            if (u in meta) return Triple(dist, prev, u)
            for (e in ady[u]) {
                if (accesible && (e.tipo == 1 || e.tipo == 3)) continue
                val nd = d + e.costo
                if (nd < dist[e.a] - 1e-9) {
                    dist[e.a] = nd
                    prev[e.a] = u
                    q.add(nd to e.a)
                }
            }
        }
        return Triple(dist, prev, -1)
    }

    /** Ruta más corta. `accesible` evita escaleras eléctricas y fijas: solo elevadores. */
    fun calcular(origen: Lugar, destino: Lugar, accesible: Boolean = false): Ruta? {
        val (_, prev, fin) = dijkstra(origen.nodos, accesible, destino.nodos.toSet())
        if (fin < 0) return null
        val cam = ArrayList<Int>()
        var u = fin
        while (u != -1) {
            cam.add(u)
            u = prev[u]
        }
        cam.reverse()
        val pts = cam.map { i ->
            val k = mall.nodos[i]
            PuntoRuta(k[0].toInt(), k[1], k[2], i)
        }
        val acum = DoubleArray(pts.size)
        var espera = 0
        for (i in 1 until pts.size) {
            val tipo = ady[pts[i - 1].nodo].filter { it.a == pts[i].nodo }.minByOrNull { it.costo }!!.tipo
            acum[i] = acum[i - 1] + if (tipo == 0) hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y) else 0.0
            espera +=
                when (tipo) {
                    1 -> 25
                    2 -> 50
                    3 -> 25
                    else -> 0
                }
        }
        val dest =
            destino.localId
                ?.let { mall.porId[it] }
                ?.let { l ->
                    l.alt
                        .firstOrNull { it.nodo == fin }
                        ?.let { a -> destino.copy(punto = Punto(a.x, a.y), piso = a.piso) }
                } ?: destino
        val (pasos, lado) = Instrucciones(mall, pts, acum, ::tipoEntre).armar(origen, dest)
        return Ruta(
            pts,
            acum,
            pasos,
            acum.last().roundToInt(),
            (acum.last() / 1.15).roundToInt() + espera,
            dest,
            origen,
            lado,
        )
    }

    private fun tipoEntre(a: PuntoRuta, b: PuntoRuta) = ady[a.nodo].filter { it.a == b.nodo }.minBy { it.costo }.tipo

    companion object {
        /** Desde aquí, un costo significa que no hay camino. */
        const val SIN_CAMINO = 1e6

        fun normal(a: Double): Double {
            var v = a
            while (v > PI) v -= 2 * PI
            while (v < -PI) v += 2 * PI
            return v
        }

        fun clasifica(d: Double): Giro {
            val g = Math.toDegrees(d)
            return when {
                abs(g) < 28 -> Giro.RECTO
                abs(g) > 155 -> Giro.VUELTA
                g > 55 -> Giro.IZQUIERDA
                g > 0 -> Giro.LEVE_IZQUIERDA
                g < -55 -> Giro.DERECHA
                else -> Giro.LEVE_DERECHA
            }
        }

        fun redondea(m: Int) = if (m < 20) "$m m" else "${(m / 5.0).roundToInt() * 5} m"
    }
}
