package com.rutamall.nucleo.puntos

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Reglas del programa de puntos (función pura, sin Android, para poder probarlas): · 1 centavo comprado = 1 punto. ·
 * 1.000 puntos = $1,00 de descuento; se canjean en bloques de 1.000. · Los puntos se acumulan durante el año y se
 * reinician el 1 de enero (hora de Panamá). · Lo que sobra al cierre se convierte en cupones: cada 1.000 puntos = 1 %
 * (10.000 → 10 %, 50.000 → 50 %). · Los cupones vencen el 30 de abril del año siguiente (primeros cuatro meses).
 */
object Puntos {
    const val PUNTOS_POR_DOLAR_DE_DESCUENTO = 1000
    const val TOPE_CUPON = 50
    const val CODIGO_HORAS = 24L

    fun porCompra(centavos: Long): Long = centavos.coerceAtLeast(0)

    /** Descuento en centavos: 1.000 puntos = 100 centavos. */
    fun descuentoCentavos(puntos: Long): Long = puntos / PUNTOS_POR_DOLAR_DE_DESCUENTO * 100

    fun canjeables(puntos: Long): Long =
        puntos.coerceAtLeast(0) / PUNTOS_POR_DOLAR_DE_DESCUENTO * PUNTOS_POR_DOLAR_DE_DESCUENTO

    fun porcentajeCupon(puntos: Long): Int = (puntos.coerceAtLeast(0) / 1000).coerceAtMost(100_000).toInt()

    /** Un cupón nunca pasa de 50 %: si sobra más, se reparte en varios cupones (80.000 pts → 50 % + 30 %). */
    fun cupones(puntos: Long): List<Int> {
        var p = porcentajeCupon(puntos)
        val out = ArrayList<Int>()
        while (p > 0) {
            val c = minOf(p, TOPE_CUPON)
            out += c
            p -= c
        }
        return out
    }

    fun vencimiento(anioGanado: Int): LocalDate = LocalDate.of(anioGanado + 1, 4, 30)

    data class Movimiento(val puntos: Long, val fecha: LocalDateTime)

    data class Cierre(val anio: Int, val sobrante: Long, val cupones: List<Int>, val vence: LocalDate)

    fun saldo(mov: List<Movimiento>, anio: Int): Long = mov.filter { it.fecha.year == anio }.sumOf { it.puntos }

    /**
     * Cierres pendientes: un cierre por cada año anterior a hoy con movimientos y sin cerrar, aunque la app pasara años
     * sin abrirse.
     */
    fun cierresPendientes(mov: List<Movimiento>, cerrados: Set<Int>, hoy: LocalDate): List<Cierre> =
        mov.map { it.fecha.year }
            .distinct()
            .filter { it < hoy.year && it !in cerrados }
            .sorted()
            .map { a ->
                val s = saldo(mov, a).coerceAtLeast(0)
                Cierre(a, s, cupones(s), vencimiento(a))
            }

    /** Descuento de un cupón sobre una compra, en centavos. */
    fun aplicarCupon(centavos: Long, porcentaje: Int): Long = centavos * porcentaje / 100
}

fun dolares(centavos: Long): String =
    "$" + "%,d".format(java.util.Locale.US, centavos / 100) + "." + "%02d".format(kotlin.math.abs(centavos % 100))

fun miles(n: Long): String = "%,d".format(java.util.Locale.US, n)
