package com.rutamall.nucleo.pantallas.inicio

import androidx.lifecycle.viewModelScope
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.normalizado
import com.rutamall.nucleo.medicion.Evento
import com.rutamall.nucleo.rutas.Rutas
import com.rutamall.nucleo.ui.Modelo
import com.rutamall.nucleo.ui.ofertas
import com.rutamall.nucleo.ui.resumenes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

class BuscarModelo(z: Piezas) : Modelo(z) {
    data class Hallado(val local: Local, val metros: Int?, val anuncio: Espacio? = null)

    data class Resultado(val mall: Mall, val texto: String, val lista: List<Hallado>)

    val texto = MutableStateFlow("")
    val categoria = MutableStateFlow(z.puente.categoria)
    val piso = MutableStateFlow<Int?>(null)
    val resumenes = z.resumenes().mantener(emptyMap())
    val conOferta = z.ofertas().map { l -> l.map { it.localId }.toSet() }.mantener(emptySet())

    val vitrina = z.vitrina

    val resultado: StateFlow<Resultado?> =
        combine(abierto.filterNotNull(), texto, categoria, piso, z.vitrina) { a, t, c, p, v ->
                val costos = z.malls.origen?.let { a.rutas.costos(it) }
                val l = a.buscador.buscar(t, c, p, 500)
                val hallados = l.map {
                    Hallado(it, costos?.get(it.nodo)?.takeIf { d -> d < Rutas.SIN_CAMINO }?.toInt())
                }
                Resultado(a.mall, t, conPrimero(hallados, c?.let { v.primero(it.name) }, t))
            }
            .flowOn(Dispatchers.Default)
            .mantener(null)

    init {
        z.puente.categoria?.let { z.medicion.anota(Evento.BUSCO_CATEGORIA, clave = it.name) }
        z.puente.categoria = null
        contarLoQueFalta()
    }

    /** Espera a que la persona termine de escribir: cada letra no es una búsqueda. */
    @OptIn(FlowPreview::class)
    private fun contarLoQueFalta() {
        resultado
            .map { r -> r?.texto?.takeIf { r.lista.isEmpty() && categoria.value == null && piso.value == null } }
            .distinctUntilChanged()
            .debounce(2_000)
            .onEach { it?.let(z.medicion::anotaSin) }
            .launchIn(viewModelScope)
    }

    fun toco(h: Hallado) {
        h.anuncio?.let(z.medicion::toco)
        if (texto.value.isNotBlank()) z.medicion.anota(Evento.BUSCO, h.local.id)
    }

    companion object {
        /** El destacado sube al primer lugar, pero nunca por encima de quien se busca por su nombre exacto. */
        internal fun conPrimero(l: List<Hallado>, e: Espacio?, texto: String): List<Hallado> {
            val suyo = l.firstOrNull { e != null && it.local.id == e.localId } ?: return l
            val t = texto.normalizado()
            if (t.isNotBlank() && l.any { it.local.name.normalizado() == t }) return l
            return listOf(suyo.copy(anuncio = e)) + (l - suyo)
        }
    }
}
