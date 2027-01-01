package com.rutamall.creador.laboratorio

import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.lugar
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.Ruta
import com.rutamall.nucleo.rutas.Rutas
import kotlin.math.abs
import kotlin.math.hypot

/** Un local con un problema para llegar. `grave`: no hay camino. */
data class Hallazgo(val local: Local, val problema: String, val grave: Boolean)

/** Recorre todos los locales y busca los que no se alcanzan o tienen una ruta rara. */
fun revisaRutas(m: Mall): List<Hallazgo> {
    val rutas = Rutas(m)
    val entradas = m.servicios.filter { it.kind == "exit" }.map { it.lugar() }
    val desde = entradas.ifEmpty { m.locales.take(1).map { Lugar.de(it) } }
    return m.locales.mapNotNull { l ->
        val a = Lugar.de(l)
        val mejor = desde.mapNotNull { rutas.calcular(it, a) }.minByOrNull { it.largo }
        val nodo = m.nodos[l.nodo]
        val lejos = hypot(nodo[1] - l.x, nodo[2] - l.y)
        when {
            mejor == null -> Hallazgo(l, "No hay camino desde ninguna entrada.", true)
            desde.all { rutas.calcular(it, a, accesible = true) == null } ->
                Hallazgo(l, "No se llega sin usar escaleras.", true)
            nodo[0].toInt() != l.piso -> Hallazgo(l, "El camino termina en otro piso.", true)
            lejos > LEJOS -> Hallazgo(l, "El camino termina a ${lejos.toInt()} m del local.", false)
            else -> rara(mejor)?.let { Hallazgo(l, it, false) }
        }
    }
}

private fun rara(r: Ruta): String? {
    val pisos = r.puntos.map { it.piso }.zipWithNext().count { (a, b) -> a != b }
    val debidos = abs(r.puntos.first().piso - r.puntos.last().piso)
    if (pisos > debidos) return "La ruta cambia de piso $pisos veces y bastan $debidos."
    val recto = hypot(r.puntos.first().x - r.puntos.last().x, r.puntos.first().y - r.puntos.last().y)
    if (debidos == 0 && r.largo > recto * RODEO + MARGEN)
        return "Da mucha vuelta: ${r.metros} m para ${recto.toInt()} m en línea recta."
    return null
}

private const val LEJOS = 40.0
private const val RODEO = 3.0
private const val MARGEN = 60.0
