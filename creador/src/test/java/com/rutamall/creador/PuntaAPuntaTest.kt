package com.rutamall.creador

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import com.rutamall.creador.datos.Ficha
import com.rutamall.creador.datos.recorrido
import com.rutamall.nucleo.config.Configuraciones
import com.rutamall.nucleo.datos.Mapas
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.movido
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.Rutas
import com.rutamall.nucleo.servidor.Servidor
import com.rutamall.nucleo.ui.comun.resumen
import java.io.File
import java.util.zip.ZipInputStream
import kotlin.math.hypot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lo que pide la fase: recorrer Metromall, corregir, exportar y ver el cambio en la app pública. Sin servidor. */
class PuntaAPuntaTest : Maqueta() {
    private val copia = File("build/punta-a-punta")

    private fun construye() {
        val p = ProcessBuilder("python3", "tools/construir_datos.py").directory(copia).redirectErrorStream(true).start()
        val salida = p.inputStream.bufferedReader().readText()
        assertEquals("construir_datos.py necesita tools/requisitos.txt:\n$salida", 0, p.waitFor())
    }

    @Test
    fun lo_corregido_en_el_mall_llega_a_la_app_publica() = runBlocking {
        copia.deleteRecursively()
        File("../tools").copyRecursively(File(copia, "tools"))
        File("../data").copyRecursively(File(copia, "data"))

        val m = t.mapas.mall("metromall")
        val (bien, movido, cerrado, propio) = recorrido(m).flatMap { it.locales }
        t.repaso.estaBien(bien, m.id)
        val destino = m.locales.first { it.piso == movido.piso && hypot(it.x - movido.x, it.y - movido.y) > 40 }
        t.repaso.mueve(movido.id, m.id, movido.piso, Punto(destino.x, destino.y))
        t.repaso.yaNoExiste(cerrado.id, m.id)
        t.repaso.ficha(propio, propio.id, m.id, Ficha.de(propio).copy(telefono = "200-0000"))
        val nuevo = t.repaso.abrio(m, "Tienda de Prueba", "moda", destino.piso, Punto(destino.x + 2, destino.y))
        val abajo = m.pisos.map { it.id }
        t.repaso.agrega(m.id, "elevator", "Elevador de prueba", abajo, Punto(destino.x, destino.y + 2))
        val b = t.ediciones.copias.first().borrador
        t.ediciones.publica("publico", b.copy(funciones = b.funciones + ("resenas" to false)), "Apagar reseñas")

        ZipInputStream(t.salida.archivo(t.salida.resumen()).inputStream()).use { z ->
            generateSequence { z.nextEntry }.forEach { File(copia, it.name).writeBytes(z.readBytes()) }
        }
        construye()

        // la app pública descarga lo que quedó en data/v1
        val publicado = { u: String -> File(copia, "data/v1/" + u.substringAfterLast('/')).readBytes() }
        val mapas = Mapas(c, "x/", publicado)
        val r = mapas.actualizar()
        assertEquals(Mapas.Resultado.Nuevos(listOf("Metromall")), r)
        val n = mapas.mall("metromall")
        assertEquals(4, n.porId.getValue(bien.id).conf)
        val p = n.porId.getValue(movido.id)
        assertEquals(listOf(4, destino.x, destino.y), listOf(p.conf, p.x, p.y))
        assertNull(n.porId[cerrado.id])
        assertEquals("200-0000", n.porId.getValue(propio.id).phone)
        assertEquals("Tienda de Prueba", n.porId.getValue(nuevo).name)
        assertEquals(abajo.size, n.servicios.count { it.name == "Elevador de prueba" })
        assertNotNull(
            "hay ruta hasta el local nuevo",
            Rutas(n).calcular(Lugar.de(p), Lugar.de(n.porId.getValue(nuevo))),
        )
        // y es lo mismo que se veía en el Creador antes de publicar
        val visto = t.repaso.mall("metromall").first().mall
        assertEquals(
            visto.locales.map { listOf(it.id, it.x, it.y, it.conf) }.toSet(),
            n.locales.map { listOf(it.id, it.x, it.y, it.conf) }.toSet(),
        )

        val config = Configuraciones(c, Servidor(c, "", ""), base = "x/", pedir = publicado)
        assertTrue(config.actualizar())
        assertEquals(false, config.actual.funciones["resenas"])
    }
}
