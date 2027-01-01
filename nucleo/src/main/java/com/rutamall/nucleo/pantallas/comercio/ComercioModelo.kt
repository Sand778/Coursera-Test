package com.rutamall.nucleo.pantallas.comercio

import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.cuenta.ErrorCuenta
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Factura
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.nuevoId
import com.rutamall.nucleo.pantallas.local.aCentavos
import com.rutamall.nucleo.pantallas.local.opiniones
import com.rutamall.nucleo.pantallas.local.precios
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Modelo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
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
        val estado = if (z.servidor.activo) "PENDIENTE" else "PRUEBA"
        q.guarda(Comercio(nuevoId(), u.id, l.id, mallId, l.name, contacto.trim(), estado, z.reloj.millis()))
        z.alcance.launch { z.sincronizador.enviar() }
    }
}

class ComercioModelo(z: Piezas, id: String) : Modelo(z) {
    val comercio = deLaPersona<Comercio?>(null) { u -> q.comercios(u).map { l -> l.firstOrNull { it.id == id } } }
    private val deEste = comercio.filterNotNull().distinctUntilChanged()
    val local: StateFlow<Local?> = deEste.map { z.mapas.mall(it.mallId).porId[it.localId] }.mantener(null)
    val ofertas =
        deEste.flatMapLatest { q.promosDe(it.localId) }.map { l -> l.filter { !it.demo } }.mantener(emptyList())
    val porRevisar = deEste.flatMapLatest { q.porRevisar(it.localId) }.mantener(emptyList())
    val precios =
        deEste.flatMapLatest { q.precios(it.localId) }.map { l -> l.filter { it.oficial } }.mantener(emptyList())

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
            error = null
            codigo = ""
            compra = ""
        }

    fun publicar(p: Promo) = hacer {
        q.guarda(p)
        avisa(txt(R.string.comercio_oferta_publicada))
        enviar()
    }

    fun terminar(p: Promo) = hacer {
        q.guarda(p.copy(activa = false, sinc = false))
        enviar()
    }

    fun precio(c: Comercio, producto: String, centavos: Long) = hacer {
        z.opiniones.precio(c.localId, c.mallId, producto, centavos, true, c.nombre)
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

    private fun enviar() {
        z.alcance.launch { z.sincronizador.enviar() }
    }
}

/** PRUEBA es un comercio aprobado en modo local, sin servidor. */
internal val Comercio.activo
    get() = estado == "APROBADO" || estado == "PRUEBA"
