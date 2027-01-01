package com.rutamall.nucleo

import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.horarioTexto
import com.rutamall.nucleo.rutas.Indicaciones
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.Rutas
import com.rutamall.nucleo.textos.Textos
import com.rutamall.nucleo.textos.txt
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

class TextosTest : ConTextos() {
    private val res = File("src/main/res")

    private fun leer(f: String): Map<String, String> =
        Regex("<string name=\"(\\w+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .findAll(File(res, f).readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    private fun huecos(s: String) = Regex("%\\d\\\$s").findAll(s).map { it.value }.sorted().toList()

    @After
    fun limpia() {
        Textos.cambios = emptyMap()
    }

    @Test
    fun `cada texto traducido tiene los mismos huecos`() {
        val es = leer("values/strings.xml")
        val en = leer("values-en/strings.xml")
        assertEquals(es.keys, en.keys)
        for ((k, v) in es) assertEquals(k, huecos(v), huecos(en.getValue(k)))
    }

    @Test
    fun `no quedan textos sin usar ni textos sueltos en las pantallas`() {
        val codigo = File("src/main/java").walk().filter { it.extension == "kt" }.associate { it.name to it.readText() }
        val todo = codigo.values.joinToString("\n")
        val sobran =
            (leer("values/strings.xml") + leer("values/textos_es.xml")).keys.filter {
                !Regex("R\\.string\\.$it\\b").containsMatchIn(todo)
            }
        assertTrue("$sobran", sobran.isEmpty())
        val sueltos = codigo.flatMap { (n, c) ->
            Regex("Text\\(\\s*\"[A-ZÁÉÍÓÚ¿¡]+[a-zñáéíóú][^\"$]*\"").findAll(c).map { "$n ${it.value}" }
        }
        assertTrue("$sueltos", sueltos.isEmpty())
    }

    @Test
    fun `los duenos cambian un texto y uno mal escrito no rompe nada`() {
        Textos.cambios =
            mapOf("comun_volver" to "Atrás", "ruta_llegaste_a" to "¡Aquí está %1\$s!", "ruta_min" to "%9\$d")
        assertEquals("Atrás", txt(R.string.comun_volver))
        assertEquals("¡Aquí está Tacontento!", txt(R.string.ruta_llegaste_a, "Tacontento"))
        assertEquals("5 min", txt(R.string.ruta_min, 5))
    }

    @Test
    @Config(qualifiers = "en")
    fun `en ingles la ruta y el horario se leen en ingles`() {
        val m = mall("metromall")
        val e = m.servicios.first { it.kind == "exit" && it.piso == 1 }
        val destino = Lugar.de(m.locales.first { it.name == "Tacontento" })
        val r = Rutas(m).calcular(Lugar(e.name, listOf(e.nodo), Punto(e.x, e.y), e.piso), destino)!!
        val frases = Indicaciones(m, r).let { i -> r.pasos.map(i::completa) }
        println(frases.joinToString("\n"))
        assertTrue(frases.last().startsWith("You arrived at Tacontento"))
        assertTrue(frases.none { f -> listOf("Gira", "camina", "Sube", "derecha", "izquierda").any { it in f } })
        assertEquals("Mon".take(1), horarioTexto(m.hours).first().first.take(1))
    }
}
