package app.inversia.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

class EstimatorTest {
    /** Sube y baja alternadamente: su volatilidad semanal es conocida. */
    private fun zigzag(weeks: Int, step: Double, trend: Double = 0.0): List<Double> {
        var p = 100.0
        return List(weeks) { i -> p.also { p *= exp(trend + if (i % 2 == 0) step else -step) } }
    }

    @Test fun `la volatilidad coincide con la de una serie conocida`() {
        assertEquals(0.03 * sqrt(52.0), Estimator.volatility(zigzag(521, 0.03))!!, 0.001)
    }

    @Test fun `sin un anio de historia no hay estimacion`() {
        assertNull(Estimator.estimates(zigzag(52, 0.03), AssetClass.ACCIONES))
        assertNull(Estimator.pastFacts(zigzag(30, 0.03)))
        assertNotNull(Estimator.estimates(zigzag(60, 0.03), AssetClass.ACCIONES))
    }

    @Test fun `un pasado espectacular no mejora la estimacion`() {
        val flat = Estimator.estimates(zigzag(521, 0.04), AssetClass.ACCIONES)!!
        val rocket = Estimator.estimates(zigzag(521, 0.04, trend = 0.01), AssetClass.ACCIONES)!!
        flat.zip(rocket).forEach { (a, b) -> assertEquals(a.mid, b.mid, 0.001) }
    }

    @Test fun `mas riesgo abre el rango y sube la probabilidad de perder`() {
        val calm = Estimator.estimates(zigzag(521, 0.02), AssetClass.ACCIONES)!!
        val wild = Estimator.estimates(zigzag(521, 0.08), AssetClass.ACCIONES)!!
        calm.zip(wild).forEach { (c, w) ->
            assertTrue(w.low < c.low)
            assertTrue(w.high > c.high)
            assertTrue(w.lossChance > c.lossChance)
        }
    }

    @Test fun `el rango esta ordenado y nunca pierde mas del total`() {
        for (kind in AssetClass.entries) for (e in Estimator.estimates(zigzag(521, 0.1), kind)!!) {
            assertTrue(e.low > -1.0)
            assertTrue(e.low < e.mid && e.mid < e.high)
            assertTrue(e.lossChance in 0.0..1.0)
        }
    }

    @Test fun `coincide con el calculo a mano para un anio`() {
        val sigma = 0.025 * sqrt(52.0)
        val closes = zigzag(5201, 0.025)
        val year = Estimator.estimates(closes, AssetClass.ACCIONES)!!.first { it.horizon == Horizon.UN_ANIO }
        val center = ln(1.06) - sigma * sigma / 2
        assertEquals(exp(center) - 1, year.mid, 1e-4)
        assertEquals(exp(center - 1.28155 * sigma) - 1, year.low, 1e-4)
        assertEquals(0.5, Estimator.normalCdf(0.0), 1e-6)
        assertEquals(0.975, Estimator.normalCdf(1.959964), 1e-5)
        assertEquals(0.025, Estimator.normalCdf(-1.959964), 1e-5)
    }

    @Test fun `la peor caida mide de maximo a minimo`() {
        val closes = List(60) { 100.0 } + listOf(200.0, 150.0, 90.0, 120.0, 210.0)
        assertEquals(90.0 / 200 - 1, Estimator.pastFacts(closes)!!.worstDrop, 1e-9)
    }

    @Test fun `con menos de tres anios no dice cuantos anios gano`() {
        assertNull(Estimator.pastFacts(zigzag(120, 0.02))!!.winningYearsOfTen)
        assertEquals(10, Estimator.pastFacts(zigzag(521, 0.02, trend = 0.002))!!.winningYearsOfTen)
    }

    @Test fun `diez de cada diez solo si nunca perdio`() {
        // Sube siempre salvo un único tramo malo al final: redondeado daría 10, pero hubo un año en pérdida.
        val closes = List(500) { 100 * Math.pow(1.002, it.toDouble()) } + List(5) { 100 * Math.pow(1.002, 499.0) * (0.85 - it * 0.01) }
        val facts = Estimator.pastFacts(closes)!!
        assertTrue(facts.worstYear!! < 0)
        assertEquals(9, facts.winningYearsOfTen)
    }
}
