package com.rutamall.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.tema.TemaRutaMall
import java.time.LocalDate
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Recorre la app como una persona. Con -Proborazzi.test.record=true guarda capturas en app/build/capturas. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, qualifiers = "es-rPA-w400dp-h860dp-xhdpi")
abstract class Pantallas {
    @get:Rule val r = createAndroidComposeRule<ComponentActivity>()
    protected val c = ApplicationProvider.getApplicationContext<android.app.Application>()
    protected val db = BaseDatos.memoria(c)
    protected val z = Piezas(c, db)
    protected lateinit var e: Estado
    protected lateinit var nav: NavHostController

    /**
     * Primero se detienen las consultas de la pantalla y se espera a que terminen; después se cierra la base. Se espera
     * atendiendo el hilo principal, porque algunas consultas lo necesitan para terminar de cancelarse.
     */
    @After
    fun cierra() {
        if (::e.isInitialized) {
            val trabajo = e.viewModelScope.coroutineContext.job
            trabajo.cancel()
            val limite = System.nanoTime() + 10_000_000_000
            while (!trabajo.isCompleted && System.nanoTime() < limite) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                Thread.sleep(5)
            }
            assertTrue("las consultas no terminaron", trabajo.isCompleted)
        }
        db.close()
    }

    protected fun abre(
        mall: String = "albrook",
        oscuro: Boolean = false,
        sesion: Boolean = true,
        demo: Boolean = false,
    ) {
        z.ajustes.cambia { Preferencias(mallId = mall, sesion = if (sesion) "u" else null, demo = demo) }
        if (sesion) runBlocking { db.q().guarda(Usuario("u", "Mariela", "mariela@correo.com", color = 1, creado = 0)) }
        e = Estado(c, z)
        r.setContent {
            TemaRutaMall(oscuro) {
                nav = rememberNavController()
                Principal(e, nav = nav)
            }
        }
        if (sesion) {
            espera { e.abierto.value?.mall?.id == mall }
            if (demo) espera { e.promos.value.isNotEmpty() }
        }
        r.waitForIdle()
    }

    protected fun espera(f: () -> Boolean) =
        r.waitUntil(15_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            f()
        }

    protected fun ir(ruta: String) {
        r.runOnUiThread { nav.navigate(ruta) }
        r.waitForIdle()
    }

    protected fun foto(n: String) {
        r.waitForIdle()
        r.mainClock.advanceTimeBy(1200)
        r.waitForIdle()
        r.onAllNodes(isRoot())[0].captureRoboImage("build/capturas/$n.png")
    }

    protected fun hay(t: String) =
        r.onAllNodes(hasText(t, substring = true, ignoreCase = true)).fetchSemanticsNodes().isNotEmpty()

    protected fun local(n: String) =
        e.abierto.value!!.mall.locales.first { it.name.normalizado().contains(n.normalizado()) }

    protected fun puntos(n: Long, id: String = "m") = runBlocking {
        db.q()
            .guarda(Movimiento(id, "u", n, "${LocalDate.now(ZONA_PANAMA).year}-01-05T10:00:00", "COMPRA", "Tacontento"))
    }
}

class AccesoTest : Pantallas() {
    @Test
    fun `crear cuenta exige datos validos y entra a la app`() {
        abre(sesion = false)
        foto("01_acceso")
        r.onNodeWithTag("enviar").performScrollTo().performClick()
        espera { hay("al menos 3") }
        r.onNodeWithTag("usuario").performScrollTo().performTextInput("Mariela")
        r.onNodeWithTag("correo").performScrollTo().performTextInput("mariela@correo.com")
        r.onNodeWithTag("clave").performScrollTo().performTextInput("clave1234")
        r.onNodeWithTag("enviar").performScrollTo().performClick()
        espera { hay("Hola") || hay("quieres llegar") }
        assertNotNull(z.ajustes.valor.value.sesion)
    }

