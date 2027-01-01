package com.rutamall.creador

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.github.takahirom.roborazzi.captureRoboImage
import com.rutamall.creador.oficina.Rol
import com.rutamall.creador.pantallas.Creador
import com.rutamall.nucleo.ui.tema.TemaRutaMall
import org.junit.Rule
import org.robolectric.shadows.ShadowLooper

/** Abre el Creador completo. Con -Proborazzi.test.record=true guarda capturas en creador/build/capturas. */
abstract class Pantallas : Maqueta() {
    @get:Rule val r = createAndroidComposeRule<ComponentActivity>()
    protected lateinit var nav: NavHostController

    protected fun abre(ruta: String = "hoy", oscuro: Boolean = false, letra: Float = 1f, rol: Rol = Rol.DUENO) {
        r.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, letra)) {
                TemaRutaMall(oscuro) {
                    nav = rememberNavController()
                    Creador(t, rol, nav)
                }
            }
        }
        r.waitForIdle()
        if (ruta != "hoy") ir(ruta)
    }

    protected fun ir(ruta: String) {
        r.runOnUiThread { nav.navigate(ruta) }
        r.waitForIdle()
    }

    protected fun hay(t: String) =
        r.onAllNodes(hasText(t, substring = true, ignoreCase = true)).fetchSemanticsNodes().isNotEmpty()

    protected fun veo(t: String) =
        r.waitUntil("no aparece «$t»", 6_000) {
            ShadowLooper.idleMainLooper()
            hay(t)
        }

    protected fun toca(t: String) {
        veo(t)
        r.onAllNodes(hasText(t) and hasClickAction())[0].performClick()
        r.waitForIdle()
    }

    /** Baja por la lista hasta encontrarlo. */
    protected fun busca(t: String) {
        r.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText(t, substring = true))
        r.waitForIdle()
    }

    protected fun escribe(campo: String, t: String) {
        val cual = hasText(campo, substring = true) and hasSetTextAction()
        r.waitUntil("no aparece el campo «$campo»", 6_000) {
            ShadowLooper.idleMainLooper()
            r.onAllNodes(cual).fetchSemanticsNodes().isNotEmpty()
        }
        r.onAllNodes(cual)[0].performTextReplacement(t)
        r.waitForIdle()
    }

    protected fun foto(n: String) {
        r.waitForIdle()
        r.mainClock.advanceTimeBy(1_200)
        r.waitForIdle()
        r.onAllNodes(isRoot())[0].captureRoboImage("build/capturas/$n.png")
    }
}
