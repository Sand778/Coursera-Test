package com.rutamall.nucleo

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.rutamall.nucleo.ui.mapa.Camara
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CamaraTest {
    private val cam =
        Camara().apply {
            tam = Size(720f, 1500f)
            zoom = 2.0
            limites = Rect(-100f, -300f, 100f, 300f)
        }

    @Test
    fun `por mucho que se arrastre, el edificio sigue a la vista`() {
        repeat(40) { cam.mueve(Offset(300f, 700f), Offset(200f, 600f), 1f, 0f) }
        assertTrue("${cam.cx}, ${cam.cy}", cam.cx in -100.0..100.0 && cam.cy in -300.0..300.0)
    }

    @Test
    fun `al acercar, el punto entre los dedos no se mueve`() {
        val dedos = Offset(300f, 700f)
        val antes = cam.aMetros(dedos)
        cam.mueve(dedos, Offset.Zero, 1.8f, 20f)
        val despues = cam.aMetros(dedos)
        assertEquals(antes.x, despues.x, .001)
        assertEquals(antes.y, despues.y, .001)
    }
}
