package com.rutamall.nucleo.puntos

import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.serialization.Serializable

/** Reglas del programa de puntos. Siempre llegan de la configuración: aquí no hay valores escritos. */
@Serializable
data class ReglaPuntos(
    /** Cuántos puntos da cada dólar comprado. */
    val puntosPorDolar: Int,
    /** Cuántos puntos hacen falta para $1 de descuento. */
    val puntosPorDolarDescuento: Int,
    val soloAliados: Boolean,
    val cuponTopePorcentaje: Int,
    /** El cupón de fin de año nunca descuenta más que el valor en dinero de los puntos que sobraron. */
    val cuponTopePorValor: Boolean,
    val autoAprobar: Boolean,
    val revisarDesdeCentavos: Long,
    val facturasPorDia: Int,
    val aporteFondoPct: Double,
    val comisionPct: Double,
) {
    /** Qué parte de la compra vuelve al cliente, en porcentaje. */
    val devuelvePct
        get() = 100.0 * puntosPorDolar / puntosPorDolarDescuento

    fun aporte(centavos: Long) = parte(centavos, aporteFondoPct)

    fun comision(centavos: Long) = parte(centavos, comisionPct)

    private fun parte(centavos: Long, pct: Double) =
        BigDecimal(centavos)
            .multiply(BigDecimal(pct.toString()))
            .movePointLeft(2)
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
}
