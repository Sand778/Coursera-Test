package com.rutamall.nucleo.pantallas.comercio

import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.cuenta.ErrorCuenta
import com.rutamall.nucleo.datos.CobroVisto
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Factura
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Revision
import com.rutamall.nucleo.datos.nuevoId
import com.rutamall.nucleo.pantallas.local.aCentavos
import com.rutamall.nucleo.pantallas.local.precios
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Modelo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Los locales que administra la persona. */
class ComerciosModelo(z: Piezas) : Modelo(z) {
    val lista = deLaPersona(emptyList()) { q.comercios(it) }

    fun solicitar(l: Local, mallId: String, contacto: String) = hacer {
        val u = z.cuentas.yo()
        if (lista.value.any { it.localId == l.id }) throw ErrorCuenta(txt(R.string.comercio_ya_administras, l.name))
        q.guarda(Comercio(nuevoId(), u.id, l.id, mallId, l.name, contacto.trim(), "PENDIENTE", z.reloj.millis()))
        z.alcance.launch { z.sincronizador.enviar() }
    }
}

/** Base de las pantallas de un local administrado. */
abstract class DelComercio(z: Piezas, id: String) : Modelo(z) {
    val comercio = deLaPersona<Comercio?>(null) { u -> q.comercios(u).map { l -> l.firstOrNull { it.id == id } } }
    protected val deEste = comercio.filterNotNull().distinctUntilChanged()
    val local: StateFlow<Local?> = deEste.map { z.mapas.mall(it.mallId).porId[it.localId] }.mantener(null)
    val plan =
        deEste.flatMapLatest { z.miLocal.suscripcion(it.localId) }.map { it to z.miLocal.plan(it) }.mantener(null)

    /** Plan y movimientos al día, si hay servidor. */
    protected fun refrescar(listo: (List<CobroVisto>) -> Unit = {}) =
        hacer({ Log.i("Comercio", it) }) {
            listo(z.miLocal.refrescar(deEste.first().localId))
        }
}

class ComercioModelo(z: Piezas, id: String) : DelComercio(z, id) {
    val porRevisar = deEste.flatMapLatest { q.porRevisar(it.localId) }.mantener(emptyList())

    /** Una línea por pantalla, para saber cómo va sin abrirla. */
    val detalles: StateFlow<Map<ParteComercio, String>> =
        deEste
            .flatMapLatest { c ->
                combine(
                    q.promosDe(c.localId),
                    q.precios(c.localId),
                    z.db.p().fichas(c.localId),
                    z.db.p().fotos(c.localId),
                    plan,
                ) { o, p, f, g, pl ->
                    val vivas = o.count { !it.demo && it.activa && it.hasta > z.reloj.millis() }
                    val productos = p.count { it.oficial && !it.demo }
                    val espera = f.any { it.estado == Revision.REVISION } || g.any { it.estado == Revision.REVISION }
                    mapOf(
                        ParteComercio.OFERTAS to
                            when (vivas) {
                                0 -> txt(R.string.comercio_sin_ofertas_activas)
                                1 -> txt(R.string.comercio_1_oferta_activa)
                                else -> txt(R.string.comercio_ofertas_activas, vivas)
                            },
                        ParteComercio.PRECIOS to
                            when (productos) {
                                0 -> txt(R.string.comercio_sin_productos)
                                1 -> txt(R.string.comercio_1_producto)
                                else -> txt(R.string.comercio_productos, productos)
                            },
                        ParteComercio.FICHA to
                            if (espera) txt(R.string.ficha_en_revision)
                            else if (f.isEmpty() && g.isEmpty()) txt(R.string.ficha_sin_ficha)
                            else txt(R.string.ficha_aprobada),
                        ParteComercio.REPORTE to txt(R.string.comercio_reporte_detalle),
                        ParteComercio.PLAN to pl?.second?.nombre.orEmpty(),
                    )
                }
            }
            .mantener(emptyMap())

    var codigo by mutableStateOf("")
    var compra by mutableStateOf("")
    /** Qué descuento aplicar, o por qué no vale el código. */
    var resultado by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)

    init {
        hacer {
            val c = comercio.filterNotNull().first()
            if (c.activo) z.sincronizador.traerDudosas(c.localId)
        }
        refrescar()
    }

    fun escribe(t: String) {
        codigo = t.uppercase().take(14)
        resultado = null
        error = null
    }

    fun validar(l: Local, mallId: String) =
        hacer({
            error = it
            resultado = null
        }) {
            resultado = z.programa.validar(codigo, l, mallId, aCentavos(compra) ?: 0).mensaje
            if (!z.servidor.conSesion) z.medicion.usoCodigo(l.id, mallId)
            error = null
            codigo = ""
            compra = ""
        }

    fun revisar(f: Factura, aprobar: Boolean) = hacer { z.programa.revisar(f, aprobar) }

    suspend fun foto(f: Factura): ImageBitmap? =
        withContext(Dispatchers.IO) {
            z.sincronizador.foto(f)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap()
        }

    fun dejar(c: Comercio, listo: () -> Unit) = hacer {
        q.borraComercio(c.id)
        z.sincronizador.borrar("comercio", c.id)
        listo()
    }
}

/** PRUEBA quedó de las versiones 1.0 y 1.1, que no tenían servidor. */
internal val Comercio.activo
    get() = estado == "APROBADO" || estado == "PRUEBA"
