package com.rutamall.nucleo.puntos

import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.datos.normalizado
import com.rutamall.nucleo.textos.txt
import java.security.MessageDigest
import java.time.LocalDate

/** Interpreta el texto que sale de la foto de una factura panameña (DGI / impresora fiscal / voucher). */
object LectorFactura {
    data class Datos(
        val totalCentavos: Long?,
        val candidatos: List<Long>,
        val fecha: LocalDate?,
        val numero: String?,
        val ruc: String?,
        val comercio: String?,
    )

    private val MONTO =
        Regex(
            """(?:B/\.?|USD|\$|S/)?\s*(\d{1,3}(?:[ ,.]\d{3})+[.,]\d{2}|\d{1,6}[.,]\d{2})(?!\d)""",
            RegexOption.IGNORE_CASE,
        )
    private val MALAS =
        listOf(
            "sub",
            "itbm",
            "impuesto",
            "descuento",
            "cambio",
            "vuelto",
            "efectivo",
            "recibido",
            "entregado",
            "exento",
            "gravable",
            "base",
            "ahorro",
            "propina",
            "saldo",
            "puntos",
            "total de art",
            "total art",
            "total item",
            "tasa",
        )

    /** La cámara a veces parte el número en dos: por eso acepta un segundo grupo. */
    private const val CIFRAS = """([0-9][0-9A-Z-]{2,24}(?: [0-9]{1,6}(?![0-9.,/:-]))?)"""
    private val NUMERO =
        Regex(
            """(?:FACTURA|FACT|COMPROBANTE|DOC(?:UMENTO)?|TICKET|RECIBO)[^0-9\n]{0,14}$CIFRAS""",
            RegexOption.IGNORE_CASE,
        )

    /** «Número: 0000012345», solo al inicio del renglón: así no se confunde con el del cliente o el de la caja. */
    private val NUMERO_SOLO = Regex("""^(?:N[UÚ]MERO|NRO|NO|N[°º])[\s.:#°º]{1,4}$CIFRAS""", RegexOption.IGNORE_CASE)

    fun leer(texto: String, hoy: LocalDate = LocalDate.now(ZONA_PANAMA)): Datos {
        val lineas = texto.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val todos = lineas.flatMap(::montos)
        val total = buscarTotal(lineas)
        val cand = (listOfNotNull(total) + todos.sortedDescending()).distinct().filter { it in 1..2_000_000 }.take(6)
        return Datos(
            total,
            cand,
            buscarFecha(texto, hoy.plusDays(1)),
            buscarNumero(lineas),
            Regex("""\b(\d{1,10}-\d{1,5}-\d{2,8})\b""").find(texto)?.value,
            lineas.firstOrNull { l ->
                l.count { it.isLetter() } >= 4 &&
                    !l.normalizado().startsWith("ruc") &&
                    !l.normalizado().contains("factura") &&
                    !l.normalizado().contains("dgi") &&
                    !l.normalizado().contains("comprobante")
            },
        )
    }

    fun montos(l: String): List<Long> = MONTO.findAll(l).mapNotNull { m -> centavos(m.groupValues[1]) }.toList()

    fun centavos(s: String): Long? {
        val limpio = s.replace(" ", "")
        val c = limpio.lastIndexOfAny(charArrayOf('.', ','))
        if (c < 0 || limpio.length - c != 3) return null
        val ent = limpio.substring(0, c).filter { it.isDigit() }
        return "$ent${limpio.substring(c + 1)}".toLongOrNull()
    }

    private fun buscarTotal(l: List<String>): Long? {
        val n = l.map { it.normalizado() }
        val hallados = ArrayList<Pair<Int, Long>>()
        for (i in l.indices) {
            val t = n[i].replace("t0tal", "total").replace("tota1", "total").replace("tolal", "total")
            if (!t.contains("total") && !t.contains("monto a pagar") && !t.contains("importe")) continue
            if (MALAS.any { t.contains(it) }) continue
            val prioridad =
                when {
                    t.contains("total a pagar") ||
                        t.contains("total pagado") ||
                        t.contains("gran total") ||
                        t.contains("total general") -> 0
                    t.trim() == "total" || t.startsWith("total") -> 1
                    else -> 2
                }
            // el monto puede venir en la misma línea o, si la foto separa columnas, en una de las siguientes
            val m =
                montos(l[i]).maxOrNull()
                    ?: (i + 1..minOf(i + 2, l.lastIndex)).firstNotNullOfOrNull { j ->
                        if (MALAS.any { n[j].contains(it) }) null else montos(l[j]).maxOrNull()
                    }
            if (m != null) hallados += prioridad to m
        }
        return hallados.minWithOrNull(compareBy({ it.first }, { -it.second }))?.second
    }