    @Test
    fun `google sin servidor lo explica`() {
        abre(sesion = false)
        r.onNodeWithText("Google").performScrollTo().performClick()
        espera { hay("todavía no está conectado") }
    }
}

class InicioTest : Pantallas() {
    @Test
    fun inicio() {
        abre(demo = true)
        puntos(12_480)
        espera { e.puntos.value == 12_480L }
        foto("02_inicio")
        r.onAllNodes(hasScrollAction())[0].performTouchInput { swipeUp(durationMillis = 400) }
        foto("02b_inicio_abajo")
    }

    @Test
    fun oscuro() {
        abre(oscuro = true)
        foto("02c_inicio_oscuro")
    }

    @Test
    fun `buscar contento en metromall`() {
        abre("metromall")
        r.onNodeWithTag("buscar").performClick()
        r.onNodeWithTag("campo-buscar").performTextInput("contento")
        espera { hay("Tacontento") }
        foto("03_buscar")
        r.onAllNodes(hasText("Tacontento", substring = true))[0].performClick()
        espera { hay("Cómo llegar") }
        foto("04_local")
        r.onNodeWithTag("como-llegar").performClick()
        espera { hay("Iniciar") }
        foto("05_ruta_contento")
        assertTrue(hay("min"))
    }

    @Test
    fun promos() {
        abre(demo = true)
        r.onNodeWithText("Promos").performClick()
        foto("06_promos")
    }

    @Test
    fun `promos vacias`() {
        abre("soho")
        r.onNodeWithText("Promos").performClick()
        foto("06b_promos_vacias")
        assertTrue(hay("Todavía no hay promociones"))
    }
}

class MapaTest : Pantallas() {
    @Test
    fun `mapas de los cinco malls`() {
        abre()
        r.onNodeWithText("Mapa").performClick()
        foto("07_mapa_albrook")
        for (m in listOf("metromall", "multiplaza", "altaplaza", "soho")) {
            r.runOnUiThread { e.abrirMall(m) }
            espera { e.abierto.value?.mall?.id == m }
            foto("07_mapa_$m")
        }
    }

    @Test
    fun `tienda elegida y banos`() {
        abre()
        r.runOnUiThread { e.localPedido = local("Panafoto").id }
        r.onNodeWithText("Mapa").performClick()
        foto("08_mapa_local")
        assertTrue(hay("Panafoto"))
        r.runOnUiThread { e.servicioPedido = "wc" }
        foto("08b_mapa_banos")
        assertTrue(hay("Baños"))
    }

    @Test
    fun oscuro() {
        abre(oscuro = true)
        r.onNodeWithText("Mapa").performClick()
        foto("07_mapa_oscuro")
    }
}

class RutaTest : Pantallas() {
    @Test
    fun `navegar paso a paso hasta cinepolis de altaplaza`() {
        abre("altaplaza")
        val l = local("Cinépolis")
        ir("ruta/${l.id}")
        foto("09_ruta")
        r.onNodeWithText("Ver pasos").performClick()
        foto("09b_pasos")
        r.onNodeWithTag("iniciar").performClick()
        foto("10_navegando")
        var n = 0
        while (!hay("Llegaste") && n++ < 60) {
            r.onNodeWithTag("siguiente").performClick()
            r.waitForIdle()
            if (n == 2) foto("10b_navegando")
        }
        assertTrue("llega", hay("Llegaste"))
        foto("11_llegada")
    }

    @Test
    fun `origen frente a una tienda y ruta larga en albrook`() {
        abre()
        val a = e.abierto.value!!.mall
        val o = local("Novey")
        r.runOnUiThread { e.origen = Lugar.de(o) }
        ir("ruta/${local("Super 99").id}")
        foto("12_ruta_albrook")
        r.onNodeWithTag("origen").performClick()
        espera { hay("¿Dónde estás?") }
        assertTrue(a.servicios.any { it.kind == "exit" })
    }
}

