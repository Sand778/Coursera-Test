package com.rutamall.creador

import com.rutamall.creador.datos.CambioLocal
import com.rutamall.creador.datos.Correcciones
import com.rutamall.creador.datos.conCambios
import com.rutamall.creador.datos.paquete
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.Rutas
import java.io.File
import java.util.zip.ZipInputStream
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/** Lo que se ve en el Creador debe ser lo mismo que verá el público después de publicar. */
class CambiosTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun archivo(n: String) = File("../tools/casos/$n").readText()

    private fun mall(n: String): Mall = json.decodeFromString(archivo(n))

    @Test
    fun da_lo_mismo_que_el_programa_que_publica_los_mapas() {
        val k = Correcciones.leer(archivo("mini-correcciones.json"))
        val hecho = mall("mini.json").conCambios(k.locales["mini"]!!, k.servicios["mini"]!!)
        val debe = mall("mini-esperado.json")
        assertEquals(debe.locales.map { it.id }, hecho.locales.map { it.id })
        debe.locales.zip(hecho.locales).forEach { (a, b) ->
            assertEquals(a.copy(lat = b.lat, lon = b.lon), b)
            assertEquals(a.lat, b.lat, 1e-6)
            assertEquals(a.lon, b.lon, 1e-6)
        }
        assertEquals(
            debe.servicios.map { it.copy(lat = 0.0, lon = 0.0) },
            hecho.servicios.map { it.copy(lat = 0.0, lon = 0.0) },
        )
        assertEquals(debe.tramos, hecho.tramos)
        assertEquals(debe.nodos.size, hecho.nodos.size)
        debe.nodos.zip(hecho.nodos).forEach { (a, b) -> a.zip(b).forEach { (x, y) -> assertEquals(x, y, .06) } }
    }

    @Test
    fun se_llega_a_lo_que_se_movio_y_a_lo_nuevo() {
        val k = Correcciones.leer(archivo("mini-correcciones.json"))
        val m = mall("mini.json").conCambios(k.locales["mini"]!!, k.servicios["mini"]!!)
        val r = Rutas(m)
        val desde = Lugar.de(m.porId["a"]!!)
        listOf("b", "c", "n1").forEach { id ->
            val a = Lugar.de(m.porId[id]!!)
            assertNotNull("$id a pie", r.calcular(desde, a))
            assertNotNull("$id sin escaleras", r.calcular(desde, a, accesible = true))
        }
    }

    @Test
    fun la_exportacion_se_vuelve_a_leer_igual_y_no_lleva_datos_de_mas() {
        val c = CambioLocal("x", "mini", 1, 2.0, 3.0, "2027-01-04", fecha = 99)
        val k = Correcciones.de(listOf(c), emptyList())
        assertEquals(k, Correcciones.leer(k.texto()))
        val claves = Json.parseToJsonElement(k.texto()).toString()
        assertEquals(
            """{"locales":{"mini":[{"id":"x","piso":1,"x":2.0,"y":3.0,"verificado":"2027-01-04"}]}}""",
            claves,
        )
        val z = ZipInputStream(paquete(null, k).inputStream())
        assertEquals("tools/fuentes/correcciones.json", z.nextEntry.name)
        assertEquals(k, Correcciones.leer(z.readBytes().decodeToString()))
    }

    @Test
    fun al_exportar_no_se_pierde_lo_que_publico_otra_persona() {
        fun k(vararg l: CambioLocal) = Correcciones.de(l.toList(), emptyList())
        val publicado = k(CambioLocal("a", "m", 1, 1.0, 1.0, "2027-01-01"), CambioLocal("b", "m", nombre = "Be"))
        val mio = k(CambioLocal("a", "m", nombre = "A nueva"), CambioLocal("c", "otro", cerrado = true))
        val junto = publicado.mas(mio)
        val a = junto.locales["m"]!!.first { it.id == "a" }
        assertEquals("A nueva", a.nombre)
        assertEquals(1, a.piso)
        assertEquals("2027-01-01", a.verificado)
        assertEquals(listOf("a", "b"), junto.locales["m"]!!.map { it.id })
        assertEquals(true, junto.locales["otro"]!!.single().cerrado)
    }
}
