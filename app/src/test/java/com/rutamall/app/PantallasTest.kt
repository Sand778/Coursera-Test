package com.rutamall.app

import androidx.compose.ui.test.*
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.ui.PedidoMapa
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class AccesoTest : Pantallas() {
    private fun crearCuenta() {
        r.onNodeWithTag("usuario").performScrollTo().performTextInput("Mariela")
        r.onNodeWithTag("correo").performScrollTo().performTextInput("mariela@correo.com")
        r.onNodeWithTag("clave").performScrollTo().performTextInput("clave1234")
        r.onNodeWithTag("enviar").performScrollTo().performClick()
        espera { z.ajustes.valor.value.sesion != null }
        r.waitForIdle()
    }

    @Test
    fun `al querer opinar pide la cuenta y vuelve a la resena`() {
        abre("metromall", sesion = false)
        val l = local("Tacontento")
        ir("local/${l.id}")
        r.onNodeWithTag("favorito").performClick()
        r.onNodeWithText("Opiniones").performClick()
        r.onNodeWithText("Escribir una reseña").performClick()
        espera { hay("Crea tu cuenta para opinar") }
        foto("20_acceso")
        r.onNodeWithTag("enviar").performScrollTo().performClick()
        espera { hay("al menos 3") }
        crearCuenta()
        espera { hay("Tu reseña de Tacontento") }
        r.onNodeWithTag("estrella-4").performClick()
        r.onNodeWithTag("resena-texto").performScrollTo().performTextInput("Los tacos, buenísimos.")
        foto("21_resena")
        r.onNodeWithText("Publicar").performScrollTo().performClick()
        val u = z.ajustes.valor.value.sesion!!
        espera { runBlocking { db.q().miResena(l.id, u) }?.estrellas == 4 }
        assertTrue("conserva el favorito", runBlocking { db.q().favoritos(u).first() }.any { it.localId == l.id })
    }

    @Test
    fun `si se arrepiente vuelve a donde estaba`() {
        abre(sesion = false)
        r.onNodeWithText("Mi cuenta").performClick()
        r.onNodeWithTag("mis-puntos").performClick()
        espera { hay("Crea tu cuenta para registrar") }
        r.onNodeWithContentDescription("Volver").performClick()
        espera { hay("Entrar o crear cuenta") }
        assertNull(z.puente.alEntrar)
        r.onNodeWithTag("entrar").performClick()
        crearCuenta()
        espera { hay("Mariela") }
    }
}

class InicioTest : Pantallas() {
    @Test
    fun `inicio con ofertas y favoritos`() {
        abre("metromall")
        val l = local("Tacontento")
        oferta("o", l.id, "metromall")
        z.ajustes.visito(local("Adidas").id)
        espera { hay("15 % en tacos") }
        foto("22_inicio_con_ofertas")
        r.onAllNodes(hasScrollToNodeAction())[0].performTouchInput { swipeUp(durationMillis = 400) }
        foto("22b_inicio_abajo")
    }

    @Test
    fun ofertas() {
        abre("metromall")
        r.onNodeWithText("Ofertas").performClick()
        r.waitForIdle()
        foto("23b_ofertas_vacias")
        oferta("o", local("Tacontento").id, "metromall")
        espera { hay("15 % en tacos") }
        foto("23_ofertas")
    }

    @Test
    fun `cambia el nombre de usuario`() {
        abre()
        r.onNodeWithText("Mi cuenta").performClick()
        espera { hay("Cambiar nombre") }
        r.onNodeWithText("Cambiar nombre").performClick()
        r.onNodeWithTag("nombre").performTextReplacement("Mar")
        r.onNodeWithText("Guardar").performClick()
        espera { runBlocking { db.q().usuarioYa("u") }?.usuario == "Mar" }
    }

    @Test
    fun `busqueda por categoria y sin resultados`() {
        abre("soho")
        ir("buscar")
        r.onNodeWithTag("campo-buscar").performTextInput("zzzz")
        espera { hay("No encontramos") }
        foto("24_sin_resultados")
        assertTrue(hay("Metromall"))
    }
}

class MapaTest : Pantallas() {
    @Test
    fun `mapas de los cinco malls`() {
        abre()
        r.onNodeWithText("Mapa").performClick()
        foto("10_mapa_albrook")
        for (m in listOf("metromall", "multiplaza", "altaplaza", "soho")) {
            r.runOnUiThread { z.malls.abrir(m) }
            espera { z.malls.abierto.value?.mall?.id == m }
            foto("10_mapa_$m")
        }
    }

