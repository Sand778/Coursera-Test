package com.rutamall.app

import androidx.compose.foundation.layout.size
import androidx.compose.ui.test.*
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Cupon
import com.rutamall.nucleo.datos.Revision
import com.rutamall.nucleo.datos.Suscripcion
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.datos.lugar
import com.rutamall.nucleo.datos.porSeccion
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.ui.PedidoMapa
import com.rutamall.nucleo.ui.comun.abrir
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    private fun administra(mall: String, nombre: String) {
        abre(mall)
        val l = local(nombre)
        runBlocking { db.q().guarda(Comercio("k", "u", l.id, mall, l.name, "6000-0000", "PRUEBA", 0)) }
    }

    private fun escribe(campo: String, t: String) = r.onNodeWithTag(campo).performTextReplacement(t)

    private fun toca(descripcion: String) = r.onNodeWithContentDescription(descripcion).performClick()

    @Test
    fun `valida un codigo antes que nada`() {
        administra("metromall", "Tacontento")
        puntos(5000)
        ir("comercio")
        foto("25_tengo_un_local")
        ir("comercio/k")
        espera { hay("Validar código") }
        val k = runBlocking { z.programa.canjearPuntos("u", 5000) }
        escribe("campo-codigo", k.codigo)
        r.onNodeWithTag("validar").performClick()
        espera { hay("Descuenta $5.00") }
        foto("25b_comercio")
    }

    @Test
    fun `publica edita y duplica una oferta`() {
        administra("metromall", "Tacontento")
        // sin plan pagado solo cabe una oferta nueva al mes
        val plan = z.config.actual.planes.first { it.promosMes == null }.id
        ir("comercio/k/OFERTAS")
        fun nueva() {
            espera { r.onAllNodesWithTag("crear-oferta").fetchSemanticsNodes().isNotEmpty() }
            r.onNodeWithTag("crear-oferta").performClick()
        }
        fun crea(valor: String, titulo: String) {
            nueva()
            escribe("promo-valor", valor)
            escribe("promo-titulo", titulo)
            lista.performScrollToNode(hasTestTag("promo-publicar"))
            r.onNodeWithTag("promo-publicar").performClick()
        }
        nueva()
        escribe("promo-valor", "15")
        escribe("promo-titulo", "15 % en tacos")
        lista.performScrollToNode(hasTestTag("vista-previa"))
        foto("25c_oferta_nueva")
        lista.performScrollToNode(hasTestTag("promo-publicar"))
        r.onNodeWithTag("promo-publicar").performClick()
        espera { hay("Hasta el") && !hay("Oferta publicada") }
        r.onNodeWithText("Editar").performClick()
        escribe("promo-titulo", "15 % en todo")
        lista.performScrollToNode(hasTestTag("promo-publicar"))
        r.onNodeWithTag("promo-publicar").performClick()
        espera { hay("Cambios guardados") }
        espera { !hay("Cambios guardados") && hay("15 % en todo") && !hay("15 % en tacos") }
        crea("20", "Otra")
        espera { hay("Tu plan permite 1 oferta") }
        espera { !hay("Tu plan permite 1 oferta") }
        r.onNodeWithText("Cancelar").performClick()
        val l = local("Tacontento")
        runBlocking { db.q().guarda(Suscripcion(l.id, "metromall", plan, "2020-01-01", "2099-12-31")) }
        r.onNodeWithText("Duplicar").performClick()
        escribe("promo-titulo", "15 % de nuevo")
        lista.performScrollToNode(hasTestTag("promo-publicar"))
        r.onNodeWithTag("promo-publicar").performClick()
        espera { runBlocking { db.q().promosDe(l.id).first() }.size == 2 }
        espera { hay("Oferta publicada") }
        espera { !hay("Oferta publicada") }
        foto("25d_ofertas")
    }

    @Test
    fun `arma la lista de precios por secciones`() {
        administra("metromall", "Tacontento")
        ir("comercio/k/PRECIOS")
        fun agrega(p: String, c: String, s: String) {
            espera { r.onAllNodesWithTag("agregar-producto").fetchSemanticsNodes().isNotEmpty() }
            r.onNodeWithTag("agregar-producto").performClick()
            escribe("precio-producto", p)
            escribe("precio-valor", c)
            escribe("precio-seccion", s)
            r.onNodeWithText("Guardar").performClick()
            espera { hay(p) }
        }
        agrega("Tacos al pastor", "8.50", "Platos")
        agrega("Agua", "1.25", "Bebidas")
        agrega("Quesadilla", "7", "Platos")
        val id = local("Tacontento").id
        fun orden() = runBlocking { db.q().precios(id).first() }.porSeccion().map { it.producto }
        espera { orden() == listOf("Tacos al pastor", "Quesadilla", "Agua") }
        foto("25e_lista_de_precios")
        toca("Subir Quesadilla")
        espera { orden() == listOf("Quesadilla", "Tacos al pastor", "Agua") }
        toca("Subir Bebidas")
        espera { orden() == listOf("Agua", "Quesadilla", "Tacos al pastor") }
        ir("local/$id")
        r.onNodeWithText("Precios").performClick()
        espera { hay("Bebidas") && hay("Platos") }
        foto("25f_precios_en_la_ficha")
    }

    @Test
    fun `ficha reporte y plan`() {
        administra("metromall", "Tacontento")
        val l = local("Tacontento")
        ir("comercio/k/FICHA")
        espera { hay("Cuenta qué ofreces") }
        escribe("ficha-descripcion", "Tacos hechos al momento.")
        escribe("ficha-whatsapp", "6123-4567")
        escribe("ficha-instagram", "@tacontento.pa")
        r.onNodeWithTag("ficha-enviar").performScrollTo().performClick()
        espera { hay("En revisión") }
        foto("25g_ficha")
        val f = runBlocking { db.p().ficha(l.id, Revision.REVISION) }!!
        assertEquals("50761234567" to "tacontento.pa", f.whatsapp to f.instagram)
        ir("comercio/k/REPORTE")
        espera { hay("Menos de 10") }
        foto("25h_reporte")
        ir("comercio/k/PLAN")
        espera { hay("1 oferta al mes") }
        foto("25i_plan")
    }
}
