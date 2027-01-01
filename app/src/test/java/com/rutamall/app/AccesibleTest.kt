package com.rutamall.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import com.rutamall.nucleo.rutas.Lugar
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.robolectric.RuntimeEnvironment

/** Con la letra al doble nada se corta, todo lo que se toca mide 48 dp o más y tiene un nombre que se pueda leer. */
class AccesibleTest : Pantallas() {
    private val fallas = mutableSetOf<String>()

    @Before
    fun letraGrande() {
        RuntimeEnvironment.setFontScale(2f)
    }

    private fun nodos(m: SemanticsMatcher, suelto: Boolean) = r.onAllNodes(m, suelto).fetchSemanticsNodes()

    private fun SemanticsNode.nombre(): String =
        config.getOrNull(SemanticsProperties.Text)?.joinToString()
            ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            ?: ""

    private fun TextLayoutResult.cortado() =
        didOverflowHeight || (0 until lineCount).any { isLineEllipsized(it) } || multiParagraph.height > size.height + 2

    private fun revisa(pantalla: String) {
        r.waitForIdle()
        foto("grande_$pantalla")
        val d = r.density.density
        val alto = r.activity.window.decorView.height
        for (n in nodos(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), true)) {
            val l = mutableListOf<TextLayoutResult>()
            n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(l)
            if (l.any { it.cortado() }) fallas += "$pantalla: se corta «${n.nombre()}»"
        }
        for (n in nodos(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick), false)) {
            val b = n.touchBoundsInRoot
            // lo que queda a medias bajo el borde de una lista no se mide
            val v = n.boundsInRoot
            val entero = v.bottom < alto - 1 && v.height > n.size.height - 2 && v.width > n.size.width - 2
            if (entero && (b.width / d < 47.5 || b.height / d < 47.5))
                fallas += "$pantalla: «${n.nombre()}» mide ${(b.width / d).toInt()} x ${(b.height / d).toInt()} dp"
            val campo = n.config.contains(SemanticsProperties.EditableText)
            if (n.nombre().isBlank() && !campo) fallas += "$pantalla: un botón sin nombre en $b"
        }
    }

    private fun baja() {
        r.onAllNodes(hasScrollToNodeAction())[0].performTouchInput { swipeUp(durationMillis = 300) }
    }

    private fun termina() = assertEquals(fallas.joinToString("\n"), 0, fallas.size)

    @Test
    fun `inicio buscar y mapa`() {
        abre("metromall")
        oferta("o", local("Tacontento").id, "metromall")
        espera { hay("15 % en tacos") || hay("Baños") }
        revisa("inicio")
        baja()
        revisa("inicio_abajo")
        ir("buscar")
        revisa("buscar")
        r.runOnUiThread { nav.popBackStack() }
        r.onNodeWithText("Mapa").performClick()
        revisa("mapa")
        ir("auto")
        revisa("auto")
        termina()
    }

    @Test
    fun `ficha y ruta`() {
        abre("altaplaza")
        val l = local("Cinépolis")
        oferta("o", l.id, "altaplaza")
        ir("local/${l.id}")
        revisa("ficha")
        baja()
        revisa("ficha_abajo")
        ir("ruta/${l.id}")
        espera { hay("¿Dónde estás?") }
        revisa("origen")
        r.runOnUiThread { z.malls.origen = Lugar.de(local("Bershka")) }
        espera { hay("Siguiente") }
        revisa("ruta")
        r.onNodeWithTag("mas-ruta").performClick()
        revisa("ruta_pasos")
        termina()
    }

    @Test
    fun `cuenta puntos y ajustes`() {
        abre()
        puntos(25_300)
        ir("cuenta")
        espera { hay("25,300") }
        revisa("cuenta")
        for (p in listOf("puntos", "facturas", "factura", "favoritos", "ajustes", "comercio")) {
            ir(p)
            revisa(p)
        }
        r.runOnUiThread { z.cuentas.salir() }
        ir("acceso/ENTRAR")
        revisa("acceso")
        termina()
    }

    @Test
    fun bienvenida() {
        abre(mall = null, sesion = false)
        revisa("bienvenida")
        termina()
    }
}
