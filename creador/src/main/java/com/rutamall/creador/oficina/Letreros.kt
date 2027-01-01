package com.rutamall.creador.oficina

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.graphics.asAndroidBitmap
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Servicio
import com.rutamall.nucleo.rutas.Aqui
import com.rutamall.nucleo.ui.comun.codigoQr
import java.io.ByteArrayOutputStream
import kotlin.math.hypot

/** Un punto que puede llevar letrero. `junto` distingue, por ejemplo, doce escaleras con el mismo nombre. */
data class Letrero(val punto: Servicio, val piso: String, val junto: String?)

/** Los letreros «Usted está aquí» de un mall: una hoja carta por entrada, elevador y escalera. */
class Letreros(private val mall: Mall, private val urlBase: String) {
    val lista: List<Letrero> =
        mall.servicios
            .filter { it.kind in TIPOS && it.id.isNotEmpty() }
            .sortedWith(compareBy({ TIPOS.indexOf(it.kind) }, { it.piso }, { it.id }))
            .map { Letrero(it, mall.nombrePiso(it.piso), vecino(it)) }

    /** Sin dominio, el código solo lo entiende la app. */
    val conDominio = urlBase.isNotEmpty()

    fun enlace(s: Servicio) = Aqui(mall.id, s.id).enlace(urlBase)

    fun nombreArchivo(l: List<Letrero>): String {
        val cual = l.singleOrNull()?.let { "-${it.punto.id}" }.orEmpty()
        return "letreros-${mall.id}$cual.pdf"
    }

    fun pdf(l: List<Letrero>): ByteArray {
        val doc = PdfDocument()
        l.forEachIndexed { i, x ->
            val p = doc.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, i + 1).create())
            dibuja(p.canvas, x)
            doc.finishPage(p)
        }
        return ByteArrayOutputStream()
            .also { s ->
                doc.writeTo(s)
                doc.close()
            }
            .toByteArray()
    }

    /** Una hoja de 612 × 792 puntos. */
    internal fun dibuja(k: Canvas, l: Letrero) {
        k.drawColor(Color.WHITE)
        val tinta = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TINTA }
        k.drawRect(0f, 0f, ANCHO.toFloat(), FRANJA, tinta)
        franjas(k)
        tinta.color = Color.WHITE
        tinta.escribe(k, "Usted está aquí", 88f, 46f, MARGEN, ANCHO - 170f)
        tinta.color = SOL
        tinta.escribe(k, mall.name, 126f, 22f, MARGEN, ANCHO - 170f)
        tinta.color = TINTA
        tinta.textAlign = Paint.Align.CENTER
        tinta.escribe(k, l.punto.name, 216f, 32f)
        tinta.escribe(k, l.piso, 246f, 20f, fuerte = false)
        val x = (ANCHO - LADO) / 2
        val qr = codigoQr(enlace(l.punto), 1000).asAndroidBitmap()
        k.drawBitmap(qr, null, RectF(x, 262f, x + LADO, 262f + LADO), null)
        tinta.escribe(k, "¿A dónde quieres ir?", 686f, 28f)
        val como = if (conDominio) "Apunta la cámara de tu teléfono al código." else "Léelo con la app RutaMall+."
        tinta.escribe(k, como, 714f, 18f, fuerte = false)
        tinta.color = GRIS
        val donde = listOfNotNull(l.junto?.let { "Poner junto a $it" }, l.punto.id).joinToString(" · ")
        tinta.escribe(k, donde, 766f, 10f, fuerte = false)
    }

    /** Escribe en una línea; si no cabe, achica la letra hasta que quepa. */
    private fun Paint.escribe(
        k: Canvas,
        t: String,
        y: Float,
        tam: Float,
        x: Float = ANCHO / 2f,
        cabe: Float = ANCHO - 2 * MARGEN,
        fuerte: Boolean = true,
    ) {
        typeface = Typeface.create(Typeface.DEFAULT, if (fuerte) Typeface.BOLD else Typeface.NORMAL)
        textSize = tam
        val w = measureText(t)
        if (w > cabe) textSize = tam * cabe / w
        k.drawText(t, x, y, this)
    }

    /** Franjas y no los anillos de la app: un lector de QR los confunde con las esquinas del código. */
    private fun franjas(k: Canvas) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        COLORES.forEachIndexed { i, c ->
            p.color = c
            k.drawRect(ANCHO - 96f + i * 32f, 0f, ANCHO - 64f + i * 32f, FRANJA, p)
        }
    }

    /** El local más cercano en el mismo piso, para saber cuál de las escaleras es. */
    private fun vecino(s: Servicio): String? {
        val cerca = mall.locales.filter { it.piso == s.piso && !it.kiosk }.minByOrNull { hypot(it.x - s.x, it.y - s.y) }
        return cerca?.takeIf { hypot(it.x - s.x, it.y - s.y) < CERCA }?.name
    }

    private companion object {
        val TIPOS = listOf("exit", "elevator", "escalator", "stairs")
        const val ANCHO = 612
        const val ALTO = 792
        const val MARGEN = 48f
        const val FRANJA = 164f
        const val LADO = 380f
        const val CERCA = 40.0
        val TINTA = Color.rgb(0x10, 0x1B, 0x3B)
        val SOL = Color.rgb(0xFF, 0xC5, 0x31)
        val GRIS = Color.rgb(0x5A, 0x66, 0x85)
        val COLORES = listOf(Color.rgb(0xFF, 0x5A, 0x4E), SOL, Color.rgb(0x19, 0xC5, 0xB4))
    }
}
