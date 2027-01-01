package com.rutamall.creador

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import com.rutamall.creador.config.TextoApp.Companion.busca
import com.rutamall.creador.datos.Cobro
import com.rutamall.creador.laboratorio.Papel
import com.rutamall.creador.oficina.Rol
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AjustesPantallasTest : Pantallas() {
    private fun copias() = runBlocking { t.ediciones.copias.first() }

    @Test
    fun cambiar_la_regla_y_publicarla_paso_a_paso() {
        abre("config")
        veo("Estás editando el borrador")
        foto("config")
        busca("Actual: devuelve")
        toca("Actual: devuelve 10 %")
        foto("config-puntos")
        r.onAllNodes(hasScrollToNodeAction())[0].performScrollToIndex(0)
        toca("1. Pasar a Pruebas")
        veo("Antes: 10")
        veo("Ahora: 100")
        foto("publicar")
        escribe("¿Por qué haces este cambio?", "Probar la regla de siempre")
        toca("Revisé los cambios")
        r.onAllNodes(hasText("Pasar a Pruebas") and hasClickAction())[0].performClick()
        veo("Pruebas tiene cambios que el público todavía no ve")
        assertEquals(100, copias().pruebas.puntos.puntosPorDolar)
        assertEquals(10, copias().publico.puntos.puntosPorDolar)
        toca("2. Publicar lo que está en Pruebas")
        veo("todas las personas")
        escribe("¿Por qué haces este cambio?", "Ya la probamos")
        toca("Revisé los cambios")
        r.onAllNodes(hasText("Publicar") and hasClickAction())[0].performClick()
        espera { copias().publico.puntos.puntosPorDolar == 100 }
        veo("Estás editando el borrador")
        ir("historial")
        veo("Volver a esta versión")
        veo("Ya la probamos")
        assertTrue(copias().probada)
        foto("historial")
        toca("Volver a esta versión")
        veo("Ahora: 10")
        veo("Volver a la versión 1")
        ir("bitacora")
        veo("Publicó la configuración")
        ir("exportar")
        veo("Puntos por cada dólar: 10 → 100")
    }

    @Test
    fun la_calculadora_compara_las_reglas() {
        abre("calculadora")
        toca("Actual")
        veo("Así no se sostiene")
        foto("calculadora")
        toca("Sostenible")
        veo("Las tiendas cubren todo")
    }

    @Test
    fun anotar_un_cobro_y_verlo_en_el_estado_de_cuenta() {
        abre("cobros")
        toca("Anotar uno")
        escribe("¿A quién se le cobra?", "Zapatería Prueba")
        escribe("¿Por qué?", "Plan de octubre")
        escribe("Monto", "25.50")
        foto("cobro-nuevo")
        busca("Guardar")
        toca("Guardar")
        veo("Vence el 15")
        toca("Ya pagó")
        veo("Pagado el")
        ir("estado")
        toca(t.mapas.manifiesto.value.malls.first().name)
        veo("$25.50")
        veo("$5.10")
        foto("estado-cuenta")
    }

    @Test
    fun hoy_resuelve_con_un_toque() {
        runBlocking {
            t.lab.prepara(Papel.PENDIENTE, "soho", null)
            bd.q().guarda(Cobro("1", "soho", null, "Café", "Plan", 2_500, "2026-10-01"))
        }
        abre()
        veo("Hay 2 cosas por atender")
        foto("hoy")
        toca("Aprobar")
        veo("Hay 1 cosa por atender")
        toca("Ya pagó")
        veo("Todo al día")
        ir("comercial")
        veo("Sin plan")
        toca("Poner un plan")
        busca("Guardar")
        foto("plan")
        toca("Guardar")
        veo("Plan Básico hasta el")
        foto("comercial")
    }

    @Test
    fun un_revisor_no_ve_dinero_ni_configuracion() {
        runBlocking { bd.q().guarda(Cobro("1", "soho", null, "Café", "Plan", 2_500, "2026-10-01")) }
        abre(rol = Rol.REVISOR)
        veo("por atender")
        assertFalse(hay("$25"))
        ir("comercial")
        assertFalse(hay("Cobros"))
        ir("ajustes")
        veo("Exportar cambios")
        listOf("Configuración", "Dueños", "Bitácora", "Calculadora").forEach { assertFalse(it, hay(it)) }
        assertThrows(IllegalArgumentException::class.java) { nav.navigate("config") }
    }

    @Test
    fun cambiar_un_texto_buscandolo_por_lo_que_dice() {
        abre("config")
        veo("Estás editando el borrador")
        busca("Busca un texto de la app")
        escribe("Busca un texto de la app", "donde quieres")
        busca("¿A dónde quieres ir?")
        toca("¿A dónde quieres ir?")
        escribe("Nuevo texto", "¿Qué tienda buscas?")
        foto("config-textos")
        r.onNode(hasText("Cambiar") and hasClickAction()).performScrollTo()
        toca("Cambiar")
        espera { copias().borrador.textos == mapOf("inicio_a_donde_quieres_ir" to "¿Qué tienda buscas?") }
    }
}
