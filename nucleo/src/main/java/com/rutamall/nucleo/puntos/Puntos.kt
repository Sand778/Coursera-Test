package com.rutamall.nucleo.puntos

import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.abs

/**
 * Cálculos del programa de puntos: funciones puras que reciben la regla vigente.
 * - Los puntos se acumulan durante el año y se reinician el 1 de enero (hora de Panamá).
 * - Lo que sobra al cierre se convierte en cupones: los puntos que valen $1 dan 1 %.
 * - Los cupones vencen el 30 de abril del año siguiente (primeros cuatro meses).
 */
object Puntos {
    const val CODIGO_HORAS = 24L

    fun porCompra(centavos: Long, r: ReglaPuntos): Long = centavos.coerceAtLeast(0) * r.puntosPorDolar / 100

    /** Descuento en centavos. Solo cuentan los bloques completos de $1. */
    fun descuentoCentavos(puntos: Long, r: ReglaPuntos): Long = puntos / r.puntosPorDolarDescuento * 100

    fun canjeables(puntos: Long, r: ReglaPuntos): Long =
        puntos.coerceAtLeast(0) / r.puntosPorDolarDescuento * r.puntosPorDolarDescuento

    /** topeCentavos: lo máximo que descuenta; null si la regla no pone tope. */
    data class CuponNuevo(val porcentaje: Int, val topeCentavos: Long?)

    /** Si sobra más de lo que cabe en un cupón, se reparte en varios (con máximo 50 %: 80.000 pts dan 50 % + 30 %). */
    fun cupones(puntos: Long, r: ReglaPuntos): List<CuponNuevo> {
        var p = (puntos.coerceAtLeast(0) / r.puntosPorDolarDescuento).coerceAtMost(100_000).toInt()
        val out = ArrayList<CuponNuevo>()
        while (p > 0) {
            val c = minOf(p, r.cuponTopePorcentaje)
            out += CuponNuevo(c, if (r.cuponTopePorValor) c * 100L else null)
            p -= c
        }
        return out
    }

    fun vencimiento(anioGanado: Int): LocalDate = LocalDate.of(anioGanado + 1, 4, 30)

    data class Movimiento(val puntos: Long, val fecha: LocalDateTime)

    data class Cierre(val anio: Int, val sobrante: Long, val cupones: List<CuponNuevo>, val vence: LocalDate)

    fun saldo(mov: List<Movimiento>, anio: Int): Long = mov.filter { it.fecha.year == anio }.sumOf { it.puntos }

    /**
     * Cierres pendientes: un cierre por cada año anterior a hoy con movimientos y sin cerrar, aunque la app pasara años
     * sin abrirse.
     */
    fun cierresPendientes(
        mov: List<Movimiento>,
        cerrados: Set<Int>,
        hoy: LocalDate,
        r: ReglaPuntos,
    ): List<Cierre> =
        mov.map { it.fecha.year }
            .distinct()
            .filter { it < hoy.year && it !in cerrados }
            .sorted()
            .map { a ->
                val s = saldo(mov, a).coerceAtLeast(0)
                Cierre(a, s, cupones(s, r), vencimiento(a))
            }

    /** Descuento de un cupón sobre una compra, en centavos. */
    fun aplicarCupon(centavos: Long, porcentaje: Int, topeCentavos: Long?): Long =
        minOf(centavos * porcentaje / 100, topeCentavos ?: Long.MAX_VALUE)
}

fun dolares(centavos: Long): String =
    "$" + "%,d".format(Locale.US, centavos / 100) + "." + "%02d".format(abs(centavos % 100))

/** Montos redondos sin centavos: $5 en vez de $5.00. */
fun dolaresCortos(centavos: Long): String = dolares(centavos).removeSuffix(".00")

/** Como se escribe en un campo de texto: sin signo ni comas. */
fun enDolares(centavos: Long): String = "%d.%02d".format(Locale.US, centavos / 100, centavos % 100)

fun miles(n: Long): String = "%,d".format(Locale.US, n)
