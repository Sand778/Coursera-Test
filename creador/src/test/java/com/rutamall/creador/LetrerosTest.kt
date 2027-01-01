package com.rutamall.creador

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.rutamall.creador.oficina.Letreros
import com.rutamall.nucleo.rutas.Aqui
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LetrerosTest : Pantallas() {
    private fun mall(id: String) = runBlocking { t.mapas.mall(id) }

    /** Dibuja la hoja como saldría de la impresora a 150 puntos por pulgada, algo torcida, y lee el código. */
    private fun lee(l: Letreros, i: Int): String {
        val escala = 150 / 72f
        val b = Bitmap.createBitmap((612 * escala).toInt(), (792 * escala).toInt(), Bitmap.Config.ARGB_8888)
        val k = Canvas(b)
        k.setMatrix(
            Matrix().apply {
                postScale(escala, escala)
                postRotate(4f, b.width / 2f, b.height / 2f)
            }
        )
        l.dibuja(k, l.lista[i])
        if (i == 0)
            File("build/capturas")
                .apply { mkdirs() }
                .resolve("letrero.png")
                .outputStream()
                .use {
                    b.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        val foto = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(b.width, b.height, px)))
        return QRCodeReader().decode(foto, mapOf(DecodeHintType.TRY_HARDER to true)).text
    }

    @Test
    fun el_codigo_impreso_lleva_al_mismo_punto_en_los_cinco_malls() {
        for (id in listOf("albrook", "metromall", "multiplaza", "altaplaza", "soho")) {
            val m = mall(id)
            val tipos = setOf("exit", "elevator", "escalator", "stairs")
            val l = Letreros(m, "")
            assertEquals(m.servicios.count { it.kind in tipos }, l.lista.size)
            l.lista.indices.forEach { i ->
                assertEquals(l.lista[i].punto, assertLeido(lee(l, i)).en(m))
            }
        }
    }

    private fun assertLeido(texto: String): Aqui {
        assertTrue(texto, texto.startsWith("rutamall://aqui?"))
        val a = Aqui.de(texto)
        assertNotNull(texto, a)
        return a!!
    }

    @Test
    fun con_dominio_el_codigo_abre_la_web() {
        val l = Letreros(mall("soho"), "https://ejemplo.com/web/")
        assertEquals("https://ejemplo.com/web/?m=soho&p=${l.lista[0].punto.id}", lee(l, 0))
        assertTrue(l.conDominio)
        assertFalse(Letreros(mall("soho"), "").conDominio)
    }

    @Test
    fun el_archivo_dice_de_donde_es() {
        val l = Letreros(mall("albrook"), "")
        assertEquals("letreros-albrook.pdf", l.nombreArchivo(l.lista))
        assertEquals("letreros-albrook-exit-1-1.pdf", l.nombreArchivo(l.lista.filter { it.punto.id == "exit-1-1" }))
    }

    @Test
    fun la_pantalla_dice_lo_que_falta_antes_de_imprimir() {
        abre("mall/metromall")
        toca("Letreros «Usted está aquí»")
        veo("Imprimir los 22")
        veo("Aún no hay dirección web")
        veo("posición aproximada")
        foto("letreros")
        assertFalse(hay("apagada para el público"))
    }
}
