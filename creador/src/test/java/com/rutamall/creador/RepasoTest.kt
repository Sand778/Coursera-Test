package com.rutamall.creador

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import com.rutamall.creador.datos.Ficha
import com.rutamall.creador.datos.enEdificio
import com.rutamall.creador.datos.recorrido
import com.rutamall.creador.laboratorio.revisaRutas
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.lugar
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.Rutas
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepasoTest : Maqueta() {
    private suspend fun metromall() = t.repaso.mall("metromall").first()

    @Test
    fun el_recorrido_pasa_una_vez_por_cada_local_y_no_mezcla_pasillos() = runBlocking {
        for (m in t.mapas.manifiesto.value.malls.map { t.mapas.mall(it.id) }) {
            val l = recorrido(m)
            assertEquals(m.name, m.locales.map { it.id }.toSet(), l.flatMap { it.locales }.map { it.id }.toSet())
            assertEquals(m.name, m.locales.size, l.sumOf { it.locales.size })
            assertTrue(
                "${m.name}: un piso a la vez",
                l.map { it.piso }.zipWithNext().count { (a, b) -> a != b } < m.pisos.size,
            )
        }
    }

    @Test
    fun cada_respuesta_del_recorrido_queda_guardada_y_cuenta_en_el_avance() = runBlocking {
        val antes = metromall()
        val (a, b, x) = antes.mall.locales
        t.repaso.estaBien(a, "metromall")
        t.repaso.mueve(b.id, "metromall", b.piso, Punto(b.x + 3, b.y))
        t.repaso.yaNoExiste(x.id, "metromall")
        val r = metromall()
        assertEquals(antes.avance.verificados + 2, r.avance.verificados)
        assertEquals(antes.avance.total - 1, r.avance.total)
        assertTrue(listOf(a, b, x).all { r.visto(it.id) })
        assertEquals(b.x + 3, r.mall.porId.getValue(b.id).x, .06)
        assertNull(r.mall.porId[x.id])
        t.repaso.deshace(x.id)
        assertEquals(antes.avance.total, metromall().avance.total)
    }

    @Test
    fun la_ficha_guarda_solo_lo_que_cambio() = runBlocking {
        val l = metromall().mall.locales.first()
        t.repaso.ficha(l, l.id, "metromall", Ficha.de(l).copy(telefono = "200-0000"))
        val c = bd.q().cambio(l.id)!!
        assertEquals("200-0000", c.telefono)
        assertEquals(listOf(null, null, null, null), listOf(c.nombre, c.cat, c.horario, c.piso))
        assertEquals(
            "sin comprobarla, la posición no dice estar verificada",
            l.conf,
            metromall().mall.porId[l.id]!!.conf,
        )
    }

    @Test
    fun un_local_nuevo_y_un_elevador_nuevo_quedan_conectados() = runBlocking {
        val m = metromall().mall
        val cerca = m.locales.first { it.piso == m.pisos.first().id }
        val id = t.repaso.abrio(m, "Café de Prueba", "cafe", cerca.piso, Punto(cerca.x + 1, cerca.y))
        assertEquals("metromall-n-cafe-de-prueba", id)
        val pisos = m.pisos.map { it.id }
        t.repaso.agrega("metromall", "elevator", "Elevador nuevo", pisos, Punto(cerca.x, cerca.y))
        val n = metromall().mall
        val nuevos = n.servicios.filter { it.name == "Elevador nuevo" }
        assertEquals(pisos, nuevos.map { it.piso }.sorted())
        val r = Rutas(n).calcular(nuevos.first().lugar(), nuevos.last().lugar(), accesible = true)!!
        assertTrue("sube por el elevador nuevo: ${r.metros} m", r.metros < 30)
        assertNotNull(Rutas(n).calcular(Lugar.de(n.porId.getValue(id)), nuevos.first().lugar()))
    }

    @Test
    fun un_toque_fuera_del_edificio_se_reconoce() = runBlocking {
        for (m in t.mapas.manifiesto.value.malls.map { t.mapas.mall(it.id) }) {
            assertFalse(m.enEdificio(m.pisos.first().id, Punto(9_000.0, 9_000.0)))
            val fuera = m.locales.filter { !m.enEdificio(it.piso, Punto(it.x, it.y)) }
            assertEquals("${m.name}: ${fuera.map { it.name }}", 0, fuera.size)
        }
    }

    @Test
    fun la_revision_automatica_encuentra_un_local_sin_camino() = runBlocking {
        val m = metromall().mall
        val graves = revisaRutas(m).filter { it.grave }
        assertEquals("el mapa publicado no debe tener locales sin camino: $graves", 0, graves.size)
        val isla =
            m.copy(
                nodos = m.nodos + listOf(listOf(1.0, 0.0, 0.0)),
                locales = m.locales.take(1).map { it.copy(nodo = m.nodos.size) },
            )
        assertTrue(revisaRutas(isla).single().grave)
    }
}
