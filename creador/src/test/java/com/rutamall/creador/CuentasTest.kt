package com.rutamall.creador

import com.rutamall.creador.acceso.Cerrojo
import com.rutamall.creador.config.CuentaPuntos
import com.rutamall.creador.config.Ediciones
import com.rutamall.creador.datos.Cobro
import com.rutamall.creador.oficina.EstadoCuenta
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
