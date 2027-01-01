package app.inversia.data

import app.inversia.ai.AiAdvisor
import app.inversia.ai.AiException
import app.inversia.ai.AiIdea
import app.inversia.ai.AiPlan
import app.inversia.core.Draft
import app.inversia.core.HistoryRange
import app.inversia.core.OrderRequest
import app.inversia.core.PastFacts
import app.inversia.core.PlanContext
import app.inversia.core.ProposalStatus
import app.inversia.core.Side
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.math.BigDecimal
import java.time.LocalDate

class ReviewFlowTest {
    @get:Rule val tmp = TemporaryFolder()
    private val day = LocalDate.of(2026, 12, 31)
    private lateinit var broker: DemoBroker
    private lateinit var book: JsonStore<ProposalBook>
    private lateinit var reviewer: Reviewer

    @Before fun setUp() {
        broker = DemoBroker(JsonStore(tmp.root.resolve("demo.json"), DemoState.serializer(), DemoState())) { day }
        book = JsonStore(tmp.root.resolve("p.json"), ProposalBook.serializer(), ProposalBook())
        reviewer = Reviewer(book, PriceHistory(JsonStore(tmp.root.resolve("h.json"), kotlinx.serialization.serializer(), emptyMap())))
    }

    private class FakeAi(val answer: suspend (PlanContext) -> AiPlan) : AiAdvisor {
        override suspend fun plan(ctx: PlanContext, facts: Map<String, PastFacts>) = answer(ctx)
        override suspend fun explore(topic: String): AiIdea = throw AiException("no")
        override suspend fun check() = Unit
    }

    @Test fun `el efectivo y las posiciones del ejemplo cuadran con el total`() = runTest {
        val a = broker.account()
        val total = a.cashToInvest + broker.positions().sumOf { it.marketValue }
        assertEquals(a.equity.toDouble(), total.toDouble(), 0.05)
        assertEquals(a.equity.toDouble(), broker.history(HistoryRange.TODO).last().value, 400.0)
    }

    @Test fun `revisar no compra nada por si solo`() = runTest {
        val before = broker.orders().size
        val r = reviewer.review(broker, Settings(), ai = null)
        assertTrue(r.proposals.isNotEmpty())
        assertEquals(before, broker.orders().size)
        assertTrue(r.proposals.all { it.status == ProposalStatus.PENDIENTE && it.estimates.size == 3 && it.past != null })
        assertTrue(r.proposals.filter { it.side == Side.COMPRAR }.sumOf { it.amount } <= BigDecimal(100))
    }

    @Test fun `lo que diga la ia pasa por los topes`() = runTest {
        val greedy = FakeAi { AiPlan("Todo a NVIDIA", listOf(Draft("NVDA", Side.COMPRAR, BigDecimal("999999"), "sube", emptyList()))) }
        val r = reviewer.review(broker, Settings(budgetUsd = 400), greedy)
        assertTrue(r.proposals.all { it.fromAi && it.amount < BigDecimal("150") })
    }

    @Test fun `si la ia falla usa las reglas y lo dice`() = runTest {
        val r = reviewer.review(broker, Settings(), FakeAi { throw AiException("Sin internet.") })
        assertTrue(r.note.startsWith("Sin internet."))
        assertTrue(r.proposals.isNotEmpty() && r.proposals.none { it.fromAi })
    }

    @Test fun `una revision nueva reemplaza lo pendiente pero conserva lo decidido`() = runTest {
        val first = reviewer.review(broker, Settings(), null).proposals
        reviewer.setStatus(first.first().id, ProposalStatus.APROBADA)
        reviewer.review(broker, Settings(), null)
        val ids = book.value.items.map { it.id }
        assertTrue(first.first().id in ids)
        assertTrue(first.drop(1).none { it.id in ids })
    }

    @Test fun `comprar y vender todo en el ejemplo`() = runTest {
        val buy = Trader.prepare(broker, "GLD", Side.COMPRAR, BigDecimal("50"), "x1")
        Trader.send(broker, buy)
        Trader.send(broker, buy) // mismo identificador: no compra dos veces
        val gld = broker.positions().single { it.symbol == "GLD" }
        assertEquals(50.0, gld.marketValue.toDouble(), 0.02)
        val sell = Trader.prepare(broker, "GLD", Side.VENDER, gld.marketValue, "x2")
        assertTrue(sell.closesPosition)
        Trader.send(broker, sell)
        assertTrue(broker.positions().none { it.symbol == "GLD" })
    }

    @Test fun `no deja gastar mas de lo disponible`() = runTest {
        try {
            Trader.prepare(broker, "VOO", Side.COMPRAR, BigDecimal("1000000"), "x")
            fail()
        } catch (e: BrokerException) {
            assertEquals(BrokerException.Kind.SIN_FONDOS, e.kind)
        }
    }

    @Test fun `una accion que no se fracciona se ajusta a unidades enteras`() = runTest {
        val whole = object : Broker by broker {
            override suspend fun asset(symbol: String) = broker.asset(symbol)!!.copy(fractionable = false)
        }
        broker.deposit(BigDecimal("5000"))
        val price = broker.quotes(listOf("VOO"))["VOO"]!!.price
        val p = Trader.prepare(whole, "VOO", Side.COMPRAR, BigDecimal.valueOf(price * 2.5), "x")
        assertEquals(BigDecimal(2), p.request.qty)
        try {
            Trader.prepare(whole, "VOO", Side.COMPRAR, BigDecimal.valueOf(price / 2), "x")
            fail()
        } catch (e: BrokerException) {
            assertTrue(e.userMessage.contains("acción completa"))
        }
    }

    @Test fun `una orden lleva dolares o cantidad pero no ambos`() {
        listOf({ OrderRequest("A", Side.COMPRAR, "x") }, { OrderRequest("A", Side.COMPRAR, "x", BigDecimal.ONE, BigDecimal.ONE) }).forEach {
            try {
                it()
                fail()
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    @Test fun `lo guardado sobrevive a cerrar la app y un archivo danado no la rompe`() {
        val f = tmp.root.resolve("s.json")
        JsonStore(f, Settings.serializer(), Settings()).update { it.copy(budgetUsd = 77) }
        assertEquals(77, JsonStore(f, Settings.serializer(), Settings()).value.budgetUsd)
        f.writeText("{no es json")
        assertEquals(Settings(), JsonStore(f, Settings.serializer(), Settings()).value)
    }
}
