package com.rutamall.nucleo.rutas

import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.Mall

data class Parada(val espacio: Espacio, val lugar: Lugar, val desvioMetros: Int)

/** La parada pagada que menos desvía, si queda de camino. Nunca cambia la ruta que pidió la persona. */
fun paradaSugerida(
    mall: Mall,
    rutas: Rutas,
    origen: Lugar,
    destino: Lugar,
    paradas: List<Espacio>,
    limiteMetros: Int,
    accesible: Boolean,
): Parada? {
    val candidatas = paradas.mapNotNull { e ->
        mall.porId[e.localId]?.takeIf { it.id != destino.localId && it.id != origen.localId }?.let { e to Lugar.de(it) }
    }
    if (candidatas.isEmpty()) return null
    val ida = rutas.costos(origen, accesible)
    val vuelta = rutas.costos(destino, accesible)
    val directo = destino.nodos.minOf { ida[it] }
    return candidatas
        .map { (e, l) -> Parada(e, l, (l.nodos.minOf { ida[it] + vuelta[it] } - directo).coerceAtLeast(0.0).toInt()) }
        .filter { it.desvioMetros <= limiteMetros }
        .minByOrNull { it.desvioMetros }
}
