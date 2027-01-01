package com.rutamall.nucleo.puntos

import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Canje
import com.rutamall.nucleo.textos.txt
import java.security.SecureRandom

/** El código que se muestra en caja: cómo se escribe, cuánto descuenta y qué se le dice al cajero. */
object Codigos {
    private const val LETRAS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789" // sin 0/O, 1/I/L
    private val azar = SecureRandom()

    fun nuevo(): String {
        val t = String(CharArray(8) { LETRAS[azar.nextInt(LETRAS.length)] })
        return "RM-${t.take(4)}-${t.drop(4)}"
    }

    fun descuento(c: Canje, compra: Long) =
        when (c.tipo) {
            "PUNTOS" -> if (compra > 0) minOf(c.valor, compra) else c.valor
            "CUPON" -> Puntos.aplicarCupon(compra, c.valor.toInt(), c.topeCentavos)
            else -> 0
        }

    fun explica(c: Canje, compra: Long): String {
        val d = descuento(c, compra)
        val cobra = if (compra > 0) txt(R.string.puntos_cobra, dolares(compra - d)) else ""
        return when (c.tipo) {
            "PUNTOS" -> txt(R.string.puntos_descuenta, dolares(d), cobra)
            "CUPON" ->
                if (d == c.topeCentavos) txt(R.string.puntos_descuenta_el_maximo, dolares(d), c.valor, cobra)
                else txt(R.string.puntos_descuenta_porcentaje, c.valor, dolares(d), cobra)
            else -> txt(R.string.puntos_aplica_la_promocion, c.titulo)
        }
    }

    /** El tope va en el título para que lo vean el cliente y el cajero. */
    fun tituloCupon(porcentaje: Int, tope: Long?) =
        txt(R.string.puntos_porcentaje_de_descuento, porcentaje) +
            if (tope == null) "" else txt(R.string.puntos_hasta, dolaresCortos(tope))
}
