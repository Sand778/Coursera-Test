package app.inversia.ui

import app.inversia.core.Crypto
import app.inversia.core.Market
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.abs

/** Formato de dinero y fechas usado en toda la app: $1,234.56 y signos explícitos. */
object Format {
    private val es = Locale.forLanguageTag("es")
    private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", es)
    private val monthFormat = DateTimeFormatter.ofPattern("MMM yyyy", es)
    private val timeFormat = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM, h:mm a", es)
    private const val MINUS = "−"

    fun usd(value: BigDecimal): String {
        val v = value.setScale(2, RoundingMode.HALF_UP)
        val text = "$" + String.format(Locale.US, "%,.2f", v.abs())
        return if (v.signum() < 0) MINUS + text else text
    }

    fun usd(value: Double): String = usd(BigDecimal.valueOf(value))

    /** Para rangos estimados: sin centavos desde $50 invertidos ([scale]), porque serían falsa precisión. */
    fun usdRough(value: Double, scale: Double = value): String {
        val digits = if (abs(scale) >= 50) 0 else 2
        val text = "$" + String.format(Locale.US, "%,.${digits}f", abs(value))
        return if (value < 0) MINUS + text else text
    }

    fun usdSigned(value: BigDecimal): String = if (value.signum() > 0) "+" + usd(value) else usd(value)

    fun pct(value: Double, digits: Int = 0): String =
        (if (value < 0) MINUS else "") + String.format(Locale.US, "%.${digits}f", abs(value * 100)) + " %"

    fun pctSigned(value: Double): String {
        val rounded = Math.round(value * 1000) / 10.0
        val text = String.format(Locale.US, "%.1f", abs(rounded)) + " %"
        return when {
            rounded > 0 -> "+$text"
            rounded < 0 -> MINUS + text
            else -> text
        }
    }

    /** Precio de una unidad: las monedas de centavos necesitan más decimales. */
    fun price(value: Double): String =
        if (value > 0 && value < 1) "$" + String.format(Locale.US, "%.4f", value) else usd(value)

    /** Cómo se lee un activo: «BTC/USD» se muestra como «BTC». */
    fun symbol(symbol: String): String = Crypto.code(symbol)

    fun units(symbol: String, qty: BigDecimal): String =
        if (Market.of(symbol) == Market.BOLSA) shares(qty)
        else qty.setScale(8, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + " " + Crypto.code(symbol)

    fun shares(value: BigDecimal): String =
        value.setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().let {
            if (it == "1") "1 acción" else "$it acciones"
        }

    fun day(epochSeconds: Long): String =
        Instant.ofEpochSecond(epochSeconds).atOffset(ZoneOffset.UTC).format(dayFormat)

    fun month(epochSeconds: Long): String =
        Instant.ofEpochSecond(epochSeconds).atOffset(ZoneOffset.UTC).format(monthFormat)

    fun isoDay(iso: String): String = parse(iso)?.format(dayFormat).orEmpty()

    /** Hora de apertura del mercado en la zona horaria del teléfono. */
    fun isoMoment(iso: String): String? = parse(iso)?.format(timeFormat)

    fun millisDay(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dayFormat)

    private fun parse(iso: String) = try {
        OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
    } catch (_: DateTimeParseException) {
        null
    }
}
