package com.rutamall.nucleo

import androidx.test.core.app.ApplicationProvider
import com.rutamall.nucleo.config.*
import com.rutamall.nucleo.servidor.Servidor
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class ConfiguracionTest {
    private val c = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val inicial = File("../data/v1/config.json").readText()
    private var publicado: String? = null
    private val sinServidor = Servidor(c, "", "")

    private fun abre(s: Servidor = sinServidor) =
        Configuraciones(c, s, base = "x/") { (publicado ?: throw IOException("sin red")).toByteArray() }

    private fun visibles(k: Configuraciones, compartido: Boolean = true) = Funcion.visibles(k.actual, compartido)

    @Test
    fun `encender una funcion en config json llega sin reinstalar`() = runBlocking {
        val k = abre()
        assertFalse(Funcion.PROMOS in visibles(k))
        publicado = inicial.replace("\"promos\": false", "\"promos\": true").replace("\"version\": 1", "\"version\": 2")
        assertTrue(k.actualizar())
        assertTrue(Funcion.PROMOS in visibles(k))
        publicado = null
        assertTrue("sigue al abrir otra vez sin internet", Funcion.PROMOS in visibles(abre()))
        publicado = inicial
        assertFalse("una versión más vieja no la reemplaza", abre().actualizar())
    }

    @Test
    fun `un archivo malo deja la ultima configuracion buena`() = runBlocking {
        publicado = inicial.replace("\"facturas_por_dia\": 15", "\"facturas_por_dia\": 9")
        assertTrue(abre().actualizar())
        val malos =
            listOf(
                "",
                "<html>404</html>",
                "[]",
                "{",
                "{\"esquema\": 99}",
                "{\"puntos\": {\"puntos_por_dolar\": -4}}",
                "{\"puntos\": {\"puntos_por_dolar\": \"muchos\"}}",
                "{\"planes\": []}",
                "{\"inicio\": \"todo\"}",
            )
        for (m in malos) {
            publicado = m
            val k = abre()
            assertFalse(m, k.actualizar())
            assertEquals(m, 9, k.actual.puntos.facturasPorDia)
        }
        // y si se daña el archivo ya guardado en el teléfono, queda la copia del APK
        File(c.filesDir, "datos/config.json").writeText("{\"puntos\": ")
        assertEquals(15, abre().actual.puntos.facturasPorDia)
    }

    @Test
    fun `lo desconocido se ignora y lo que falta sale de la copia incluida`() = runBlocking {
        publicado = "{\"cosa_nueva\": {\"a\": 1}, \"funciones\": {\"empleos\": true, \"teletransporte\": true}}"
        val k = abre()
        assertTrue(k.actualizar())
        assertTrue(Funcion.EMPLEOS in visibles(k))
        assertEquals(Configuracion.leer(inicial, inicial).planes, k.actual.planes)
    }

    @Test
    fun `sin servidor el publico solo ve lo que no necesita compartir datos`() {
        val k = abre()
        assertEquals(setOf(Funcion.QR_UBICACION), visibles(k, compartido = false))
        assertEquals(setOf(Funcion.QR_UBICACION, Funcion.RESENAS, Funcion.PRECIOS), visibles(k, compartido = true))
    }

    @Test
    fun `primero manda el servidor y si cae no se retrocede al archivo`() = runBlocking {
        var respuesta = MockResponse().setBody(inicial.replace("\"empleos\": false", "\"empleos\": true"))
        val http = MockWebServer()
        http.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    assertEquals("/rest/v1/rpc/config_publica", request.path)
                    assertEquals("{\"p_canal\":\"publico\"}", request.body.readUtf8())
                    return respuesta
                }
            }
        http.start()
        val s = Servidor(c, "http://127.0.0.1:${http.port}", "publica")
        publicado = inicial.replace("\"version\": 1", "\"version\": 50")
        val k = abre(s)
        assertTrue(k.actualizar())
        assertTrue(Funcion.EMPLEOS in visibles(k))
        for (mala in listOf(MockResponse().setResponseCode(500), MockResponse().setBody("null"))) {
            respuesta = mala
            assertFalse(k.actualizar())
            assertTrue(Funcion.EMPLEOS in visibles(k))
        }
        assertTrue("se recuerda al abrir otra vez", Funcion.EMPLEOS in visibles(abre(s)))
        http.shutdown()
    }

    @Test
    fun `el servidor empieza con los mismos valores que el archivo`() {
        val sql = File("../servidor/esquema.sql").readText()
        val suyo = sql.substringAfter("\$json\$").substringBefore("\$json\$")
        assertEquals(Json.parseToJsonElement(inicial), Json.parseToJsonElement(suyo))
        val claves = Json.parseToJsonElement(inicial).jsonObject["funciones"]!!.jsonObject.keys
        assertEquals("cada interruptor existe en el código", claves, Funcion.entries.map { it.clave }.toSet())
    }
}
