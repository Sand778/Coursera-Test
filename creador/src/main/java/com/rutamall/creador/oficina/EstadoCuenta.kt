package com.rutamall.creador.oficina

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.rutamall.creador.config.pct
import com.rutamall.creador.datos.Cobro
import com.rutamall.nucleo.datos.normalizado
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.ui.comun.fuerte
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.YearMonth

/** Lo cobrado en un mall durante un mes y la parte que le toca al mall. */
class EstadoCuenta(val mall: String, val mes: YearMonth, todos: List<Cobro>, val partePct: Double) {
    val cobrados = todos.filter { it.cobrado != null && YearMonth.parse(it.cobrado.take(7)) == mes }
    val pendientes = todos.filter { it.cobrado == null && YearMonth.parse(it.vence.take(7)) <= mes }
    val cobrado = cobrados.sumOf { it.centavos }
    val pendiente = pendientes.sumOf { it.centavos }
    val parteMall =
        BigDecimal(cobrado)
            .multiply(BigDecimal(partePct.toString()))
            .movePointLeft(2)
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
    val nombre = "estado-${mall.normalizado().replace(' ', '-')}-$mes"

    /** Montos con punto decimal y sin signo de dólar: así los suma cualquier hoja de cálculo. */
    fun csv(): String = buildString {
        fun fila(vararg v: String) = append(v.joinToString(",") { celda(it) }).append("\r\n")
        append('\uFEFF') // para que Excel reconozca los acentos
        fila("Cliente", "Concepto", "Vence", "Cobrado", "Monto", "Nota")
        (cobrados + pendientes).forEach { c ->
            fila(c.cliente, c.concepto, c.vence, c.cobrado ?: "Pendiente", monto(c.centavos), c.nota)
        }
        fila("Total cobrado", "", "", "", monto(cobrado), "")
        fila("Parte del mall (${pct(partePct)})", "", "", "", monto(parteMall), "")
        fila("Pendiente", "", "", "", monto(pendiente), "")
    }

    private fun monto(c: Long) = BigDecimal(c).movePointLeft(2).setScale(2).toPlainString()

    /** Una celda que empieza con = + - o @ se ejecutaría como fórmula al abrir el archivo. */
    private fun celda(t: String): String {
        val seguro = if (t.firstOrNull() in "=+-@\t\r".toList()) "'$t" else t
        return "\"" + seguro.replace("\"", "\"\"") + "\""
    }

    /** Una hoja carta con la misma información, lista para enviar. */
    fun pdf(): ByteArray {
        val doc = PdfDocument()
        val lineas = ArrayList<Linea>()
        fun sub(t: String) = lineas.add(Linea(t, "", 13f, true))
        fun par(a: String, b: String, fuerte: Boolean = false) = lineas.add(Linea(a, b, 11f, fuerte))
        lineas += Linea("Estado de cuenta · $mall", "", 20f, true)
        lineas += Linea("Mes: $mes", "", 11f, false)
        par("Total cobrado", dolares(cobrado), true)
        par("Parte del mall (${pct(partePct)})", dolares(parteMall), true)
        par("Pendiente de cobro", dolares(pendiente))
        if (cobrados.isNotEmpty()) sub("Cobrado")
        cobrados.forEach { par("${it.cobrado}  ${it.cliente} · ${it.concepto}", dolares(it.centavos)) }
        if (pendientes.isNotEmpty()) sub("Pendiente")
        pendientes.forEach { par("Vence ${it.vence}  ${it.cliente} · ${it.concepto}", dolares(it.centavos)) }
        lineas.chunked(POR_HOJA).forEachIndexed { i, l -> doc.hoja(i + 1, l) }
        return ByteArrayOutputStream()
            .also { s ->
                doc.writeTo(s)
                doc.close()
            }
            .toByteArray()
    }

    private class Linea(val izq: String, val der: String, val tam: Float, val fuerte: Boolean)

    private fun PdfDocument.hoja(n: Int, l: List<Linea>) {
        val p = startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, n).create())
        val tinta = Paint(Paint.ANTI_ALIAS_FLAG)
        var y = MARGEN
        l.forEach { x ->
            y += x.tam + if (x.tam > 11f) 14f else 8f
            tinta.textSize = x.tam
            tinta.typeface = Typeface.create(Typeface.DEFAULT, if (x.fuerte) Typeface.BOLD else Typeface.NORMAL)
            tinta.textAlign = Paint.Align.RIGHT
            p.canvas.drawText(x.der, ANCHO - MARGEN, y, tinta)
            val cabe = ANCHO - 2 * MARGEN - tinta.measureText(x.der) - 12f
            tinta.textAlign = Paint.Align.LEFT
            val t = x.izq.take(tinta.breakText(x.izq, true, cabe, null))
            p.canvas.drawText(t, MARGEN, y, tinta)
        }
        finishPage(p)
    }

    private companion object {
        const val ANCHO = 612
        const val ALTO = 792
        const val MARGEN = 48f
        const val POR_HOJA = 32
    }
}
