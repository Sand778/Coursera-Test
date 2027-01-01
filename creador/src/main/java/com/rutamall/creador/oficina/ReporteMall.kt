package com.rutamall.creador.oficina

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.key
import com.rutamall.creador.datos.hojaCsv
import com.rutamall.creador.pantallas.comercial.titulo
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.SumaEvento
import com.rutamall.nucleo.medicion.Evento

/**
 * Qué se hizo en un mall durante un periodo, en totales. Las cifras por debajo del mínimo no se dicen: con pocas
 * visitas se podría adivinar de quién son.
 */
class ReporteMall(l: List<SumaEvento>, private val mall: Mall, val minimo: Int) {
    private val mios = l.filter { it.mallId == mall.id }

    /** `filas` de mayor a menor, y cuántas quedaron fuera por pequeñas. */
    class Lista(val filas: List<Pair<String, Long>>, val pequenas: Int)

    private fun suma(e: Evento, de: (SumaEvento) -> String): Lista {
        val todo =
            mios.filter { it.tipo == e.name }.groupingBy(de).fold(0L) { a, x -> a + x.cuantos }.filterKeys { it != "" }
        val (grandes, pequenas) = todo.entries.partition { it.value >= minimo }
        return Lista(grandes.sortedByDescending { it.value }.map { it.key to it.value }, pequenas.size)
    }

    private fun local(x: SumaEvento) = mall.porId[x.localId]?.name.orEmpty()

    private fun total(e: Evento) = mios.filter { it.tipo == e.name }.sumOf { it.cuantos }.takeIf { it >= minimo }

    val vistas = total(Evento.VIO_LOCAL)
    val rutasPedidas = total(Evento.PIDIO_RUTA)
    val llegadas = total(Evento.LLEGO)
    val buscados = suma(Evento.BUSCO, ::local)
    val visitados = suma(Evento.PIDIO_RUTA, ::local)
    val categorias = suma(Evento.BUSCO_CATEGORIA) { nombreCategoria(it.clave) }
    val sinEncontrar = suma(Evento.BUSCO_SIN) { it.clave }

    /** Uso de la app en cada hora del día. Nulo: menos del mínimo. */
    val horas: List<Long?> =
        List(24) { h ->
            mios
                .filter { it.tipo == Evento.HORA.name && it.clave.toIntOrNull() == h }
                .sumOf { it.cuantos }
                .takeIf {
                    it >= minimo
                }
        }
    val vacio = mios.isEmpty()

    fun csv(periodo: String): String {
        val bloques =
            listOf(
                "Locales más buscados" to buscados,
                "Rutas más pedidas" to visitados,
                "Categorías más vistas" to categorias,
                "Lo que no encuentran" to sinEncontrar,
            )
        return hojaCsv(
            listOf(
                listOf("Reporte de ${mall.name}", periodo),
                listOf("Solo totales. Lo que pasó menos de $minimo veces no se detalla."),
                listOf("Fichas vistas", vistas ?: "Menos de $minimo"),
                listOf("Rutas pedidas", rutasPedidas ?: "Menos de $minimo"),
                listOf("Llegadas", llegadas ?: "Menos de $minimo"),
            ) +
                bloques.flatMap { (n, b) -> listOf(emptyList(), listOf(n, "Veces")) + b.filas.map { it.toList() } } +
                listOf(emptyList(), listOf("Hora", "Uso")) +
                horas.mapIndexed { h, n -> listOf("%02d:00".format(h), n ?: "Menos de $minimo") }
        )
    }
}

internal fun nombreCategoria(clave: String) = Categoria.entries.firstOrNull { it.name == clave }?.titulo ?: clave

/** Un renglón del estudio. Nulo: menos del mínimo. */
data class FilaEstudio(val mes: String, val mall: String, val categoria: String, val cifras: List<Long?>)

/** Totales por categoría, mall y mes. No nombra locales ni, mucho menos, personas. */
object Estudio {
    val columnas =
        listOf(
            "Fichas vistas" to Evento.VIO_LOCAL,
            "Rutas pedidas" to Evento.PIDIO_RUTA,
            "Llegadas" to Evento.LLEGO,
            "Códigos usados" to Evento.USO_CODIGO,
            "Búsquedas" to Evento.BUSCO,
        )

    fun filas(l: List<SumaEvento>, malls: List<Mall>, minimo: Int): List<FilaEstudio> {
        val por = malls.associateBy { it.id }
        return l.mapNotNull { e ->
                val m = por[e.mallId] ?: return@mapNotNull null
                val c = m.porId[e.localId]?.categoria ?: return@mapNotNull null
                Triple(e.mes, m.name, c.titulo) to e
            }
            .groupBy({ it.first }, { it.second })
            .map { (k, v) ->
                FilaEstudio(
                    k.first,
                    k.second,
                    k.third,
                    columnas.map { (_, t) ->
                        v.filter { it.tipo == t.name }.sumOf { it.cuantos }.takeIf { it >= minimo }
                    },
                )
            }
            // una fila sin ninguna cifra que se pueda decir no aporta nada
            .filter { f -> f.cifras.any { it != null } }
            .sortedWith(compareBy({ it.mes }, { it.mall }, { it.categoria }))
    }

    fun csv(l: List<FilaEstudio>, minimo: Int): String =
        hojaCsv(
            listOf(listOf("Mes", "Mall", "Categoría") + columnas.map { it.first }) +
                l.map { f -> listOf(f.mes, f.mall, f.categoria) + f.cifras.map { it ?: "Menos de $minimo" } }
        )
}
