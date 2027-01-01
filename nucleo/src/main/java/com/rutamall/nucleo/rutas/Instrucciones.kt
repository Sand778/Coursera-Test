package com.rutamall.nucleo.rutas

import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.rutas.Rutas.Companion.clasifica
import com.rutamall.nucleo.rutas.Rutas.Companion.normal
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Convierte los puntos de una ruta en pocos pasos claros: une curvas del mismo pasillo y giros muy seguidos. */
internal class Instrucciones(
    private val mall: Mall,
    private val p: List<PuntoRuta>,
    private val ac: DoubleArray,
    private val tipo: (PuntoRuta, PuntoRuta) -> Int,
) {
    private data class Tramo(val giro: Giro, val ini: Int, val fin: Int, val deEspaldas: Boolean = false)

    private val salida = ArrayList<Paso>()
    private val tramos = ArrayList<Tramo>()
    private val usadas = HashSet<String>()

    private fun rumbo(i: Int, j: Int) = atan2(p[j].y - p[i].y, p[j].x - p[i].x)

    /** Devuelve los pasos y de qué lado queda el destino al llegar. */
    fun armar(origen: Lugar, destino: Lugar): Pair<List<Paso>, Giro?> {
        usadas += destino.nombre
        usadas += origen.nombre
        var ini = 0
        var primero = true
        var giro = Giro.SALIDA
        var deEspaldas = false
        ladoAlSalir(origen)?.let {
            giro = it
            deEspaldas = true
        }
        fun cerrar(fin: Int) {
            val m = (ac[fin] - ac[ini]).roundToInt()
            if (m >= 2 || primero) {
                tramos += Tramo(giro, ini, fin, deEspaldas)
                primero = false
            }
            deEspaldas = false
            ini = fin
        }
        var i = 0
        while (i < p.size - 1) {
            if (p[i + 1].piso != p[i].piso) {
                if (i > ini || primero && ac[i] > 0) cerrar(i)
                vaciar()
                i = cambioDePiso(i)
                primero = false
                ini = i
                giro = Giro.RECTO
                deEspaldas = false
                continue
            }
            // ¿hay giro en el nodo i+1? Se mide el rumbo con ~6 m de tolerancia para no anunciar curvas pequeñas
            if (i + 2 < p.size && p[i + 2].piso == p[i + 1].piso) {
                val d = normal(rumbo(i + 1, adelante(i + 1)) - rumbo(atras(i + 1), i + 1))
                val g = clasifica(d)
                if (g != Giro.RECTO && ac[i + 1] - ac[ini] >= 4.0) {
                    cerrar(i + 1)
                    giro = g
                }
            }
            i++
        }
        if (ini < p.size - 1 || primero) cerrar(p.size - 1)
        vaciar()
        val u = p.last()
        salida += Paso(Giro.LLEGADA, 0, u.piso, ac.last(), ac.last(), u.x, u.y)
        return salida to ladoAlLlegar(destino)
    }

    private fun ladoAlSalir(origen: Lugar): Giro? {
        val q = origen.punto ?: return null
        if (origen.localId == null || p.size < 2 || p[1].piso != p[0].piso) return null
        if (hypot(p[0].x - q.x, p[0].y - q.y) <= 1.5) return null
        val v = normal(rumbo(0, adelante(0)) - atan2(p[0].y - q.y, p[0].x - q.x))
        return if (abs(v) !in .6..2.6) null else if (v > 0) Giro.IZQUIERDA else Giro.DERECHA
    }

    private fun ladoAlLlegar(destino: Lugar): Giro? {
        val q = destino.punto ?: return null
        val u = p.last()
        val k = (p.size - 2 downTo 0).firstOrNull { p[it].piso == u.piso && hypot(u.x - p[it].x, u.y - p[it].y) >= 1.0 }
        if (k == null || hypot(q.y - u.y, q.x - u.x) <= 2) return null
        val v = normal(atan2(q.y - u.y, q.x - u.x) - atan2(u.y - p[k].y, u.x - p[k].x))
        return if (abs(v) !in .45..2.7) null else if (v > 0) Giro.IZQUIERDA else Giro.DERECHA
    }

    /** Anota la escalera o el elevador que empieza en `i` y devuelve dónde termina. */
    private fun cambioDePiso(i: Int): Int {
        val t = tipo(p[i], p[i + 1])
        var j = i + 1
        while (j < p.size - 1 && p[j + 1].piso != p[j].piso && tipo(p[j], p[j + 1]) == t) j++
        val medio =
            when (t) {
                2 -> Medio.ELEVADOR
                3 -> Medio.ESCALERA_FIJA
                else -> Medio.ESCALERA_ELECTRICA
            }
        val giro =
            if (medio == Medio.ELEVADOR) Giro.ELEVADOR
            else if (p[j].piso > p[i].piso) Giro.ESCALERA_SUBE else Giro.ESCALERA_BAJA
        salida += Paso(giro, 0, p[i].piso, ac[i], ac[j], p[i].x, p[i].y, medio = medio, pisoNuevo = p[j].piso)
        return j
    }

    private fun emitir(t: Tramo) {
        val m = (ac[t.fin] - ac[t.ini]).roundToInt()
        val a = p[t.ini]
        val ref = referencia(ac[t.ini], ac[t.fin], a.piso)?.also { usadas += it }
        val pasillo = if (m >= 2) pasilloEn(t.ini, t.fin) else null
        salida += Paso(t.giro, m, a.piso, ac[t.ini], ac[t.fin], a.x, a.y, pasillo, ref, deEspaldas = t.deEspaldas)
    }

    /** Une las curvas de un mismo pasillo y los giros separados por pocos metros: menos avisos y más claros. */
    private fun vaciar() {
        var k = 1
        while (k < tramos.size) {
            val a = tramos[k - 1]
            val t = tramos[k]
            val leve = t.giro == Giro.LEVE_DERECHA || t.giro == Giro.LEVE_IZQUIERDA || t.giro == Giro.RECTO
            if (leve && pasilloEn(t.ini, t.fin).let { it != null && it == pasilloEn(a.fin - 1, a.fin) }) {
                tramos[k - 1] = a.copy(fin = t.fin)
                tramos.removeAt(k)
                continue
            }
            if (k + 1 < tramos.size && ac[t.fin] - ac[t.ini] < 8) {
                val s = tramos.removeAt(k + 1)
                val g = clasifica(normal(rumbo(s.ini, adelante(s.ini)) - rumbo(atras(t.ini), t.ini)))
                if (g == Giro.RECTO) {
                    tramos[k - 1] = a.copy(fin = s.fin)
                    tramos.removeAt(k)
                } else tramos[k] = Tramo(g, t.ini, s.fin)
                continue
            }
            k++
        }
        tramos.forEach { emitir(it) }
        tramos.clear()
    }

    private fun atras(i: Int): Int {
        var k = i - 1
        while (k > 0 && ac[i] - ac[k] < 6 && p[k - 1].piso == p[i].piso) k--
        return k
    }

    private fun adelante(i: Int): Int {
        var k = i + 1
        while (k < p.size - 1 && ac[k] - ac[i] < 6 && p[k + 1].piso == p[i].piso) k++
        return k
    }

    private fun pasilloEn(a: Int, b: Int): String? {
        if (a >= b) return null
        val lineas = mall.pisos.firstOrNull { it.id == p[a].piso }?.lines ?: return null
        val largo = LinkedHashMap<String, Double>()
        for (k in a until b) {
            val mx = (p[k].x + p[k + 1].x) / 2
            val my = (p[k].y + p[k + 1].y) / 2
            val l = lineas.minByOrNull { aLinea(it.pts, mx, my) } ?: return null
            if (aLinea(l.pts, mx, my) <= 4)
                largo[l.name] = (largo[l.name] ?: 0.0) + hypot(p[k + 1].x - p[k].x, p[k + 1].y - p[k].y)
        }
        return largo.maxByOrNull { it.value }?.key
    }

    private fun aLinea(l: List<Double>, x: Double, y: Double): Double {
        var m = Double.MAX_VALUE
        for (i in 0 until l.size / 2 - 1) {
            val ax = l[2 * i]
            val ay = l[2 * i + 1]
            val dx = l[2 * i + 2] - ax
            val dy = l[2 * i + 3] - ay
            val t = (((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy + 1e-9)).coerceIn(0.0, 1.0)
            m = minOf(m, hypot(ax + t * dx - x, ay + t * dy - y))
        }
        return m
    }

    /** La tienda más grande que se ve a mitad del tramo, para dar confianza. Solo locales con posición fiable. */
    private fun referencia(desde: Double, hasta: Double, piso: Int): String? {
        if (hasta - desde < 25) return null
        val nodos = p.indices.filter { ac[it] in (desde + 6)..(hasta - 3) && p[it].piso == piso }.map { p[it] }
        if (nodos.isEmpty()) return null
        return mall.locales
            .asSequence()
            .filter { it.conf >= 2 && !it.kiosk && it.name !in usadas }
            .mapNotNull { l ->
                val (x, y, nodo) =
                    if (l.piso == piso) Triple(l.x, l.y, l.nodo)
                    else
                        l.alt.firstOrNull { it.piso == piso }?.let { Triple(it.x, it.y, it.nodo) }
                            ?: return@mapNotNull null
                if (nodos.none { it.nodo == nodo || hypot(it.x - x, it.y - y) < 22 }) null else l to area(l.poly)
            }
            .maxByOrNull { it.second }
            ?.first
            ?.name
    }

    private fun area(l: List<Float>): Double {
        var s = 0.0
        val m = l.size / 2
        for (i in 0 until m) {
            val j = (i + 1) % m
            s += l[2 * i] * l[2 * j + 1] - l[2 * j] * l[2 * i + 1]
        }
        return abs(s) / 2
    }
}
