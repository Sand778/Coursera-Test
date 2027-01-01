package com.rutamall.nucleo.pantallas.cuenta

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Factura
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.MallAbierto
import com.rutamall.nucleo.datos.Publica
import com.rutamall.nucleo.datos.normalizado
import com.rutamall.nucleo.pantallas.local.aCentavos
import com.rutamall.nucleo.puntos.LectorFactura
import com.rutamall.nucleo.puntos.Puntos
import com.rutamall.nucleo.puntos.enDolares
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Modelo
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.withContext

class FacturaModelo(z: Piezas, localId: String?) : Modelo(z) {
    internal var foto by mutableStateOf<Foto?>(null)
        private set

    var leido by mutableStateOf<LectorFactura.Datos?>(null)
        private set

    var leyendo by mutableStateOf(false)
        private set

    var enviando by mutableStateOf(false)
        private set

    /** La factura ya registrada. */
    var lista by mutableStateOf<Factura?>(null)
        private set

    /** Boletos que dio, si participaba en una campaña. */
    var boletos by mutableIntStateOf(0)
        private set

    var localId by mutableStateOf(localId)
    var total by mutableStateOf("")
    var numero by mutableStateOf("")
    var fecha by mutableStateOf(z.programa.hoy())
    var error by mutableStateOf<String?>(null)

    fun local(m: Mall): Local? = m.porId[localId]

    val campanas =
        z.vitrina
            .map { v -> v.campanas.filter { it.estado == Publica.PUBLICADO } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val conPuntos
        get() = z.tiene(Funcion.PUNTOS)

    fun puntos(centavos: Long) = Puntos.porCompra(centavos, z.programa.regla)

    fun leer(c: Context, u: Uri, a: MallAbierto) = hacer {
        leyendo = true
        error = null
        try {
            val f = leerFoto(c, u)
            val anterior = foto
            foto = f
            withContext(Dispatchers.IO) { anterior?.archivo?.delete() }
            val d = LectorFactura.leer(ocr(f.bmp))
            leido = d
            d.totalCentavos?.let { total = enDolares(it) }
            d.fecha?.let { fecha = it }
            d.numero?.let { numero = it }
            if (localId == null) localId = d.comercio?.let { parecido(a, it) }?.id
        } catch (e: IOException) {
            Log.i("Factura", "No se pudo leer la foto", e)
            error = txt(R.string.cuenta_no_pudimos_abrir_esa_foto)
        } finally {
            leyendo = false
        }
    }

    /** El local cuyo nombre se parece al que trae la factura: primero dos palabras, luego cada una. */
    private fun parecido(a: MallAbierto, nombre: String): Local? {
        val palabras = nombre.normalizado().split(" ")
        val pruebas = listOf(palabras.take(2).joinToString(" ")) + palabras.filter { it.length > 3 }
        return pruebas.firstNotNullOfOrNull { a.buscador.buscar(it, limite = 1).firstOrNull() }
    }

    fun registrar(l: Local, mallId: String) {
        val f = foto ?: return
        val centavos = aCentavos(total) ?: return
        enviando = true
        error = null
        hacer({ error = it }) {
            try {
                val u = z.cuentas.yo().id
                val jpg = if (z.servidor.conSesion) withContext(Dispatchers.IO) { f.archivo.readBytes() } else null
                val n = numero.trim().ifEmpty { null }
                val hecha = z.programa.registrarFactura(u, l, mallId, centavos, fecha, n, leido, f.archivo.path, jpg)
                boletos = z.db.p().boletosPor(hecha.id)
                lista = hecha
            } finally {
                enviando = false
            }
        }
    }
}
