package com.rutamall.creador

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import com.rutamall.creador.config.ErrorConfig
import com.rutamall.creador.config.diferencias
import com.rutamall.creador.datos.Correcciones
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.ui.comun.resumen
import java.util.zip.ZipInputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SalidaTest : Maqueta() {
    private fun abre(b: ByteArray) =
        ZipInputStream(b.inputStream()).use { z ->
            generateSequence { z.nextEntry }.associate { it.name to z.readBytes().decodeToString() }
        }

    @Test
    fun sin_cambios_no_hay_archivo() = runBlocking {
        val r = t.salida.resumen()
        assertNull(r.config)
        assertTrue(r.mias.vacio)
        assertFalse(t.salida.pendiente.first())
    }

    @Test
    fun se_exporta_lo_corregido_junto_con_lo_que_publico_otra_persona() = runBlocking {
        red["tools/fuentes/correcciones.json"] =
            """{"locales": {"soho": [{"id": "soho-x", "nombre": "De otra persona"}]}, "servicios": {}}"""
        val l = t.mapas.mall("metromall").locales.first()
        t.repaso.mueve(l.id, "metromall", l.piso, Punto(12.34, -5.67))
        assertTrue(t.salida.pendiente.first())
        val r = t.salida.resumen()
        assertTrue(r.alDia)
        val zip = abre(t.salida.archivo(r))
        assertEquals(setOf("tools/fuentes/correcciones.json"), zip.keys)
        val k = Correcciones.leer(zip.getValue("tools/fuentes/correcciones.json"))
        assertEquals("De otra persona", k.locales.getValue("soho").single().nombre)
        val mia = k.locales.getValue("metromall").single()
        assertEquals(listOf(l.id, 12.3, -5.7, "2026-10-15"), listOf(mia.id, mia.x, mia.y, mia.verificado))
        t.salida.yaSalio()
        assertFalse(t.salida.pendiente.first())
    }

    @Test
    fun la_configuracion_recorre_borrador_pruebas_y_publico() = runBlocking {
        val k = t.ediciones.copias.first()
        assertFalse("recién instalada no hay nada probado que publicar", k.probada)
        assertEquals(k.publico, k.borrador)
        val nueva = k.borrador.copy(funciones = k.borrador.funciones + ("empleos" to true), parteMallPct = 15.0)
        t.ediciones.guardaBorrador(nueva)
        assertEquals("el borrador no cambia nada más", k.publico, t.ediciones.copias.first().publico)
        assertThrows(ErrorConfig::class.java) { runBlocking { t.ediciones.publica("pruebas", nueva, " ") } }
        t.ediciones.publica("pruebas", nueva, "Abrimos empleos")
        val enPruebas = t.ediciones.copias.first()
        assertTrue(enPruebas.probada && enPruebas.pruebas.funciones["empleos"] == true)
        assertEquals(k.publico, enPruebas.publico)
        espera { t.lab.config.dePruebas.value.funciones["empleos"] == true }
        val v = t.ediciones.publica("publico", enPruebas.pruebas, "Abrimos empleos")
        val r = t.salida.resumen()
        assertEquals(v, r.config?.version)
        assertEquals(listOf("Empleos", "Parte del mall"), r.diferencias.map { it.que })
        val zip = abre(t.salida.archivo(r))
        val leida =
            Configuracion.leer(zip.getValue("data/v1/config.json"), Configuracion.json.encodeToString(k.publico))
        assertEquals(15.0, leida.parteMallPct, .0)
        assertEquals(2, bd.q().bitacora().first().size)
        // volver a la versión anterior es publicar otra vez, no borrar la historia
        t.ediciones.publica("publico", k.publico, "Volver a la versión ${k.publico.version}")
        assertEquals(
            listOf("Volver a la versión 1", "Abrimos empleos", "La que traía la app", "Abrimos empleos"),
            t.ediciones.historial.first().map { it.nota },
        )
        assertEquals(false, t.ediciones.copias.first().publico.funciones["empleos"])
    }

    @Test
    fun una_regla_absurda_no_se_publica() = runBlocking {
        val b = t.ediciones.copias.first().borrador
        val mala = b.copy(puntos = b.puntos.copy(puntosPorDolar = 900))
        val e =
            assertThrows(ErrorConfig::class.java) { runBlocking { t.ediciones.publica("publico", mala, "Probando") } }
        assertTrue(e.message!!, "mitad" in e.message!!)
    }
}
