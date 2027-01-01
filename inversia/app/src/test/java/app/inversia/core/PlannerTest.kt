package app.inversia.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class PlannerTest {
    private fun usd(x: String) = BigDecimal(x)
    private fun pos(symbol: String, value: String) =
        Position(symbol, BigDecimal.ONE, usd(value), usd(value), usd(value))

    private fun ctx(
        positions: List<Position> = emptyList(),
        cash: String = "1000",
        budget: String = "1000",
        profile: RiskProfile = RiskProfile.EQUILIBRADO,
        themes: Set<ThemeId> = setOf(ThemeId.MAGNETS, ThemeId.CHIPS),
        tradable: Set<String> = Catalog.symbols.toSet(),
    ) = PlanContext(positions, usd(cash), usd(budget), profile, themes, tradable)

    private fun buy(symbol: String, amount: String) = Draft(symbol, Side.COMPRAR, usd(amount), "", emptyList())
    private fun sell(symbol: String, amount: String) = Draft(symbol, Side.VENDER, usd(amount), "", emptyList())

    @Test fun `cada perfil suma cien por ciento`() {
        RiskProfile.entries.forEach {
            val t = Planner.targets(it)
            assertEquals(1.0, t.core + t.bonds + t.satellites, 1e-9)
        }
    }

    @Test fun `la primera compra sigue el reparto del perfil`() {
        val plan = Planner.ruleBased(ctx()).associate { it.symbol to it.amount }
        assertEquals(setOf("VOO", "BND", "REMX", "SMH"), plan.keys)
        assertEquals(700.0, plan["VOO"]!!.toDouble(), 0.05)
        assertEquals(100.0, plan["BND"]!!.toDouble(), 0.05)
        assertEquals(100.0, plan["SMH"]!!.toDouble(), 0.05)
    }

    @Test fun `el plan por reglas pasa intacto por los topes`() {
        for (profile in RiskProfile.entries) for (budget in listOf("20", "100", "1000", "25000")) {
            val c = ctx(budget = budget, cash = "25000", profile = profile, themes = ThemeId.entries.toSet())
            val plan = Planner.ruleBased(c)
            assertTrue("$profile $budget", plan.isNotEmpty())
            assertEquals("$profile $budget", plan, Planner.enforce(c, plan))
            assertTrue(plan.sumOf { it.amount } <= usd(budget))
            assertTrue(plan.all { it.amount >= Planner.MIN_PROPOSAL })
        }
    }

    @Test fun `con poco dinero no lo parte en migajas`() {
        val plan = Planner.ruleBased(ctx(cash = "10", budget = "100"))
        assertEquals(listOf("VOO"), plan.map { it.symbol })
    }

    @Test fun `corrige primero lo que falta`() {
        val plan = Planner.ruleBased(ctx(positions = listOf(pos("SMH", "500")), cash = "200", budget = "200"))
        assertTrue(plan.none { it.symbol == "SMH" && it.side == Side.COMPRAR })
        assertTrue(plan.any { it.symbol == "SMH" && it.side == Side.VENDER })
    }

    @Test fun `lo que recorta un tope va a la base y no se pierde`() {
        // Chips ya llena casi todo el cupo de temas: a imanes le falta, pero no le cabe.
        val c = ctx(positions = listOf(pos("VOO", "1640"), pos("BND", "210"), pos("SMH", "450")), cash = "200", budget = "200")
        val plan = Planner.ruleBased(c).filter { it.side == Side.COMPRAR }
        assertEquals(200.0, plan.sumOf { it.amount }.toDouble(), 0.05)
        assertEquals(Planner.enforce(c, plan), plan)
    }

    @Test fun `nunca gasta mas que el efectivo ni que el presupuesto`() {
        val drafts = listOf(buy("VOO", "900"), buy("VTI", "900"))
        assertEquals(usd("300.00"), Planner.enforce(ctx(cash = "300", budget = "1000"), drafts).sumOf { it.amount })
        assertEquals(usd("50.00"), Planner.enforce(ctx(cash = "300", budget = "50"), drafts).sumOf { it.amount })
        assertTrue(Planner.enforce(ctx(cash = "-40"), drafts).isEmpty())
    }

    @Test fun `la ia no puede pasarse del tope por empresa ni por tema`() {
        val out = Planner.enforce(ctx(), listOf(buy("NVDA", "1000"), buy("AMD", "1000"), buy("SMH", "1000"), buy("MP", "1000")))
            .associate { it.symbol to it.amount.toDouble() }
        assertEquals(50.0, out["NVDA"]!!, 0.01)
        assertEquals(50.0, out["AMD"]!!, 0.01)
        assertEquals("el tema ya llegó a 10 %", null, out["SMH"])
        assertEquals(50.0, out["MP"]!!, 0.01)
    }

    @Test fun `el perfil tranquilo no recibe empresas sueltas`() {
        assertTrue(Planner.enforce(ctx(profile = RiskProfile.TRANQUILO), listOf(buy("NVDA", "20"))).isEmpty())
    }

    @Test fun `descarta simbolos desconocidos, repetidos o que no se negocian`() {
        val out = Planner.enforce(
            ctx(tradable = setOf("VOO", "XYZ")),
            listOf(buy("XYZ", "50"), buy("VTI", "50"), buy("VOO", "50"), buy("VOO", "50")),
        )
        assertEquals(listOf("VOO"), out.map { it.symbol })
        assertEquals(usd("50.00"), out.single().amount)
    }

    @Test fun `descarta montos negativos o nulos`() {
        assertTrue(Planner.enforce(ctx(), listOf(buy("VOO", "-50"), buy("VTI", "0"))).isEmpty())
        assertTrue(Planner.enforce(ctx(listOf(pos("VOO", "100"))), listOf(sell("VOO", "-50"))).isEmpty())
    }

    @Test fun `no vende mas de lo que hay`() {
        val c = ctx(positions = listOf(pos("SMH", "80")))
        assertEquals(usd("80.00"), Planner.enforce(c, listOf(sell("SMH", "500"))).single().amount)
        assertTrue(Planner.enforce(c, listOf(sell("NVDA", "500"))).isEmpty())
    }
}
