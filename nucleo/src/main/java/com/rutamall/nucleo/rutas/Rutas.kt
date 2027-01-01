package com.rutamall.nucleo.rutas

import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Punto
import java.util.PriorityQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Un extremo de la ruta. Una tienda ancla puede tener entrada en varios pisos: por eso `nodos` es una lista. */
data class Lugar(
    val nombre: String,
    val nodos: List<Int>,
    val punto: Punto?,
    val piso: Int,
    val localId: String? = null,
) {
    companion object {
        fun de(l: Local) = Lugar(l.name, listOf(l.nodo) + l.alt.map { it.nodo }, Punto(l.x, l.y), l.piso, l.id)
    }
}

enum class Giro {
    SALIDA,
    RECTO,
    IZQUIERDA,
    DERECHA,
    LEVE_IZQUIERDA,
    LEVE_DERECHA,
    VUELTA,
    ESCALERA_SUBE,
    ESCALERA_BAJA,
    ELEVADOR,
    LLEGADA,
}

data class Paso(
    val giro: Giro,
    val texto: String,
    val detalle: String,
    val metros: Int,
    val piso: Int,
    val desde: Double,
    val hasta: Double,
    val x: Double,
    val y: Double,
)

data class PuntoRuta(val piso: Int, val x: Double, val y: Double, val nodo: Int)

