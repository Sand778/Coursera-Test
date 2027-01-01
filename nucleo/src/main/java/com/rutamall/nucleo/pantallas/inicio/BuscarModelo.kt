package com.rutamall.nucleo.pantallas.inicio

import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.rutas.Rutas
import com.rutamall.nucleo.ui.Modelo
import com.rutamall.nucleo.ui.ofertas
import com.rutamall.nucleo.ui.resumenes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class BuscarModelo(z: Piezas) : Modelo(z) {
    data class Hallado(val local: Local, val metros: Int?)

    data class Resultado(val mall: Mall, val texto: String, val lista: List<Hallado>)

    val texto = MutableStateFlow("")
    val categoria = MutableStateFlow(z.puente.categoria)
    val piso = MutableStateFlow<Int?>(null)
    val resumenes = z.resumenes().mantener(emptyMap())
    val conOferta = z.ofertas().map { l -> l.map { it.localId }.toSet() }.mantener(emptySet())

    val resultado: StateFlow<Resultado?> =
        combine(abierto.filterNotNull(), texto, categoria, piso) { a, t, c, p ->
                val costos = z.malls.origen?.let { a.rutas.costos(it) }
                val l = a.buscador.buscar(t, c, p, 500)
                Resultado(
                    a.mall,
                    t,
                    l.map { Hallado(it, costos?.get(it.nodo)?.takeIf { d -> d < Rutas.SIN_CAMINO }?.toInt()) },
                )
            }
            .flowOn(Dispatchers.Default)
            .mantener(null)

    init {
        z.puente.categoria = null
    }
}
