package com.rutamall.nucleo.pantallas.cuenta

import android.content.Context
import android.net.Uri
import android.util.Log
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Canje
import com.rutamall.nucleo.datos.Cupon
import com.rutamall.nucleo.datos.Mapas
import com.rutamall.nucleo.datos.Movimiento
import com.rutamall.nucleo.datos.cadaMinuto
import com.rutamall.nucleo.puntos.Puntos
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Modelo
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lo de la persona: la usan Mi cuenta, Mis puntos, Favoritos y Ajustes. */
class CuentaModelo(z: Piezas) : Modelo(z) {
    val usuario = z.cuentas.actual.mantener(null)
    val regla
        get() = z.config.actual.puntos

    val movimientos = deLaPersona(emptyList()) { q.movimientos(it) }
    val puntos =
        movimientos
            .map { l ->
                val m = l.map { Puntos.Movimiento(it.puntos, LocalDateTime.parse(it.fecha)) }
                Puntos.saldo(m, z.programa.hoy().year)
            }
            .mantener(0L)
    val cupones =
        deLaPersona(emptyList()) { q.cupones(it) }
            .map { l -> l.filter { it.usado == null && LocalDate.parse(it.vence) >= z.programa.hoy() } }
            .mantener(emptyList())
    val codigos =
        combine(deLaPersona(emptyList()) { q.canjes(it) }, cadaMinuto(z.reloj)) { l, t ->
                l.filter { it.estado == "ACTIVO" && it.vence > t }
            }
            .mantener(emptyList())
    val facturas = deLaPersona(emptyList()) { q.facturas(it) }
    val comercios = deLaPersona(emptyList()) { q.comercios(it) }

    fun canjear(puntos: Long, listo: (Canje) -> Unit) = hacer {
        listo(z.programa.canjearPuntos(z.cuentas.yo().id, puntos))
    }

    fun usar(c: Cupon, listo: (Canje) -> Unit) = hacer { listo(z.programa.usarCupon(z.cuentas.yo().id, c.id)) }

    fun cambiarNombre(n: String, alError: (String) -> Unit, listo: () -> Unit) =
        hacer(alError) {
            z.cuentas.cambiarNombre(n)
            listo()
        }

    /** Las fotos de las facturas están en el teléfono: se borran junto con la cuenta. */
    fun borrarCuenta(listo: () -> Unit) = hacer {
        val fotos = facturas.first().mapNotNull { it.foto }
        z.cuentas.borrar()
        withContext(Dispatchers.IO) { fotos.forEach { File(it).delete() } }
        listo()
    }

    fun guardarMisDatos(c: Context, uri: Uri) = hacer {
        val t = z.cuentas.misDatos()
        val listo =
            withContext(Dispatchers.IO) {
                try {
                    c.contentResolver.openOutputStream(uri, "wt")?.use { it.write(t.toByteArray()) } != null
                } catch (e: IOException) {
                    Log.w("Cuenta", "No se guardó el archivo", e)
                    false
                }
            }
        avisa(txt(if (listo) R.string.cuenta_datos_guardados else R.string.cuenta_datos_no_guardados))
    }

    /** Los avisos van apagados hasta que la persona los pide y el teléfono los permite. */
    fun avisos(si: Boolean) {
        z.ajustes.cambia { it.copy(avisos = si) }
        z.alcance.launch { if (si) z.sincronizador.enviar() else z.sincronizador.olvidarFavoritos() }
    }

    fun actualizarMapas(listo: (String) -> Unit) = hacer {
        z.ajustes.cambia { it.copy(ultimaRevision = z.reloj.millis()) }
        listo(
            when (val r = z.mapas.actualizar()) {
                is Mapas.Resultado.Nuevos -> txt(R.string.cuenta_actualizamos, r.malls.joinToString())
                Mapas.Resultado.AlDia -> txt(R.string.cuenta_ya_tienes_los_mapas_mas)
                is Mapas.Resultado.Fallo -> r.motivo
            }
        )
    }
}
