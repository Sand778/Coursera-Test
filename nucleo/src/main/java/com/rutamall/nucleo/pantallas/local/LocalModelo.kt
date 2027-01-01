package com.rutamall.nucleo.pantallas.local

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Canje
import com.rutamall.nucleo.datos.Comentario
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.Revision
import com.rutamall.nucleo.medicion.Evento
import com.rutamall.nucleo.pantallas.comercio.activo
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.Ruta
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Modelo
import com.rutamall.nucleo.ui.ofertas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class LocalModelo(z: Piezas, val id: String) : Modelo(z) {
    val resenas = q.resenas(id).mantener(emptyList())
    val comentarios = q.comentarios(id).mantener(emptyList())
    val precios = q.precios(id).mantener(emptyList())
    val gasto = q.gasto(id).mantener(null)
    val ofertas = z.ofertas().map { l -> l.filter { it.localId == id } }.mantener(emptyList())
    val favorito = z.favoritos.lista.map { l -> l.any { it.localId == id } }.mantener(false)

    /** Quien mira, si tiene cuenta: solo puede borrar lo suyo. */
    val yo = z.cuentas.sesion.mantener(null)

    /** El local que administra quien mira, si es este: sus respuestas salen con la insignia «Del local». */
    val suyo =
        deLaPersona<Comercio?>(null) { u ->
            q.comercios(u).map { l -> l.firstOrNull { it.localId == id && it.activo } }
        }
    val vitrina = z.vitrina
    val ficha =
        combine(z.db.p().fichas(id), z.funciones) { l, f ->
                l.firstOrNull { it.estado == Revision.APROBADA && Funcion.FICHAS_FOTOS in f }
            }
            .mantener(null)
    val fotos =
        combine(z.db.p().fotos(id), z.funciones) { l, f ->
                l.filter { it.estado == Revision.APROBADA && Funcion.FICHAS_FOTOS in f }
            }
            .mantener(emptyList())

    /** Cuánto se tarda en llegar desde donde la persona dijo que está. */
    val camino: StateFlow<Ruta?> =
        combine(
                z.malls.abiertoYOrigen,
                z.ajustes.valor.map { it.accesible }.distinctUntilChanged(),
            ) { (a, o), sinEscaleras ->
                val l = a?.mall?.porId?.get(id)
                if (a == null || o == null || l == null || o.localId == id) null
                else a.rutas.calcular(o, Lugar.de(l), sinEscaleras)
            }
            .flowOn(Dispatchers.Default)
            .mantener(null)

    // viven aquí para que sigan en pie si en medio hubo que crear la cuenta
    var opina by mutableStateOf(false)
    var agregaPrecio by mutableStateOf(false)
    var pregunta by mutableStateOf("")
    var respondeA by mutableStateOf<Comentario?>(null)
    var reporte by mutableStateOf<Reportado?>(null)

    init {
        z.ajustes.visito(id)
        z.medicion.anota(Evento.VIO_LOCAL, id)
        if (z.tiene(Funcion.FICHAS_FOTOS)) z.fichas.refrescar(id)
        hacer {
            if (z.tiene(Funcion.PROMOS) && z.ofertas().first().any { it.localId == id })
                z.medicion.anota(Evento.VIO_OFERTA, id)
        }
    }

    fun reporta(tipo: String, ref: String) {
        reporte = Reportado(tipo, ref)
    }

    fun reportar(mallId: String, motivo: String) {
        val r = reporte ?: return
        reporte = null
        hacer {
            z.fichas.reportar(r.tipo, r.ref, id, mallId, motivo)
            avisa(txt(R.string.local_reporte_gracias))
        }
    }

    fun marcar(l: Local, mallId: String) = hacer { z.favoritos.cambia(l.id, mallId, !favorito.value) }

    fun opinar(l: Local, mallId: String, estrellas: Int, texto: String) = hacer {
        val primera = z.opiniones.opinar(l, mallId, estrellas, texto)
        opina = false
        avisa(if (primera) txt(R.string.local_gracias_por_tu_resena) else txt(R.string.local_actualizamos_tu_resena))
    }

    fun comentar(l: Local, mallId: String) = hacer {
        z.opiniones.comentar(l, mallId, pregunta, respondeA?.id, suyo.value?.nombre)
        pregunta = ""
        respondeA = null
    }

    fun precio(mallId: String, producto: String, centavos: Long) = hacer {
        z.opiniones.precio(id, mallId, producto, centavos)
        agregaPrecio = false
        avisa(txt(R.string.local_precio_agregado))
    }

    fun usar(p: Promo, alCrear: (Canje) -> Unit) = hacer { alCrear(z.programa.usarPromo(z.cuentas.yo().id, p)) }
}
