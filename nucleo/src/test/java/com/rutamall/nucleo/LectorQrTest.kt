package com.rutamall.nucleo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.graphics.asAndroidBitmap
import com.rutamall.nucleo.rutas.Aqui
import com.rutamall.nucleo.ui.comun.codigoQr
import com.rutamall.nucleo.ui.comun.leerQr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Fotos simuladas de un código: algo torcidas, con ruido y con adornos alrededor. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LectorQrTest {
    private fun foto(texto: String, giro: Float, anillos: Boolean): Bitmap {
        val b = Bitmap.createBitmap(700, 900, Bitmap.Config.ARGB_8888)
        val k = Canvas(b)
        k.drawColor(Color.rgb(225, 220, 210))
        k.rotate(giro, 350f, 450f)
        if (anillos) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
            p.strokeWidth = 10f
            for (r in listOf(18f, 38f, 58f, 78f)) k.drawRoundRect(
                RectF(560 - r, 120 - r, 560 + r, 120 + r),
                30f,
                30f,
                p,
            )
        }
        k.drawBitmap(codigoQr(texto, 420).asAndroidBitmap(), 140f, 300f, null)
        return b
    }

    private val textos = (1..30).map { Aqui("metromall", "escalator-${it % 3}-$it").enlace("") } + "K7PW-3MQX"

    @Test
    fun `lee el codigo aunque la foto salga torcida`() {
        for (giro in listOf(0f, 2f, 8f, 20f)) textos.forEach { assertEquals(it, leerQr(foto(it, giro, false))) }
    }

    @Test
    fun `lee el codigo aunque tenga adornos redondos al lado`() {
        for (giro in listOf(0f, 5f)) textos.forEach { assertEquals(it, leerQr(foto(it, giro, true))) }
    }

    @Test
    fun `sin codigo no inventa nada`() {
        val b = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        b.eraseColor(Color.WHITE)
        assertNull(leerQr(b))
    }
}
