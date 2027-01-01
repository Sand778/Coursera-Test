package com.rutamall.creador

import androidx.compose.foundation.layout.size
import com.rutamall.creador.acceso.Cerrojo
import com.rutamall.creador.config.CuentaPuntos
import com.rutamall.creador.config.Ediciones
import com.rutamall.creador.config.TextoApp
import com.rutamall.creador.config.TextoApp.Companion.busca
import com.rutamall.creador.datos.Cobro
import com.rutamall.creador.oficina.EstadoCuenta
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CuentasTest : Maqueta() {
    private val cobros =
        listOf(
            Cobro("1", "soho", null, "=SUMA(A1)", "Plan \"Impulso\", enero", 2_500, "2026-10-05", "2026-10-06"),
            Cobro("2", "soho", null, "Café", "Plan", 7_555, "2026-10-09", "2026-10-31"),
            Cobro("3", "soho", null, "Zapatos", "Plan", 1_000, "2026-09-30"),
            Cobro("4", "soho", null, "Otro mes", "Plan", 9_999, "2026-11-01", "2026-09-30"),
        )

    @Test
    fun el_estado_de_cuenta_suma_lo_cobrado_en_el_mes_y_la_parte_del_mall() {
        val e = EstadoCuenta("Soho Mall", YearMonth.of(2026, 10), cobros, 20.0)
        assertEquals(10_055L, e.cobrado)
        assertEquals(2_011L, e.parteMall)
        assertEquals("arrastra lo que se quedó debiendo", 1_000L, e.pendiente)
        val csv = e.csv()
        assertTrue(csv, "\"'=SUMA(A1)\",\"Plan \"\"Impulso\"\", enero\"" in csv)
        assertTrue(csv, "\"Total cobrado\",\"\",\"\",\"\",\"100.55\"" in csv)
    }

    @Test
    fun la_calculadora_dice_quien_paga_con_cada_regla() {
        val base = t.publicada.actual.puntos
        val (actual, sostenible) =
            Ediciones.reglas(c).map {
                val r =
                    base.copy(puntosPorDolar = it.puntosPorDolar, puntosPorDolarDescuento = it.puntosPorDolarDescuento)
                CuentaPuntos.de(1_000_000, r)
            }
        assertEquals(CuentaPuntos(1_000_000, 100_000, 10_000, 5_000), actual)
        assertEquals(-85_000L, actual.quedaApp)
        assertEquals(CuentaPuntos(100_000, 10_000, 10_000, 5_000), sostenible)
        assertEquals(5_000L, sostenible.quedaApp)
    }

    @Test
    fun el_cerrojo_se_cierra_a_los_cinco_minutos_sin_tocar() {
        var ahora = 0L
        val k = Cerrojo { ahora }
        assertFalse(k.abierto)
        k.abre()
        ahora += 4 * 60_000L
        k.toca()
        ahora += 4 * 60_000L
        k.revisa()
        assertTrue("el toque empieza la cuenta otra vez", k.abierto)
        ahora += 60_000L
        k.toca()
        assertFalse("un toque tarde no lo mantiene abierto", k.abierto)
    }

    @Test
    fun un_texto_cambiado_no_pierde_sus_huecos() {
        val todos = TextoApp.todos(c)
        assertTrue("${todos.size}", todos.size > 500)
        val t = todos.busca("sin limite de palabras que no existe")
        assertEquals(0, t.size)
        val n = todos.single { it.clave == "inicio_no_encontramos_en" }
        assertNull(n.problema("En %2${'$'}s no está %1${'$'}s"))
        assertNotNull("sin el hueco no diría qué se buscó", n.problema("No está en %2${'$'}s"))
        assertNotNull(n.problema("%1${'$'}s %2${'$'}s %3${'$'}s"))
        assertNotNull("un % suelto rompe el texto", n.problema("%1${'$'}s %2${'$'}s al 100 %"))
        // todos existen de verdad en la app
        todos.forEach { assertTrue(it.clave, c.resources.getIdentifier(it.clave, "string", c.packageName) != 0) }
    }
}