    private fun buscarFecha(t: String, hoy: LocalDate): LocalDate? {
        fun ok(a: Int, m: Int, d: Int) = runCatching {
            LocalDate.of(if (a < 100) 2000 + a else a, m, d)
        }
            .getOrNull()
            ?.takeIf { it.year in 2020..hoy.year && it <= hoy }
        Regex("""\b(20\d{2})[-/.](\d{1,2})[-/.](\d{1,2})\b""").findAll(t).forEach { m ->
            ok(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())?.let {
                return it
            }
        }
        Regex("""\b(\d{1,2})[-/.](\d{1,2})[-/.](20\d{2}|\d{2})\b""").findAll(t).forEach { m ->
            val (d, me, a) = m.destructured
            (ok(a.toInt(), me.toInt(), d.toInt()) ?: ok(a.toInt(), d.toInt(), me.toInt()))?.let {
                return it
            }
        }
        return null
    }

    private fun buscarNumero(l: List<String>): String? {
        Regex("""\bFE[0-9A-Z-]{20,}\b""").find(l.joinToString("\n"))?.let {
            return it.value
        } // CUFE de factura electrónica
        return l.firstNotNullOfOrNull { NUMERO.find(it) ?: NUMERO_SOLO.find(it) }?.groupValues?.get(1)?.replace(" ", "")
    }

    /** Huella para impedir registrar dos veces la misma factura. */
    fun huella(localId: String, centavos: Long, fecha: LocalDate, numero: String?): String {
        val base = numero?.takeIf { it.length >= 20 } ?: "$localId|$centavos|$fecha|${numero.orEmpty().uppercase()}"
        return MessageDigest.getInstance("SHA-256")
            .digest(base.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(32)
    }

    sealed interface Revision {
        data object Aprobada : Revision

        data class EnRevision(val motivo: String) : Revision

        data class Rechazada(val motivo: String) : Revision
    }

    /** Decide si la factura da puntos de una vez, queda en revisión o no aplica. */
    fun revisar(
        centavos: Long,
        fecha: LocalDate,
        leido: Datos?,
        hoy: LocalDate,
        comprasHoy: Int,
        regla: ReglaPuntos,
    ): Revision =
        when {
            centavos <= 0 -> Revision.Rechazada(txt(R.string.puntos_escribe_el_total))
            fecha > hoy -> Revision.Rechazada(txt(R.string.puntos_la_fecha_de_la_factura))
            fecha < hoy.minusDays(30) -> Revision.Rechazada(txt(R.string.puntos_solo_aceptamos_facturas_de_los))
            fecha.year < hoy.year -> Revision.Rechazada(txt(R.string.puntos_esta_compra_es_del_ano))
            comprasHoy >= regla.facturasPorDia ->
                Revision.Rechazada(txt(R.string.puntos_ya_registraste_facturas_hoy_vuelve, comprasHoy))
            leido == null || leido.candidatos.isEmpty() ->
                Revision.EnRevision(txt(R.string.puntos_no_pudimos_leer_el_total))
            centavos !in leido.candidatos -> Revision.EnRevision(txt(R.string.puntos_el_total_que_escribiste_no))
            leido.fecha != null && leido.fecha != fecha ->
                Revision.EnRevision(txt(R.string.puntos_la_fecha_no_coincide_con))
            !regla.autoAprobar -> Revision.EnRevision(txt(R.string.puntos_el_local_la_confirma_antes))
            centavos > regla.revisarDesdeCentavos ->
                Revision.EnRevision(
                    txt(R.string.puntos_las_compras_de_mas_de, dolaresCortos(regla.revisarDesdeCentavos))
                )
            else -> Revision.Aprobada
        }
}
