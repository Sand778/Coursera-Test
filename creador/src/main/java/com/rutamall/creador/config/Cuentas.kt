package com.rutamall.creador.config

import com.rutamall.nucleo.puntos.Puntos
import com.rutamall.nucleo.puntos.ReglaPuntos

/** Cuánto cuesta la regla de puntos en un mes y quién lo paga, en centavos. */
data class CuentaPuntos(
    val puntos: Long,
    /** Lo que los clientes podrán descontar. */
    val devuelto: Long,
    /** Lo que ponen las tiendas donde se compró. */
    val aporte: Long,
    val comision: Long,
) {
    /** Positivo: le falta al fondo y alguien tiene que ponerlo. Negativo: le sobra. */
    val falta
        get() = devuelto - aporte

    /** Lo que le queda a la app si cubre la diferencia. */
    val quedaApp
        get() = comision - falta

    companion object {
        fun de(ventas: Long, r: ReglaPuntos): CuentaPuntos {
            val p = Puntos.porCompra(ventas, r)
            return CuentaPuntos(p, p * 100 / r.puntosPorDolarDescuento, r.aporte(ventas), r.comision(ventas))
        }
    }
}