    @Test
    fun `tienda elegida banos y auto`() {
        abre()
        r.runOnUiThread { z.puente.mapa = PedidoMapa(localId = local("Panafoto").id) }
        r.onNodeWithText("Mapa").performClick()
        foto("11_mapa_local")
        assertTrue(hay("Panafoto"))
        r.runOnUiThread { z.puente.mapa = PedidoMapa(servicio = "wc") }
        foto("11b_mapa_banos")
        assertTrue(hay("Baños"))
        ir("auto")
        foto("11c_auto")
        r.onNodeWithTag("guardar-auto").performScrollTo().performClick()
        espera { z.malls.auto("") != null }
        ir("auto")
        espera { hay("Llévame al auto") }
        foto("11d_auto_guardado")
        r.onNodeWithText("Llévame al auto").performClick()
        espera { hay("¿Dónde estás?") }
    }
}

class RutaTest : Pantallas() {
    private fun salirDe(n: String) = r.runOnUiThread { z.malls.origen = Lugar.de(local(n)) }

    @Test
    fun `paso a paso hasta cinepolis de altaplaza`() {
        abre("altaplaza")
        val l = local("Cinépolis")
        oferta("o", l.id, "altaplaza")
        val entrada = z.malls.abierto.value!!.mall.servicios.first { it.kind == "exit" && it.piso == 1 }
        r.runOnUiThread { z.malls.origen = entrada.lugar() }
        ir("ruta/${l.id}")
        espera { hay("Siguiente") }
        r.onNodeWithTag("mas-ruta").performClick()
        foto("12_ruta_pasos")
        r.onNodeWithTag("mas-ruta").performClick()
        var n = 0
        while (!hay("Llegaste") && n++ < 60) {
            r.onNodeWithTag("siguiente").performClick()
            r.waitForIdle()
            if (n == 2) foto("12b_ruta_caminando")
        }
        assertTrue("llega", hay("Llegaste a Cinépolis"))
        espera { hay("15 % en tacos") }
        foto("13_llegada")
        r.onNodeWithTag("terminar").performClick()
        r.waitForIdle()
        assertEquals(l.id, z.malls.origen?.localId)
    }

    @Test
    fun `ruta larga en albrook cambiando el origen`() {
        abre()
        salirDe("Novey")
        ir("ruta/${local("Super 99").id}")
        espera { hay("Siguiente") }
        foto("12c_ruta_albrook")
        r.onNodeWithTag("mas-ruta").performClick()
        r.onNodeWithTag("origen").performScrollTo().performClick()
        espera { hay("¿Dónde estás?") }
        r.onNodeWithTag("frente-a").performTextInput("panafoto")
        espera { hay("Panafoto") }
        r.onAllNodes(hasText("Panafoto") and hasClickAction())[0].performClick()
        espera { z.malls.origen?.nombre == "Panafoto" }
    }

    @Test
    fun `al cambiar de mall se olvida el origen`() {
        abre()
        salirDe("Novey")
        r.runOnUiThread { z.malls.abrir("soho") }
        espera { z.malls.abierto.value?.mall?.id == "soho" }
        assertNull(z.malls.origen)
        ir("ruta/${z.malls.abierto.value!!.mall.locales[0].id}")
        espera { hay("¿Dónde estás?") }
    }

    @Test
    fun `un local que ya no existe lo dice claro`() {
        abre("soho")
        ir("ruta/no-existe")
        espera { hay("ya no está en el mapa") }
        ir("local/no-existe")
        espera { hay("ya no aparece") }
    }
}