data class Ruta(
    val puntos: List<PuntoRuta>,
    val acumulado: DoubleArray,
    val pasos: List<Paso>,
    val metros: Int,
    val segundos: Int,
    val destino: Lugar,
    val origen: Lugar,
    val lado: Giro?,
) {
    val largo
        get() = acumulado.last()

    val minutos
        get() = ceil(segundos / 60.0).toInt().coerceAtLeast(1)

    /** Posición a `s` metros del inicio y rumbo en radianes. */
    fun en(s: Double): Triple<Int, Punto, Double> {
        val t = s.coerceIn(0.0, largo)
        var i = acumulado.indexOfFirst { it > t }.let { if (it <= 0) puntos.size - 1 else it }
        while (i > 1 && puntos[i].piso != puntos[i - 1].piso) i--
        val a = puntos[(i - 1).coerceAtLeast(0)]
        val b = puntos[i]
        val seg = acumulado[i] - acumulado[(i - 1).coerceAtLeast(0)]
        val f = if (seg <= 0) 0.0 else ((t - acumulado[i - 1]) / seg).coerceIn(0.0, 1.0)
        return Triple(
            if (f < 1 || a.piso == b.piso) a.piso else b.piso,
            Punto(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f),
            atan2(b.y - a.y, b.x - a.x),
        )
    }

    override fun equals(other: Any?) = this === other

    override fun hashCode() = System.identityHashCode(this)
}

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
        val (pasos, lado) = instrucciones(pts, acum, origen, dest)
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

    private fun instrucciones(
        p: List<PuntoRuta>,
        ac: DoubleArray,
        origen: Lugar,
        destino: Lugar,
    ): Pair<List<Paso>, Giro?> {
        val out = ArrayList<Paso>()
        var ini = 0
        var primero = true
        fun rumbo(i: Int, j: Int) = atan2(p[j].y - p[i].y, p[j].x - p[i].x)
        fun ref(desde: Double, hasta: Double, piso: Int, evita: Set<String>): String? =
            referencia(p, ac, desde, hasta, piso, evita)
        val usadas =
            HashSet<String>().apply {
                add(destino.nombre)
                add(origen.nombre)
            }
        var i = 0
        var giroPend = Giro.SALIDA
        var textoPend = ""
        val tramos = ArrayList<Tramo>()
        // al salir de una tienda no hace falta brújula: basta decir hacia qué lado
        if (origen.localId != null && p.size > 1 && p[1].piso == p[0].piso)
            origen.punto?.let { q ->
                if (hypot(p[0].x - q.x, p[0].y - q.y) > 1.5) {
                    val v = normal(rumbo(0, adelante(p, ac, 0)) - atan2(p[0].y - q.y, p[0].x - q.x))
                    if (abs(v) in .6..2.6) {
                        giroPend = if (v > 0) Giro.IZQUIERDA else Giro.DERECHA
                        textoPend =
                            "Con ${origen.nombre} a tu espalda, ve a la ${if (v > 0) "izquierda" else "derecha"}"
                    }
                }
            }
        fun cerrar(fin: Int) {
            val m = (ac[fin] - ac[ini]).roundToInt()
            if (
                m < 2 &&
                    !primero &&
                    giroPend != Giro.ESCALERA_SUBE &&
                    giroPend != Giro.ESCALERA_BAJA &&
                    giroPend != Giro.ELEVADOR
            ) {
                ini = fin
                return
            }
            tramos += Tramo(giroPend, textoPend, ini, fin)
            ini = fin
            primero = false
        }
        fun emitir(t: Tramo) {
            val ini = t.ini
            val fin = t.fin
            val giroPend = t.giro
            val textoPend = t.texto
            val m = (ac[fin] - ac[ini]).roundToInt()
            val pasillo = pasilloEn(p, ini, fin)
            val r = ref(ac[ini], ac[fin], p[ini].piso, usadas)?.also { usadas.add(it) }
            val camina = if (m >= 2) "camina ${redondea(m)}" + (pasillo?.let { " por $it" } ?: "") else ""
            val texto =
                when (giroPend) {
                    Giro.SALIDA ->
                        if (camina.isEmpty()) "Ya estás muy cerca"
                        else if (origen.nombre.startsWith("Entrada")) "Entra y $camina" else "Sigue recto y $camina"
                    Giro.RECTO -> "Sigue recto" + if (camina.isEmpty()) "" else " y $camina"
                    else -> textoPend + if (camina.isEmpty()) "" else " y $camina"
                }
            out +=
                Paso(
                    giroPend,
                    texto,
                    r?.let { "Pasarás por $it" } ?: "",
                    m,
                    p[ini].piso,
                    ac[ini],
                    ac[fin],
                    p[ini].x,
                    p[ini].y,
                )
        }
        /** Une las curvas de un mismo pasillo y los giros separados por pocos metros: menos avisos y más claros. */
        fun vaciar() {
            var k = 1
            while (k < tramos.size) {
                val a = tramos[k - 1]
                val t = tramos[k]
                val leve = t.giro == Giro.LEVE_DERECHA || t.giro == Giro.LEVE_IZQUIERDA || t.giro == Giro.RECTO
                if (leve && pasilloEn(p, t.ini, t.fin).let { it != null && it == pasilloEn(p, a.fin - 1, a.fin) }) {
                    tramos[k - 1] = a.copy(fin = t.fin)
                    tramos.removeAt(k)
                    continue
                }
                if (k + 1 < tramos.size && ac[t.fin] - ac[t.ini] < 8) {
                    val s = tramos[k + 1]
                    val g = clasifica(normal(rumbo(s.ini, adelante(p, ac, s.ini)) - rumbo(atras(p, ac, t.ini), t.ini)))
                    tramos.removeAt(k + 1)
                    if (g == Giro.RECTO) {
                        tramos[k - 1] = a.copy(fin = s.fin)
                        tramos.removeAt(k)
                    } else tramos[k] = Tramo(g, frase(g), t.ini, s.fin)
                    continue
                }
                k++
            }
            tramos.forEach { emitir(it) }
            tramos.clear()
        }
        while (i < p.size - 1) {
            if (p[i + 1].piso != p[i].piso) {
                if (i > ini || primero && ac[i] > 0) cerrar(i)
                vaciar()
                var j = i + 1
                while (j < p.size - 1 && p[j + 1].piso != p[j].piso && tipo(p[j], p[j + 1]) == tipo(p[i], p[i + 1])) j++
                val t = tipo(p[i], p[i + 1])
                val sube = nivel(p[j].piso) > nivel(p[i].piso)
                val nombre = mall.nombrePiso(p[j].piso)
                val (g, tx) =
                    when (t) {
                        2 -> Giro.ELEVADOR to "Toma el elevador hasta $nombre"
                        3 ->
                            (if (sube) Giro.ESCALERA_SUBE else Giro.ESCALERA_BAJA) to
                                (if (sube) "Sube" else "Baja") + " las escaleras a $nombre"
                        else ->
                            (if (sube) Giro.ESCALERA_SUBE else Giro.ESCALERA_BAJA) to
                                (if (sube) "Sube" else "Baja") + " las escaleras eléctricas a $nombre"
                    }
                out += Paso(g, tx, "Confirma cuando estés en ${nombre}", 0, p[i].piso, ac[i], ac[j], p[i].x, p[i].y)
                primero = false
                ini = j
                i = j
                giroPend = Giro.RECTO
                textoPend = ""
                continue
            }
            // ¿hay giro en el nodo i+1? Se mide el rumbo con ~6 m de tolerancia para no anunciar curvas pequeñas
            if (i + 2 < p.size && p[i + 2].piso == p[i + 1].piso) {
                val a = atras(p, ac, i + 1)
                val b = adelante(p, ac, i + 1)
                val d = normal(rumbo(i + 1, b) - rumbo(a, i + 1))
                val g = clasifica(d)
                if (g != Giro.RECTO && ac[i + 1] - ac[ini] >= 4.0) {
                    cerrar(i + 1)
                    giroPend = g
                    textoPend = frase(g)
                }
            }
            i++
        }
        if (ini < p.size - 1) cerrar(p.size - 1) else if (primero) cerrar(p.size - 1)
        vaciar()
        var lado: Giro? = null
        destino.punto?.let { q ->
            var k = p.size - 2
            while (k >= 0 && (p[k].piso != p.last().piso || hypot(p.last().x - p[k].x, p.last().y - p[k].y) < 1.0)) k--
            if (k >= 0) {
                val h = atan2(p.last().y - p[k].y, p.last().x - p[k].x)
                val v = normal(atan2(q.y - p.last().y, q.x - p.last().x) - h)
                if (hypot(q.y - p.last().y, q.x - p.last().x) > 2 && abs(v) in 0.45..2.7)
                    lado = if (v > 0) Giro.IZQUIERDA else Giro.DERECHA
            }
        }
        val donde =
            when (lado) {
                Giro.IZQUIERDA -> " a tu izquierda"
                Giro.DERECHA -> " a tu derecha"
                else -> ""
            }
        out +=
            Paso(
                Giro.LLEGADA,
                "Llegaste: ${destino.nombre}$donde",
                mall.nombrePiso(p.last().piso),
                0,
                p.last().piso,
                ac.last(),
                ac.last(),
                p.last().x,
                p.last().y,
            )
        return out to lado
    }

    private data class Tramo(val giro: Giro, val texto: String, val ini: Int, val fin: Int)

    private fun frase(g: Giro) =
        when (g) {
            Giro.DERECHA -> "Gira a la derecha"
            Giro.IZQUIERDA -> "Gira a la izquierda"
            Giro.LEVE_DERECHA -> "Mantente a la derecha"
            Giro.LEVE_IZQUIERDA -> "Mantente a la izquierda"
            Giro.RECTO -> ""
            else -> "Da la vuelta"
        }

    private fun tipo(a: PuntoRuta, b: PuntoRuta) = ady[a.nodo].filter { it.a == b.nodo }.minBy { it.costo }.tipo

    private fun nivel(piso: Int) =
        mall.pisos.indexOfFirst { it.id == piso }.let { i -> if (i < 0) piso else mall.pisos[i].id }

    private fun atras(p: List<PuntoRuta>, ac: DoubleArray, i: Int): Int {
        var k = i - 1
        while (k > 0 && ac[i] - ac[k] < 6 && p[k - 1].piso == p[i].piso) k--
        return k
    }

    private fun adelante(p: List<PuntoRuta>, ac: DoubleArray, i: Int): Int {
        var k = i + 1
        while (k < p.size - 1 && ac[k] - ac[i] < 6 && p[k + 1].piso == p[i].piso) k++
        return k
    }

    private fun pasilloEn(p: List<PuntoRuta>, a: Int, b: Int): String? {
        if (a >= b) return null
        val lineas = mall.pisos.firstOrNull { it.id == p[a].piso }?.lines ?: return null
        val largo = HashMap<String, Double>()
        for (k in a until b) {
            val mx = (p[k].x + p[k + 1].x) / 2
            val my = (p[k].y + p[k + 1].y) / 2
            val l = lineas.minByOrNull { d2(it.pts, mx, my) } ?: return null
            if (d2(l.pts, mx, my) <= 4)
                largo[l.name] = (largo[l.name] ?: 0.0) + hypot(p[k + 1].x - p[k].x, p[k + 1].y - p[k].y)
        }
        val n = largo.maxByOrNull { it.value }?.key ?: return null
        return when {
            n.startsWith("Pasillo") -> "el $n"
            n.startsWith("Ala") || n.startsWith("Plaza") || n.startsWith("Entrada") || n.startsWith("Salida") ->
                "la $n".replace("la Ala", "el Ala")
            n.startsWith("Terrazas") -> "las terrazas"
            else -> "el $n"
        }
    }

    private fun d2(l: List<Double>, x: Double, y: Double): Double {
        var m = Double.MAX_VALUE
        for (i in 0 until l.size / 2 - 1) {
            val ax = l[2 * i]
            val ay = l[2 * i + 1]
            val bx = l[2 * i + 2]
            val by = l[2 * i + 3]
            val dx = bx - ax
            val dy = by - ay
            val t = (((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy + 1e-9)).coerceIn(0.0, 1.0)
            m = minOf(m, hypot(ax + t * dx - x, ay + t * dy - y))
        }
        return m
    }

    /**
     * Tienda conocida que se ve a mitad del tramo, para dar confianza: "Pasarás por Conway". Solo locales con posición
     * fiable.
     */
    private fun referencia(
        p: List<PuntoRuta>,
        ac: DoubleArray,
        desde: Double,
        hasta: Double,
        piso: Int,
        evita: Set<String>,
    ): String? {
        if (hasta - desde < 25) return null
        val nodos = p.indices.filter { ac[it] in (desde + 6)..(hasta - 3) && p[it].piso == piso }.map { p[it] }
        if (nodos.isEmpty()) return null
        return mall.locales
            .asSequence()
            .filter { it.conf >= 2 && !it.kiosk && it.name !in evita }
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

    private fun area(p: List<Float>): Double {
        var s = 0.0
        val m = p.size / 2
        for (i in 0 until m) {
            val j = (i + 1) % m
            s += p[2 * i] * p[2 * j + 1] - p[2 * j] * p[2 * i + 1]
        }
        return abs(s) / 2
    }

    companion object {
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
