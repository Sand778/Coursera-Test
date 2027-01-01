package com.rutamall.app

import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.rutamall.nucleo.rutas.Lugar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** La app como sale hoy: sin servidor y sin cuenta. */
class InvitadoTest : Pantallas(conTodo = false) {
    private var toques = 0

    private fun toca(tag: String) {
        toques++
        r.onNodeWithTag(tag).performClick()
        r.waitForIdle()
    }

    @Test
    fun `sin cuenta se llega a la ruta en cuatro toques`() {
        abre(mall = null)
        foto("01_bienvenida")
        toca("mall-metromall")
        espera { z.malls.abierto.value?.mall?.id == "metromall" }
        r.waitForIdle()
        foto("02_inicio")
        toca("buscar")
        r.onNodeWithTag("campo-buscar").performTextInput("contento")
        espera { hay("Tacontento") }
        foto("03_buscar")
        toques++
        r.onNodeWithContentDescription("Cómo llegar a Tacontento", substring = true).performClick()
        espera { hay("¿Dónde estás?") }
        foto("04_origen")
        val entrada = z.malls.abierto.value!!.mall.servicios.first { it.kind == "exit" }
        r.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText(entrada.name))
        toques++
        r.onAllNodesWithText(entrada.name)[0].performClick()
        espera { hay("Siguiente") }
        foto("05_ruta")
        assertTrue("usó $toques toques", toques <= 4)
    }

    @Test
    fun `sin servidor no aparece lo que necesita compartir datos`() {
        abre("metromall")
        assertFalse(hay("Ofertas"))
        ir("local/${local("Tacontento").id}")
        espera { hay("Cómo llegar") }
        foto("06_ficha_invitado")
        for (t in listOf("Opiniones", "Precios", "Registrar compra", "Próximamente")) assertFalse(t, hay(t))
        r.runOnUiThread { nav.popBackStack() }
        r.waitForIdle()
        r.onNodeWithText("Mi cuenta").performClick()
        r.waitForIdle()
        foto("07_cuenta_invitado")
        for (t in listOf("Entrar", "Mis puntos", "Tengo un local", "facturas")) assertFalse(t, hay(t))
        assertTrue(hay("Favoritos") && hay("Ajustes"))
    }

    @Test
    fun `guarda favoritos sin cuenta`() {
        abre("metromall")
        val l = local("Tacontento")
        ir("local/${l.id}")
        r.onNodeWithTag("favorito").performClick()
        espera { runBlocking { z.favoritos.lista.first() }.any { it.localId == l.id } }
        r.runOnUiThread { nav.popBackStack() }
        r.waitForIdle()
        r.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText("Tus favoritos"))
        ir("favoritos")
        espera { hay(l.name) }
        foto("08_favoritos")
        r.onNodeWithContentDescription("Volver").performClick()
        r.waitForIdle()
        ir("ajustes")
        foto("09_ajustes")
    }

    @Test
    fun `las cuatro pantallas principales en oscuro`() {
        abre("altaplaza", oscuro = true)
        foto("02_inicio_oscuro")
        r.onAllNodes(hasScrollToNodeAction())[0].performTouchInput { swipeUp(durationMillis = 400) }
        foto("02b_inicio_abajo_oscuro")
        r.onNodeWithText("Mapa").performClick()
        foto("10_mapa_oscuro")
        val l = local("Cinépolis")
        ir("local/${l.id}")
        foto("06_ficha_oscuro")
        r.runOnUiThread { z.malls.origen = Lugar.de(local("Bershka")) }
        ir("ruta/${l.id}")
        espera { hay("Siguiente") }
        foto("05_ruta_oscuro")
        assertEquals("altaplaza", z.malls.abierto.value!!.mall.id)
    }
}
