package com.rutamall.nucleo.medicion

import com.rutamall.nucleo.datos.EventoDia
import com.rutamall.nucleo.datos.SumaEvento
import java.time.LocalDate
import kotlinx.serialization.Serializable

/** Un total y el del periodo anterior. Nulo: fueron menos del mínimo y no se dice cuántos. */
@Serializable data class Comparado(val tipo: String, val dias: Int, val ahora: Long?, val antes: Long?)

/** Cuentas de los reportes cuando no hay servidor. Con servidor las hace él, con las mismas reglas. */
object Reportes {
    val DEL_LOCAL = listOf(Evento.VIO_LOCAL, Evento.PIDIO_RUTA, Evento.LLEGO, Evento.USO_CODIGO)

    fun delLocal(l: List<EventoDia>, hoy: LocalDate, minimo: Int): List<Comparado> =
        listOf(7, 30).flatMap { dias ->
            DEL_LOCAL.map { e ->
                fun suma(desde: Int, hasta: Int) =
                    l.filter {
                            it.tipo == e.name &&
                                it.dia > hoy.minusDays(desde.toLong()).toString() &&
                                it.dia <= hoy.minusDays(hasta.toLong()).toString()
                        }
                        .sumOf { it.cuantos.toLong() }
                Comparado(
                    e.name,
                    dias,
                    suma(dias, 0).takeIf { it >= minimo },
                    suma(2 * dias, dias).takeIf { it >= minimo },
                )
            }
        }

    /** Lo que se buscó y no está, pero pocas veces, se junta sin decir qué fue. */
    fun sinRaros(l: List<SumaEvento>, minimo: Int): List<SumaEvento> {
        val total = l.groupingBy { Triple(it.mallId, it.tipo, it.clave) }.fold(0L) { a, x -> a + x.cuantos }
        return l.map { x ->
                val raro = x.tipo == Evento.BUSCO_SIN.name && (total[Triple(x.mallId, x.tipo, x.clave)] ?: 0) < minimo
                if (raro) x.copy(clave = "") else x
            }
            .groupBy { it.copy(cuantos = 0) }
            .map { (k, v) -> k.copy(cuantos = v.sumOf { it.cuantos }) }
    }
}
