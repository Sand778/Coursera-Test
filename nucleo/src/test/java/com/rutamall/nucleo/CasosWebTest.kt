package com.rutamall.nucleo

import com.rutamall.nucleo.datos.Buscador
import com.rutamall.nucleo.datos.lugar
import com.rutamall.nucleo.rutas.Indicaciones
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.Ruta
import com.rutamall.nucleo.rutas.Rutas
import java.io.File
import kotlin.random.Random
import kotlinx.serialization.Serializable
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lo que responde la app, guardado en `build/casos-web.json` para compararlo con la web.
 *
 * Se genera en cada corrida, con los mapas de ese día: por eso no se guarda en el repositorio. La comparación la hace
 * `node web/pruebas/rutas.test.mjs`.
 */
class CasosWebTest : ConTextos() {
    @Test
    fun `casos para comparar la web con la app`() {
        var rutas = 0
        val malls = TODOS.map { id ->
            val r = Random(id.hashCode())
            val m = mall(id)
            val motor = Rutas(m)
            val entradas = m.servicios.filter { it.kind == "exit" || it.kind == "elevator" || it.kind == "escalator" }
            val casos =
                List(POR_MALL) { k ->
                    val destino = m.locales.random(r)
                    val entrada = entradas.takeIf { k % 3 == 0 && it.isNotEmpty() }?.random(r)
                    val tienda = m.locales.random(r)
                    val origen = entrada?.lugar() ?: Lugar.de(tienda)
                    val accesible = k % 4 == 1
                    val ruta = motor.calcular(origen, Lugar.de(destino), accesible)
                    rutas++
                    Caso(
                        entrada?.id,
                        tienda.id.takeIf { entrada == null },
                        destino.id,
                        accesible,
                        ruta?.let { de(m, it) },
                    )
                }
            val buscador = Buscador(m.locales)
            val busquedas = (PALABRAS + List(25) { recorte(m.locales.random(r).name, r) }).distinct()
            Mall(id, casos, busquedas.associateWith { t -> buscador.buscar(t, limite = 20).map { it.id } })
        }
        assertTrue("$rutas", rutas >= 200)
        File("build/casos-web.json").writeText(json.encodeToString(malls))
    }

    private fun de(m: com.rutamall.nucleo.datos.Mall, r: Ruta): Respuesta {
        val frases = Indicaciones(m, r)
        return Respuesta(
            r.puntos.map { it.nodo },
            r.metros,
            r.segundos,
            r.minutos,
            r.pasos.map { Frase(frases.completa(it), frases.detalle(it), it.piso) },
        )
    }

    /** Un pedazo del nombre, a veces con un error de tecleo. */
    private fun recorte(nombre: String, r: Random): String {
        val n = nombre.take(r.nextInt(3, 12))
        return if (r.nextInt(3) == 0 && n.length > 4) n.removeRange(2, 3) else n
    }

    @Serializable private class Mall(val id: String, val rutas: List<Caso>, val busquedas: Map<String, List<String>>)

    @Serializable
    private class Caso(
        val punto: String?,
        val local: String?,
        val destino: String,
        val accesible: Boolean,
        val ruta: Respuesta?,
    )

    @Serializable
    private class Respuesta(
        val nodos: List<Int>,
        val metros: Int,
        val segundos: Int,
        val minutos: Int,
        val pasos: List<Frase>,
    )

    @Serializable private class Frase(val texto: String, val detalle: String, val piso: Int)

    private companion object {
        const val POR_MALL = 100
        val PALABRAS =
            listOf("", "contento", "zapatos", "pizza", "farmacia", "cine", "baño", "a", "h&m", "zzzz", "café")
    }
}