class LocalTest : Pantallas() {
    @Test
    fun `ficha con oferta precios y opiniones`() {
        abre("metromall")
        val l = local("Tacontento")
        oferta("o", l.id, "metromall")
        runBlocking {
            z.opiniones.opinar(l, "metromall", 5, "Los tacos al pastor, buenísimos.")
            z.opiniones.precio(l.id, "metromall", "Tacos al pastor", 795)
            z.opiniones.precio(l.id, "metromall", "Limonada", 275)
            z.opiniones.comentar(l, "metromall", "¿Tienen menú sin gluten?", null)
        }
        ir("local/${l.id}")
        espera { hay("15 % en tacos") }
        foto("14_ficha")
        r.onNodeWithText("Precios").performScrollTo().performClick()
        espera { hay("$5.35") }
        r.onNodeWithText("Agregar un precio").performScrollTo().performClick()
        r.onNodeWithTag("precio-producto").performScrollTo().performTextInput("Agua")
        r.onNodeWithTag("precio-valor").performScrollTo().performTextInput("1,25")
        foto("14b_ficha_precios")
        r.onNodeWithText("Agregar").performScrollTo().performClick()
        espera { hay("$1.25") }
        r.onNodeWithText("Opiniones").performScrollTo().performClick()
        r.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText("sin gluten", substring = true))
        foto("14c_ficha_opiniones")
        assertFalse("sin coordenadas", hay("%.3f".format(java.util.Locale.US, l.lat)))
    }

    @Test
    fun `usar una oferta crea el codigo`() {
        abre("metromall", sesion = false)
        val l = local("Tacontento")
        oferta("o", l.id, "metromall")
        runBlocking { z.cuentas.registrar("Mariela", "mariela@correo.com", "clave1234") }
        ir("local/${l.id}")
        espera { hay("Usar esta oferta") }
        r.onNodeWithText("Usar esta oferta").performScrollTo().performClick()
        espera { hay("RM-") }
        foto("15_codigo")
        r.runOnUiThread { nav.popBackStack() }
        ir("cuenta")
        espera { hay("Códigos listos") }
        foto("16_cuenta")
    }

    @Test
    fun `corregir posicion`() {
        abre("altaplaza")
        val l = local("Cinépolis")
        ir("corregir/${l.id}")
        foto("17_corregir")
        r.onAllNodes(isRoot())[0].performTouchInput { click(center) }
        r.mainClock.advanceTimeBy(600)
        r.waitForIdle()
        r.onNodeWithText("Guardar posición").performClick()
        espera { local("Cinépolis").conf == 4 }
    }
}

class PuntosPantallaTest : Pantallas() {
    @Test
    fun `saldo cupon canje y codigo`() {
        abre()
        puntos(25_300)
        val hoy = LocalDate.now(ZONA_PANAMA)
        val vence = hoy.plusDays(20).toString()
        runBlocking { db.q().guarda(Cupon("c", "u", 35, hoy.year - 1, vence, topeCentavos = 35_00)) }
        ir("puntos")
        espera { hay("35 %") && hay("25,300") }
        foto("18_puntos")
        r.onNodeWithText("Canjear puntos").performClick()
        foto("18b_canje")
        r.onNodeWithText("Crear código").performClick()
        espera { hay("RM-") }
    }

    @Test
    fun `puntos y facturas vacias`() {
        abre(oscuro = true)
        ir("puntos")
        foto("18c_puntos_vacio")
        ir("facturas")
        foto("18d_facturas_vacio")
        assertTrue(hay("Todavía no registras facturas"))
    }

    @Test
    fun factura() {
        abre("metromall")
        ir("factura/${local("Tacontento").id}")
        r.onNodeWithTag("total").performScrollTo().performTextInput("25.50")
        espera { hay("Ganas 255 puntos") }
        foto("19_factura")
    }
}

class ComercioTest : Pantallas() {
    private val lista
        get() = r.onAllNodes(hasScrollToNodeAction())[0]

    @Test
    fun `publica una oferta y valida un codigo`() {
        abre("metromall")
        val l = local("Tacontento")
        puntos(5000)
        ir("comercio")
        foto("25_tengo_un_local")
        runBlocking { db.q().guarda(Comercio("k", "u", l.id, "metromall", l.name, "6000-0000", "PRUEBA", 0)) }
        ir("comercio/k")
        espera { hay("Validar código") }
        r.onAllNodesWithText("Crear")[0].performClick()
        r.onNodeWithTag("promo-valor").performTextInput("15")
        r.onNodeWithTag("promo-titulo").performTextInput("15 % en tacos")
        foto("25b_oferta_nueva")
        lista.performScrollToNode(hasTestTag("promo-publicar"))
        r.onNodeWithTag("promo-publicar").performClick()
        espera { hay("Hasta el") }
        lista.performScrollToNode(hasTestTag("campo-codigo"))
        val k = runBlocking { z.programa.canjearPuntos("u", 5000) }
        r.onNodeWithTag("campo-codigo").performTextInput(k.codigo)
        r.onNodeWithTag("validar").performClick()
        espera { hay("Descuenta $5.00") }
        foto("25c_comercio")
    }
}
