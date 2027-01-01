package com.rutamall.creador.datos

import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.lugar
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.Rutas

/** Un tramo del recorrido: los locales de un pasillo, en el orden en que se pasa por ellos. */
data class Pasillo(val piso: Int, val nombre: String, val locales: List<Local>)

/**
 * Ordena los locales para revisarlos caminando: piso por piso, desde una entrada, siempre al más cercano que falta. Los
 * de un mismo pasillo quedan seguidos.
 */
fun recorrido(m: Mall): List<Pasillo> {
    val rutas = Rutas(m)
    return m.pisos.flatMap { f ->
        val falta = m.locales.filter { it.piso == f.id }.toMutableList()
        val inicio =
            m.servicios
                .filter { it.piso == f.id }
                .let { s ->
                    s.firstOrNull { it.kind == "exit" } ?: s.firstOrNull { it.kind in SUBEN } ?: s.firstOrNull()
                }
        var aqui: Lugar = inicio?.lugar() ?: falta.firstOrNull()?.let { Lugar.de(it) } ?: return@flatMap emptyList()
        val orden = ArrayList<Pair<String, Local>>()
        var pasillo = ""
        while (falta.isNotEmpty()) {
            val costos = rutas.costos(aqui)
            // cambiar de pasillo cuesta un poco más: así no se salta de uno a otro en los cruces
            val sigue = falta.minBy { costos[it.nodo] + if (m.pasillo(it) == pasillo) 0.0 else CAMBIO }
            falta -= sigue
            pasillo = m.pasillo(sigue)
            orden += pasillo to sigue
            aqui = Lugar.de(sigue).copy(nodos = listOf(sigue.nodo))
        }
        val grupos = ArrayList<Pasillo>()
        orden.forEach { (p, l) ->
            val u = grupos.lastOrNull()
            if (u != null && u.nombre == p) grupos[grupos.lastIndex] = u.copy(locales = u.locales + l)
            else grupos += Pasillo(f.id, p, listOf(l))
        }
        grupos
    }
}

/** El nombre del pasillo más cercano, si el mall les puso nombre. */
private fun Mall.pasillo(l: Local): String {
    if (l.zone.isNotEmpty()) return l.zone
    val p = Punto(l.x, l.y)
    return piso(l.piso)
        .lines
        .filter { it.name.isNotEmpty() && it.pts.size >= 4 }
        .map { k ->
            k.name to
                (0 until k.pts.size / 2 - 1).minOf {
                    alTramo(p, k.pts[2 * it], k.pts[2 * it + 1], k.pts[2 * it + 2], k.pts[2 * it + 3])
                }
        }
        .minByOrNull { it.second }
        ?.first
        .orEmpty()
}

private val SUBEN = setOf("escalator", "elevator", "stairs")
private const val CAMBIO = 30.0
