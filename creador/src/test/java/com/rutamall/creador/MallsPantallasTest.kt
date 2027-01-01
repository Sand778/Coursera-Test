package com.rutamall.creador

import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.rutamall.creador.datos.recorrido
import com.rutamall.nucleo.datos.Punto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class MallsPantallasTest : Pantallas() {
    private fun metromall() = runBlocking { t.repaso.mall("metromall").first() }

    @Test
    fun recorrer_metromall_y_ver_lo_que_se_exporta() {
        val antes = metromall().avance
        abre("malls")
        toca("Metromall")
        veo("${antes.verificados} de ${antes.total} locales verificados")
        foto("malls-metromall")
        toca("Recorrer el mall")
        veo("0 de ${antes.total} revisados")
        foto("recorrido")
        toca("Está bien")
        veo("1 de ${antes.total} revisados")
        toca("Ya no existe")
        veo("2 de ${antes.total} revisados")
        toca("Moverlo")
        veo("Arrastra el pin")
        r.onNodeWithTag("pin").performTouchInput { swipe(center, center + Offset(24f, 0f)) }
        foto("editor-pin")
        toca("Es aquí")
        veo("3 de ${antes.total} revisados")
        val ahora = metromall().avance
        assertEquals(antes.verificados + 2, ahora.verificados)
        assertEquals(antes.total - 1, ahora.total)
        ir("exportar")
        veo("2 verificados o corregidos")
        veo("1 local cerrado")
        foto("exportar")
    }

    @Test
    fun el_recorrido_sigue_donde_se_quedo() {
        val l = recorrido(metromall().base).flatMap { it.locales }
        runBlocking { l.take(2).forEach { t.repaso.estaBien(it, "metromall") } }
        abre("recorrido/metromall")
        veo("2 de ${l.size} revisados")
        veo("¿${l[2].name} está aquí?")
    }

    @Test
    fun agregar_un_local_que_abrio() {
        val l = metromall().mall.let { m -> m.locales.first { it.piso == m.pisos.first().id } }
        abre("locales/metromall")
        toca("Abrió uno")
        veo("Toca en el plano")
        r.onNode(hasContentDescription("Plano de", substring = true)).performTouchInput { click(center) }
        veo("Arrastra el pin")
        // el centro de la pantalla puede ser un patio: se lleva a donde sí hay un local
        r.runOnUiThread { nav.navigate("locales/metromall") }
        r.waitForIdle()
        runBlocking { t.repaso.abrio(metromall().mall, "Tienda de Prueba", "moda", l.piso, Punto(l.x, l.y)) }
        escribe("Buscar por nombre o número", "de prueba")
        veo("Nuevo")
        toca("Tienda de Prueba")
        foto("ficha-nueva")
        escribe("Número de local", "B-12")
        busca("Guardar")
        toca("Guardar")
        espera { metromall().mall.locales.any { it.unit == "B-12" } }
    }

    @Test
    fun quitar_un_bano_desde_el_plano() {
        val m = metromall().mall
        val s = m.servicios.first { it.kind == "wc" }
        abre("editor/metromall")
        veo("Toca un local")
        runBlocking { t.repaso.quita(s, "metromall") }
        assertEquals(m.servicios.size - 1, metromall().mall.servicios.size)
        toca("Agregar")
        veo("¿Qué falta en el mapa?")
        foto("editor-agregar")
        toca("Elevador")
        veo("Toca en el plano dónde va elevador")
    }

    @Test
    fun la_ficha_con_horario_propio() {
        val l = metromall().mall.locales.first()
        abre("ficha/metromall/${l.id}")
        veo(l.name)
        foto("ficha")
        busca("El mismo del mall")
        toca("El mismo del mall")
        busca("Copiar el lunes")
        foto("ficha-horario")
        busca("Guardar")
        toca("Guardar")
        espera { metromall().mall.porId[l.id]?.hours?.size == 7 }
    }
}
