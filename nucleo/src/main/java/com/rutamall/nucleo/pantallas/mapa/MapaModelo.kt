package com.rutamall.nucleo.pantallas.mapa

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.TipoEspacio
import com.rutamall.nucleo.medicion.Evento
import com.rutamall.nucleo.ui.Modelo
import com.rutamall.nucleo.ui.PedidoMapa
import com.rutamall.nucleo.ui.ofertas
import com.rutamall.nucleo.ui.resumenes
import kotlin.math.max
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Qué se está mirando en el plano. Se conserva al cambiar de pestaña. */
class MapaModelo(z: Piezas) : Modelo(z) {
    val resumenes = z.resumenes().mantener(emptyMap())
    val conOferta =
        combine(z.ofertas(), z.funciones) { l, f ->
                if (Funcion.PROMOS in f) l.map { it.localId }.toSet() else emptySet()
            }
            .mantener(emptySet())

    val vitrina = z.vitrina

    private var pisos by mutableStateOf(emptyMap<String, Int>())
    var elegido by mutableStateOf<String?>(null)
        private set

    var servicio by mutableStateOf<String?>(null)
        private set

    var categoria by mutableStateOf<Categoria?>(null)
        private set

    /** Local disponible que se está mirando. */
    var disponible by mutableStateOf<String?>(null)
        private set

    val algo
        get() = elegido != null || servicio != null || categoria != null || disponible != null

    fun piso(m: Mall) = pisos[m.id] ?: m.pisos.first { it.id >= 1 }.id

    fun verPiso(m: Mall, piso: Int) {
        pisos = pisos + (m.id to piso)
        elegido = null
    }

    fun elegir(id: String?) {
        elegido = id
        disponible = null
        if (id != null) servicio = null
        z.vitrina.value.espacios.firstOrNull { it.tipo == TipoEspacio.PIN && it.localId == id }?.let(z.medicion::vio)
    }

    fun verDisponible(id: String) {
        limpiar()
        disponible = id
    }

    fun limpiar() {
        elegido = null
        servicio = null
        categoria = null
        disponible = null
    }

    /** Resalta un servicio y salta al piso más bajo que lo tenga si en este no hay. */
    fun verServicio(m: Mall, k: String?) {
        limpiar()
        servicio = k
        irDonde(m, m.servicios.filter { it.kind == k }.map { it.piso })
    }

    fun verCategoria(m: Mall, c: Categoria?) {
        limpiar()
        categoria = c
        c?.let { z.medicion.anota(Evento.BUSCO_CATEGORIA, clave = it.name) }
        irDonde(m, m.locales.filter { it.categoria == c }.map { it.piso })
    }

    private fun irDonde(m: Mall, hay: List<Int>) {
        if (hay.isNotEmpty() && piso(m) !in hay)
            pisos = pisos + (m.id to (hay.filter { it >= 1 }.minOrNull() ?: hay.max()))
    }

    fun atender(m: Mall, p: PedidoMapa) {
        if (p.servicio != null) verServicio(m, p.servicio)
        if (p.categoria != null) verCategoria(m, p.categoria)
        vitrina.value.disponibles
            .firstOrNull { it.id == p.disponible }
            ?.let { d ->
                verDisponible(d.id)
                d.piso?.let { pisos = pisos + (m.id to it) }
            }
        m.porId[p.localId]?.let {
            limpiar()
            pisos = pisos + (m.id to it.piso)
            elegido = it.id
        }
    }
}
