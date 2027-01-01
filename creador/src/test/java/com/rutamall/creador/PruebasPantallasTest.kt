package com.rutamall.creador

import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import com.rutamall.creador.pantallas.pruebas.ProbarFacturaModelo
import com.rutamall.nucleo.puntos.LectorFactura
import com.rutamall.nucleo.ui.comun.letraGrande
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.shadows.ShadowLooper

class PruebasPantallasTest : Pantallas() {
    @Test
    fun ver_como_cliente_abre_la_app_publica() {
        abre("pruebas")
        foto("pruebas")
        toca("Cliente")
        veo("Prueba · Cliente")
        veo("Mapa")
        foto("vercomo-cliente")
        toca("Salir")
        veo("Nada de lo que hagas aquí")
    }

    @Test
    fun ver_como_con_letra_grande() {
        t.lab.letraGrande.value = true
        abre("vercomo/INVITADO")
        veo("Prueba · Invitado")
        veo("Albrook")
        foto("vercomo-grande")
    }

    @Test
    fun simular_fin_de_ano() {
        abre("simular")
        toca("Ir a fin de año, cinco minutos antes")
        veo("31 de diciembre")
        veo("11:55 p. m.")
        foto("simular")
        assertEquals(12, t.lab.ahora().monthValue)
    }

    @Test
    fun probar_rutas_y_revisar_el_mall() {
        abre("rutas")
        r.onAllNodes(hasScrollToNodeAction())[1].performScrollToNode(hasText("Soho Mall")) // el carrusel de malls
        toca("Soho Mall")
        veo("Revisar los 28 locales")
        toca("Revisar los 28 locales")
        r.waitUntil(20_000) {
            ShadowLooper.idleMainLooper()
            hay("sin camino") || hay("ninguna ruta se ve rara")
        }
        foto("rutas")
    }

    @Test
    fun la_factura_explica_su_decision() {
        abre("factura")
        val m = ProbarFacturaModelo(t)
        m.analiza("Tacontento\nRUC 155-1-2\nFecha 14/10/2026\nFactura 000123\nTOTAL  12.50")
        assertEquals(1250L, m.datos?.totalCentavos)
        val d = m.decision() as LectorFactura.Revision.EnRevision
        assertTrue(d.motivo, d.motivo.isNotEmpty())
        veo("no se guarda")
        foto("factura")
    }

    @Test
    fun crear_y_validar_un_codigo() {
        abre("codigo")
        toca("$5")
        veo("2. Como comercio")
        foto("codigo")
        busca("Total de la compra")
        assertTrue(hay("RM-"))
    }

    @Test
    fun todo_abre_en_oscuro_y_con_letra_al_doble() {
        abre(oscuro = true, letra = 2f)
        val l = t.mapas.manifiesto.value.malls.first().id
        // cada pantalla con algo que solo se ve cuando terminó de cargar
        val rutas =
            listOf(
                "malls" to "Metromall",
                "comercial" to "Locales aliados",
                "pruebas" to "Ver como",
                "ajustes" to "Exportar cambios",
                "mall/$l" to "locales verificados",
                "locales/$l" to "Planta Baja",
                "editor/$l" to "Toca un local",
                "recorrido/$l" to "revisados",
                "simular" to "Otra fecha y hora",
                "rutas" to "Entre dos locales",
                "factura" to "no se guarda",
                "codigo" to "1. Como cliente",
                "exportar" to "No hay nada que exportar",
                "cobros" to "No hay cobros",
                "estado" to "Total cobrado",
                "config" to "Estás editando el borrador",
                "historial" to "Aquí quedará",
                "calculadora" to "Quién lo paga",
                "bitacora" to "Aquí quedará",
            )
        rutas.forEach { (ruta, texto) ->
            ir(ruta)
            veo(texto)
            foto("oscuro-${ruta.replace('/', '-')}")
        }
    }
}
