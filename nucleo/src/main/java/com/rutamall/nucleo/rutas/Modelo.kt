package com.rutamall.nucleo.rutas

import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Punto
import kotlin.math.atan2
import kotlin.math.ceil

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

/** Con qué se cambia de piso. */
enum class Medio {
    ESCALERA_ELECTRICA,
    ELEVADOR,
    ESCALERA_FIJA,
}

/** Un tramo de la ruta, solo con datos. Las frases las arma [Indicaciones], en el idioma del teléfono. */
data class Paso(
    val giro: Giro,
    val metros: Int,
    val piso: Int,
    val desde: Double,
    val hasta: Double,
    val x: Double,
    val y: Double,
    /** Nombre del pasillo por el que se camina. */
    val pasillo: String? = null,
    /** Tienda conocida por la que se pasa. */
    val referencia: String? = null,
    val medio: Medio? = null,
    val pisoNuevo: Int? = null,
    /** Al salir de una tienda no hace falta brújula: se dice hacia qué lado con la tienda a la espalda. */
    val deEspaldas: Boolean = false,
) {
    val cambiaPiso
        get() = medio != null
}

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