class LocalTest : Pantallas() {
    @Test
    fun `resena precio y comentario`() {
        abre("metromall")
        val l = local("Tacontento")
        ir("local/${l.id}")
        r.runOnUiThread {
            e.opinar(l, 5, "Los tacos al pastor, buenísimos.") {}
            e.agregarPrecio(l, "Tacos al pastor", 795)
            e.agregarPrecio(l, "Limonada", 275)
            e.comentar(l, "¿Tienen menú sin gluten?")
        }
        espera { runBlocking { db.q().miResena(l.id, "u") } != null }
        r.waitForIdle()
        val lista = r.onAllNodes(hasScrollToNodeAction())[0]
        lista.performScrollToNode(hasText("costo promedio", substring = true))
        assertTrue(hay("$5.35"))
        foto("13_local_precios")
        lista.performScrollToNode(hasText("sin gluten", substring = true))
        foto("13b_local_comentarios")
        assertTrue(hay("sin gluten"))
    }

    @Test
    fun `corregir posicion`() {
        abre("altaplaza")
        val l = local("Cinépolis")
        ir("corregir/${l.id}")
        foto("14_corregir")
        r.onAllNodes(isRoot())[0].performTouchInput { click(center) }
        r.mainClock.advanceTimeBy(600)
        r.waitForIdle()
        foto("14b_corregir")
        r.onNodeWithText("Guardar posición").performClick()
        espera { local("Cinépolis").conf == 4 }
    }
}

class PuntosPantallaTest : Pantallas() {
    @Test
    fun `saldo cupon canje y codigo`() {
        abre()
        puntos(25_300)
        runBlocking {
            db.q()
                .guarda(
                    Cupon(
                        "c",
                        "u",
                        35,
                        LocalDate.now(ZONA_PANAMA).year - 1,
                        LocalDate.now(ZONA_PANAMA).plusDays(20).toString(),
                        topeCentavos = 35_00,
                    )
                )
        }
        r.onNodeWithText("Puntos").performClick()
        espera { e.cupones.value.isNotEmpty() }
        foto("15_puntos")
        r.onNodeWithText("Canjear").performClick()
        foto("15b_canje")
        r.onNodeWithText("Crear código").performClick()
        espera { hay("RM-") }
        foto("16_codigo")
    }

    @Test
    fun `puntos vacio`() {
        abre(oscuro = true)
        r.onNodeWithText("Puntos").performClick()
        foto("15c_puntos_vacio")
    }

    @Test
    fun factura() {
        abre("metromall")
        ir("factura/${local("Tacontento").id}")
        r.onNodeWithTag("total").performTextInput("25.50")
        assertTrue(hay("Ganas 255 puntos"))
        foto("17_factura")
    }
}

class CuentaTest : Pantallas() {
    @Test
    fun cuenta() {
        abre()
        r.onNodeWithText("Cuenta").performClick()
        foto("18_cuenta")
    }

    @Test
    fun `comercio publica promo y valida un codigo`() {
        abre("metromall")
        val l = local("Tacontento")
        puntos(5000)
        ir("comercio")
        foto("19_comercios")
        r.runOnUiThread { e.solicitarComercio(l, "6000-0000") }
        espera { e.comercios.value.isNotEmpty() }
        ir("comercio/${e.comercios.value[0].id}")
        r.waitForIdle()
        r.onAllNodesWithText("Crear")[0].performClick()
        r.onNodeWithTag("promo-valor").performTextInput("15")
        r.onNodeWithTag("promo-titulo").performTextInput("15 % en tacos")
        foto("20_promo_nueva")
        r.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasTestTag("promo-publicar"))
        foto("20c_promo")
        r.onNodeWithTag("promo-publicar").performClick()
        espera { hay("Hasta el") }
        r.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasTestTag("campo-codigo"))
        val k = runBlocking { z.programa.canjearPuntos("u", 5000) }
        r.onNodeWithTag("campo-codigo").performTextInput(k.codigo)
        r.onNodeWithTag("validar").performClick()
        espera { hay("Descuenta $5.00") }
        foto("20b_comercio")
    }
}
