package com.rutamall.creador

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import com.rutamall.creador.laboratorio.Laboratorio
import com.rutamall.creador.laboratorio.Papel
import com.rutamall.creador.pantallas.ajustes.accion
import com.rutamall.creador.pantallas.malls.estado
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.ui.comun.resumen
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LaboratorioTest : Maqueta() {
    private val lab = t.lab
    private val q = lab.piezas.db.q()

    @Test
    fun las_pruebas_no_tocan_lo_demas() = runBlocking {
        lab.prepara(Papel.CLIENTE, "soho", null)
        lab.regalaPuntos(5_000)
        lab.cargaEjemplos(listOf("soho"))
        assertTrue(lab.piezas.ajustes.valor.value.demo)
        assertTrue("las preferencias de prueba van aparte", c.getSharedPreferences("ajustes", 0).all.isEmpty())
        assertEquals(0, bd.q().cambiosYa().size)
        assertTrue(t.salida.resumen().mias.vacio)
        lab.limpia()
        assertNull(q.usuarioYa(Laboratorio.CLIENTE))
        assertFalse(lab.piezas.ajustes.valor.value.demo)
    }

    @Test
    fun cada_papel_abre_la_app_como_esa_persona() = runBlocking {
        lab.prepara(Papel.INVITADO, "soho", null)
        assertNull(lab.piezas.ajustes.valor.value.sesion)
        lab.prepara(Papel.PENDIENTE, "soho", null)
        assertEquals("PENDIENTE", q.todosLosComercios().single().estado)
        assertEquals(Laboratorio.COMERCIO, lab.piezas.ajustes.valor.value.sesion)
        // lo pendiente llega a «Hoy», se aprueba con un toque y queda anotado
        val p = t.oficina.pendientes().single()
        t.oficina.decide(p, true)
        assertEquals("APROBADO", q.todosLosComercios().single().estado)
        assertEquals(0, t.oficina.pendientes().size)
        assertEquals("Aprobó un comercio", t.oficina.bitacora().single().accion)
        lab.prepara(Papel.ALIADO, "soho", null)
        assertEquals("no se repite la solicitud", 1, q.todosLosComercios().size)
    }

    @Test
    fun un_codigo_se_crea_como_cliente_y_se_valida_como_comercio() = runBlocking {
        val m = t.mapas.mall("soho")
        val l = m.locales.first()
        val n = lab.config.actual.puntos.puntosPorDolarDescuento * 5L
        val k = lab.piezas.programa.canjearPuntos(lab.regalaPuntos(n), n)
        lab.comercio(l.id, l.name, "soho", "APROBADO")
        val v = lab.piezas.programa.validar(k.codigo, l, "soho", 2_000)
        assertEquals("USADO", v.canje.estado)
        assertTrue(v.mensaje, "$15.00" in v.mensaje)
    }

    @Test
    fun cambiar_la_fecha_llega_al_cierre_de_ano() = runBlocking {
        lab.regalaPuntos(5_000)
        lab.reloj.poner(LocalDateTime.of(2027, 1, 1, 0, 5))
        lab.piezas.programa.ponerAlDia(Laboratorio.CLIENTE)
        assertEquals(LocalDate.of(2027, 1, 1), lab.ahora().toLocalDate())
        assertEquals(1, q.cupones(Laboratorio.CLIENTE).first().size)
        lab.reloj.poner(null)
        assertEquals(2026, lab.ahora().year)
    }

    @Test
    fun encender_una_funcion_aqui_no_cambia_Pruebas() = runBlocking {
        espera { lab.config.dePruebas.value.funciones["promos"] == true } // en Pruebas nacen todas encendidas
        val antes = true
        lab.config.fuerza("promos", !antes)
        espera { lab.config.valor.value.funciones["promos"] == !antes }
        assertEquals(antes, lab.config.dePruebas.value.funciones["promos"])
        lab.config.fuerza("promos", antes)
        assertTrue(lab.config.forzadas.value.isEmpty())
    }

    @Test
    fun el_GPS_simulado_marca_el_punto_escogido() = runBlocking {
        val m = t.mapas.mall("soho")
        lab.ubicacion.punto.value = m.aGps(Punto(10.0, 20.0))
        val g = lab.ubicacion.gps().first()
        val p = m.aMetros(g.lat, g.lon)
        assertEquals(10.0, p.x, .01)
        assertEquals(20.0, p.y, .01)
        assertTrue(lab.ubicacion.permisoGps())
    }
}
