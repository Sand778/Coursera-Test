package com.rutamall.nucleo.pantallas.inicio

import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.datos.CierreAnual
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.ui.Modelo
import com.rutamall.nucleo.ui.ofertas
import com.rutamall.nucleo.ui.resumenes
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.take

class InicioModelo(z: Piezas) : Modelo(z) {
    val vitrina = z.vitrina
    val resumenes = z.resumenes().mantener(emptyMap())
    /** Ofertas vigentes del mall abierto, con su local. */
    val ofertas: StateFlow<List<Pair<Promo, Local>>> =
        combine(z.ofertas(), abierto) { l, a ->
                l.filter { it.mallId == a?.mall?.id }
                    .mapNotNull { p -> a?.mall?.porId?.get(p.localId)?.let { p to it } }
            }
            .distinctUntilChanged()
            .mantener(emptyList())
    val favoritos: StateFlow<List<Local>> =
        combine(z.favoritos.lista, abierto) { l, a -> l.mapNotNull { a?.mall?.porId?.get(it.localId) } }
            .mantener(emptyList())
    val recientes: StateFlow<List<Local>> =
        combine(z.ajustes.valor, abierto) { p, a -> p.recientes.mapNotNull { a?.mall?.porId?.get(it) }.take(5) }
            .distinctUntilChanged()
            .mantener(emptyList())
    val cierres = deLaPersona(emptyList()) { u -> q.cierresNuevos(u, z.config.actual.puntos.puntosPorDolarDescuento) }

    fun cierreVisto(c: CierreAnual) = hacer { q.guarda(c.copy(visto = true)) }
}
