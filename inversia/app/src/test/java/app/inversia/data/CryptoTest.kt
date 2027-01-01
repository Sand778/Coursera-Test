package app.inversia.data

import app.inversia.core.Mode
import app.inversia.core.OrderState
import app.inversia.core.Quote
import app.inversia.core.Side
import app.inversia.core.ValuePoint
import app.inversia.testStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.math.BigDecimal
import java.time.LocalDate

class CryptoTest {
    @get:Rule val tmp = TemporaryFolder()
    private val day = LocalDate.of(2027, 1, 4)

    private class FixedMarket(var ask: String = "100", var bid: String = "99", var open: Boolean = true) : CryptoMarket {
        override suspend fun quotes(symbols: Collection<String>) = symbols.associateWith { Quote(bid.toDouble(), 90.0) }
        override suspend fun weeklyCloses(symbols: Collection<String>) = emptyMap<String, List<ValuePoint>>()
        override suspend fun pair(symbol: String) =
            CryptoPair(symbol, qtyDecimals = 4, tick = BigDecimal("0.5"), minQty = BigDecimal("0.01"), minCost = BigDecimal("0.5"), open = open)
        override suspend fun book(symbol: String) = Book(BigDecimal(bid), BigDecimal(ask))
    }

    private val market = FixedMarket()
    private val broker by lazy {
        SimulatedCryptoBroker(Mode.PRACTICA, testStore(tmp.root.resolve("c.json"), DemoState.serializer(), DemoState()), market, { day }) {
            DemoState(listOf(DemoTrade("d", "d", day.toEpochDay(), cash = "1000.00")))
        }
    }

    private suspend fun message(block: suspend () -> Unit): String = try {
        block()
        fail("Debía fallar")
        ""
    } catch (e: BrokerException) {
        e.userMessage
    }

    @Test fun `comprar incluye la comision en el monto escrito`() = runTest {
        val p = Trader.prepare(broker, "BTC/USD", Side.COMPRAR, BigDecimal("50"), "a")
        assertEquals("0.496", p.request.qty!!.toPlainString())
        assertEquals("101", p.request.limitPrice!!.toPlainString())
        assertEquals("50.00", p.approxAmount.toPlainString())
        assertEquals("0.40", p.fee!!.toPlainString())
        assertEquals(OrderState.COMPLETADA, Trader.send(broker, p).state)
        Trader.send(broker, p) // el mismo identificador no compra dos veces
        assertEquals("950.00", broker.account().cashToInvest.toPlainString())
        assertEquals("50.00", broker.positions().single().costBasis.toPlainString())
    }

    @Test fun `vender todo deja la moneda en cero`() = runTest {
        Trader.send(broker, Trader.prepare(broker, "BTC/USD", Side.COMPRAR, BigDecimal("50"), "a"))
        val held = broker.positions().single()
        val sell = Trader.prepare(broker, "BTC/USD", Side.VENDER, held.marketValue, "b")
        assertTrue(sell.closesPosition)
        assertEquals(0, sell.request.qty!!.compareTo(held.qty))
        assertEquals("98.5", sell.request.limitPrice!!.toPlainString())
        Trader.send(broker, sell)
        assertTrue(broker.positions().isEmpty())
        assertEquals("998.71", broker.account().cashToInvest.toPlainString())
    }

    @Test fun `si el precio se mueve mas de 1 por ciento no compra nada`() = runTest {
        val p = Trader.prepare(broker, "BTC/USD", Side.COMPRAR, BigDecimal("50"), "a")
        market.ask = "101.5"
        assertEquals(OrderState.CANCELADA, Trader.send(broker, p).state)
        assertEquals("1000.00", broker.account().cashToInvest.toPlainString())
    }

    @Test fun `con todo el saldo deja margen por si sube`() = runTest {
        val p = Trader.prepare(broker, "BTC/USD", Side.COMPRAR, BigDecimal("1000"), "a")
        market.ask = "101"
        assertEquals(OrderState.COMPLETADA, Trader.send(broker, p).state)
        assertTrue(p.note!!.contains("1 %"))
    }

    @Test fun `explica minimos, saldo y pausas`() = runTest {
        assertEquals("El mínimo para BTC es cerca de $1.01.", message { Trader.prepare(broker, "BTC/USD", Side.COMPRAR, BigDecimal("0.50"), "a") })
        assertTrue(message { Trader.prepare(broker, "BTC/USD", Side.COMPRAR, BigDecimal("1001"), "a") }.startsWith("Tienes $1,000.00"))
        assertEquals("Ya no tienes ETH en tu cartera.", message { Trader.prepare(broker, "ETH/USD", Side.VENDER, BigDecimal("5"), "a") })
        market.open = false
        assertTrue(message { Trader.prepare(broker, "BTC/USD", Side.COMPRAR, BigDecimal("50"), "a") }.contains("pausa"))
    }

    @Test fun `una parte apartada en Kraken no se vende`() = runTest {
        Trader.send(broker, Trader.prepare(broker, "BTC/USD", Side.COMPRAR, BigDecimal("50"), "a"))
        var free = BigDecimal("0.1")
        val partly = object : CryptoBroker by broker {
            override suspend fun positions() = broker.positions().map { it.copy(available = free) }
        }
        val p = Trader.prepare(partly, "BTC/USD", Side.VENDER, BigDecimal("49.10"), "b")
        assertEquals(0, p.request.qty!!.compareTo(free))
        assertFalse(p.closesPosition)
        assertTrue(p.note!!.contains("apartada"))
        free = BigDecimal.ZERO
        assertTrue(message { Trader.prepare(partly, "BTC/USD", Side.VENDER, BigDecimal("10"), "c") }.contains("Libéralos"))
    }

    @Test fun `el ejemplo arranca con precios reconocibles y cuadra`() = runTest {
        val invented = InventedMarket { day }
        val demo = SimulatedCryptoBroker(Mode.EJEMPLO, testStore(tmp.root.resolve("e.json"), DemoState.serializer(), DemoState()), invented, { day }, invented::sample)
        assertEquals(80_000.0, invented.priceOn("BTC/USD", LocalDate.of(2026, 6, 1).toEpochDay()), 0.01)
        val a = demo.account()
        assertEquals("165.00", a.cashToInvest.toPlainString())
        assertEquals(a.equity.toDouble(), 165 + demo.positions().sumOf { it.marketValue }.toDouble(), 0.02)
        assertEquals(521, demo.weeklyCloses(listOf("ETH/USD")).getValue("ETH/USD").size)
    }
}
