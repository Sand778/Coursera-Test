package com.minerobtc.android.core

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Formatos de números y tiempos en español (coma decimal, punto de miles). */
object Format {
    val LOCALE: Locale = Locale.forLanguageTag("es-ES")
    private val SYMBOLS = DecimalFormatSymbols(LOCALE).apply {
        decimalSeparator = ','
        groupingSeparator = '.'
    }

    private fun pattern(p: String) = DecimalFormat(p, SYMBOLS).apply { isGroupingUsed = true; groupingSize = 3 }

    fun integer(value: Double): String = pattern("#,##0").format(value)
    fun integer(value: Long): String = pattern("#,##0").format(value)
    fun decimal(value: Double, digits: Int = 2): String =
        pattern("#,##0" + if (digits > 0) "." + "0".repeat(digits) else "").format(value)

    fun hashrate(value: Double): String {
        if (value <= 0.0) return "0 H/s"
        val units = arrayOf("H/s", "kH/s", "MH/s", "GH/s", "TH/s", "PH/s", "EH/s", "ZH/s")
        var v = value.coerceAtLeast(0.0)
        var i = 0
        while (v >= 1000 && i < units.size - 1) {
            v /= 1000; i++
        }
        return "${decimal(v, 2)}\u00A0${units[i]}"
    }

    /** Versión corta para espacios pequeños: "1,3 mil M", "412 k". */
    fun compact(value: Double): String {
        val a = abs(value)
        return when {
            a < 1e4 -> integer(value)
            a < 1e6 -> "${decimal(value / 1e3, if (a < 1e5) 1 else 0)}\u00A0mil"
            a < 1e9 -> "${decimal(value / 1e6, 1)}\u00A0M"
            a < 1e12 -> "${decimal(value / 1e9, 1)}\u00A0mil\u00A0M"
            else -> "${decimal(value / 1e12, 1)}\u00A0billones"
        }
    }

    /** Números grandes en palabras: "1,2 mil millones". */
    fun bigNumber(value: Double): String {
        val a = abs(value)
        return when {
            a < 1e3 -> decimal(value, if (a < 10 && a != Math.floor(a)) 2 else 0)
            a < 1e6 -> integer(value)
            a < 1e9 -> "${decimal(value / 1e6, 1)} millones"
            a < 1e12 -> "${decimal(value / 1e9, 1)} mil millones"
            a < 1e18 -> "${decimal(value / 1e12, 1)} billones"
            else -> String.format(LOCALE, "%.2e", value)
        }
    }

    /** Dificultades: muy pequeñas o muy grandes en notación compacta. */
    fun difficulty(value: Double?): String {
        if (value == null || value.isNaN()) return "—"
        if (value.isInfinite()) return "∞"
        return when {
            value == 0.0 -> "0"
            value < 0.001 -> String.format(LOCALE, "%.2e", value).replace("e-0", "e-")
            value < 1000 -> decimal(value, if (value < 1) 4 else 2)
            else -> bigNumber(value)
        }
    }

    fun money(value: Double, currency: String): String {
        val a = abs(value)
        if (a > 0 && a < 0.005) return if (currency == "EUR") "menos de 1 céntimo" else "menos de 1 centavo"
        val sign = if (value < 0) "-" else ""
        val text = decimal(a, 2)
        return if (currency == "EUR") "$sign$text\u00A0€" else "$sign$$text"
    }

    fun percent(probability: Double): String {
        val p = probability * 100
        return when {
            p == 0.0 -> "0 %"
            p < 1e-6 -> String.format(LOCALE, "%.2e %%", p)
            p < 0.01 -> "${decimal(p, 6)} %"
            else -> "${decimal(p, 2)} %"
        }
    }

    /** "Una entre N": la forma más intuitiva de mostrar probabilidades minúsculas. */
    fun oneIn(probability: Double): String =
        if (probability <= 0) "nunca" else "1 entre ${bigNumber(1 / probability)}"

    fun duration(seconds: Double): String {
        val s = seconds.toLong().coerceAtLeast(0)
        val d = s / 86_400
        val h = (s % 86_400) / 3600
        val m = (s % 3600) / 60
        return when {
            d > 0 -> "$d d $h h"
            h > 0 -> "$h h $m min"
            m > 0 -> "$m min ${s % 60} s"
            else -> "${s % 60} s"
        }
    }

    fun years(years: Double): String = when {
        years.isInfinite() || years.isNaN() -> "nunca"
        years < 1.0 / 365 -> "${decimal(years * 365 * 24, 1)} horas"
        years < 1 -> "${integer(years * 365)} días"
        years < 1_000 -> "${integer(years)} años"
        years < 1e6 -> "${integer(years / 1e3)} mil años"
        years < 1e9 -> "${decimal(years / 1e6, 1)} millones de años"
        years < 1e12 -> "${decimal(years / 1e9, 1)} mil millones de años"
        else -> "${decimal(years / 1e12, 1)} billones de años"
    }

    fun time(millis: Long): String = SimpleDateFormat("HH:mm:ss", LOCALE).format(Date(millis))
    fun dateTime(millis: Long): String = SimpleDateFormat("d MMM yyyy, HH:mm", LOCALE).format(Date(millis))

    fun ago(millis: Long?, now: Long = System.currentTimeMillis()): String {
        if (millis == null) return "nunca"
        val s = ((now - millis) / 1000).coerceAtLeast(0)
        return when {
            s < 5 -> "ahora mismo"
            s < 60 -> "hace $s s"
            s < 3600 -> "hace ${s / 60} min"
            s < 86_400 -> "hace ${s / 3600} h"
            else -> "hace ${s / 86_400} d"
        }
    }
}
