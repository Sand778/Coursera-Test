package app.inversia.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CryptoPlannerTest {
    private fun held(symbol: String, usd: String) = Position(symbol, BigDecimal.ONE, BigDecimal(usd), BigDecimal(usd), BigDecimal(usd))

    private fun plan(
        profile: RiskProfile = RiskProfile.ATREVIDO, wealth: String = "10000", cash: String = "1000", budget: String = "500",
        positions: List<Position> = emptyList(), tradable: Set<String> = setOf("BTC/USD", "ETH/USD", "SOL/USD"),
    ) = CryptoPlanner.plan(CryptoContext(positions, BigDecimal(cash), BigDecimal(wealth), BigDecimal(budget), profile, tradable))

    @Test fun `propone una parte pequena y empieza por bitcoin`() {
        val d = plan().single()
        assertEquals("BTC/USD", d.symbol)
        assertEquals("Una quinta parte del presupuesto", "100.00", d.amount.toPlainString())
        assertTrue(d.risks.isNotEmpty())
    }

    @Test fun `nunca pasa del tope del perfil, del saldo ni propone migajas`() {
        assertEquals("50.00", plan(positions = listOf(held("BTC/USD", "450"))).single().amount.toPlainString())
        assertEquals("30.00", plan(cash = "30").single().amount.toPlainString())
        assertTrue(plan(positions = listOf(held("BTC/USD", "495"))).isEmpty())
        assertTrue(plan(cash = "9.99").isEmpty())
        assertTrue(plan(wealth = "0").isEmpty())
    }

    @Test fun `al perfil tranquilo no le propone comprar`() = assertTrue(plan(RiskProfile.TRANQUILO).isEmpty())

    @Test fun `equilibra con ethereum y respeta lo que no se ofrece`() {
        assertEquals("ETH/USD", plan(positions = listOf(held("BTC/USD", "200"))).single().symbol)
        assertEquals("BTC/USD", plan(positions = listOf(held("BTC/USD", "200")), tradable = setOf("BTC/USD")).single().symbol)
        assertTrue(plan(tradable = emptySet()).isEmpty())
    }

    @Test fun `si cripto crecio demasiado propone vender hasta el tope`() {
        val d = plan(RiskProfile.EQUILIBRADO, positions = listOf(held("SOL/USD", "3000"), held("BTC/USD", "100"))).single()
        assertEquals(Side.VENDER, d.side)
        assertEquals("SOL/USD", d.symbol)
        assertEquals("2900.00", d.amount.toPlainString())
    }

    @Test fun `los simbolos no se confunden con acciones`() {
        assertEquals(Market.CRIPTO, Market.of("SOL/USD"))
        assertEquals(Market.BOLSA, Market.of("SOL"))
        assertEquals(listOf("BTC/USD"), Crypto.search("bit").map { it.symbol })
        assertEquals(listOf("BTC/USD"), Crypto.search("btc").map { it.symbol })
        assertTrue(Crypto.search("b").isEmpty())
    }

    @Test fun `la estimacion no promete ganancias en cripto`() {
        val closes = List(200) { 100 * Math.exp(0.01 * it + if (it % 2 == 0) 0.1 else 0.0) }
        Estimator.estimates(closes, AssetClass.of("BTC/USD"))!!.forEach {
            assertEquals(0.0, it.mid, 1e-9)
            assertEquals(0.5, it.lossChance, 1e-6)
            assertTrue(it.low < -0.2)
        }
    }
}
