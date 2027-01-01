package app.inversia.data

import app.inversia.core.AssetInfo
import app.inversia.core.HistoryRange
import app.inversia.core.Mode
import app.inversia.core.OrderRequest
import app.inversia.core.OrderState
import app.inversia.core.Side
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.util.concurrent.TimeUnit

class AlpacaBrokerTest {
    private val server = MockWebServer()
    private lateinit var broker: AlpacaBroker

    @Before fun setUp() {
        server.start()
        broker = AlpacaBroker(
            Mode.PRACTICA, AlpacaKeys("ID", "SECRET"),
            client = OkHttpClient.Builder().readTimeout(1, TimeUnit.SECONDS).build(),
            tradingUrl = server.url("/"), dataUrl = server.url("/"),
        )
    }

    @After fun tearDown() = server.shutdown()

    private fun json(body: String, code: Int = 200) = MockResponse().setResponseCode(code).setBody(body)
    private val order = """{"id":"o1","client_order_id":"c1","symbol":"VOO","asset_class":"us_equity","side":"buy",
        "status":"accepted","notional":"25.5","qty":null,"filled_qty":"0","filled_avg_price":null,"submitted_at":"2026-12-31T15:00:00Z"}"""

    private suspend fun expectFailure(block: suspend () -> Unit): BrokerException = try {
        block()
        fail("Debía fallar")
        error("")
    } catch (e: BrokerException) {
        e
    }

    @Test fun `la cuenta usa solo efectivo propio, nunca margen`() = runTest {
        server.enqueue(json("""{"equity":"1500.10","last_equity":"1490","cash":"400.00","non_marginable_buying_power":"350.25",
            "buying_power":"3000","pending_transfer_in":"20","trading_blocked":false,"account_blocked":false,"nuevo":1}"""))
        val a = broker.account()
        assertEquals(BigDecimal("350.25"), a.cashToInvest)
        assertEquals(BigDecimal("20"), a.pendingDeposits)
        assertEquals(BigDecimal("10.10"), a.dayChange)
        val r = server.takeRequest()
        assertEquals("/v2/account", r.path)
        assertEquals("ID", r.getHeader("APCA-API-KEY-ID"))
        assertEquals("SECRET", r.getHeader("APCA-API-SECRET-KEY"))
    }

    @Test fun `el efectivo negativo se muestra como cero`() = runTest {
        server.enqueue(json("""{"equity":"100","last_equity":"100","cash":"-50"}"""))
        assertEquals(BigDecimal.ZERO, broker.account().cashToInvest)
    }

    @Test fun `una compra viaja en dolares, a mercado y con identificador`() = runTest {
        server.enqueue(json(order))
        val placed = broker.placeOrder(OrderRequest("VOO", Side.COMPRAR, "c1", notional = BigDecimal("25.50")))
        assertEquals(OrderState.EN_ESPERA, placed.state)
        val r = server.takeRequest()
        assertEquals("POST /v2/orders", "${r.method} ${r.path}")
        assertEquals(
            """{"symbol":"VOO","side":"buy","type":"market","time_in_force":"day","client_order_id":"c1","notional":"25.50"}""",
            r.body.readUtf8(),
        )
    }

    @Test fun `si se corta tras enviar, averigua si la orden llego`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                if (request.method == "POST") MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE)
                else json(order).also { assertEquals("/v2/orders:by_client_order_id?client_order_id=c1", request.path) }
        }
        assertEquals("o1", broker.placeOrder(OrderRequest("VOO", Side.COMPRAR, "c1", notional = BigDecimal("25.50"))).id)
        assertEquals("solo un envío", 1, (1..server.requestCount).count { server.takeRequest().method == "POST" })
    }

    @Test fun `si se corta y la orden no existe, dice que no se envio`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                if (request.method == "POST") MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE)
                else json("""{"code":40410000,"message":"order not found"}""", 404)
        }
        val e = expectFailure { broker.placeOrder(OrderRequest("VOO", Side.COMPRAR, "c1", notional = BigDecimal("25"))) }
        assertEquals(BrokerException.Kind.SIN_CONEXION, e.kind)
    }

    @Test fun `si tampoco puede averiguarlo, avisa que es incierto`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE)
        }
        val e = expectFailure { broker.placeOrder(OrderRequest("VOO", Side.COMPRAR, "c1", notional = BigDecimal("25"))) }
        assertEquals(BrokerException.Kind.INCIERTO, e.kind)
    }

    @Test fun `un reintento duplicado devuelve la orden original`() = runTest {
        server.enqueue(json("""{"code":40010001,"message":"client_order_id must be unique"}""", 422))
        server.enqueue(json(order))
        assertEquals("o1", broker.placeOrder(OrderRequest("VOO", Side.COMPRAR, "c1", notional = BigDecimal("25"))).id)
    }

    @Test fun `distingue fondos insuficientes de claves malas`() = runTest {
        server.enqueue(json("""{"code":40310000,"message":"insufficient buying power"}""", 403))
        assertEquals(
            BrokerException.Kind.SIN_FONDOS,
            expectFailure { broker.placeOrder(OrderRequest("VOO", Side.COMPRAR, "c1", notional = BigDecimal("25"))) }.kind,
        )
        server.enqueue(json("""{"message":"forbidden."}""", 403))
        assertEquals(BrokerException.Kind.CLAVES, expectFailure { broker.account() }.kind)
        server.enqueue(MockResponse().setResponseCode(401))
        assertEquals(BrokerException.Kind.CLAVES, expectFailure { broker.account() }.kind)
    }

    @Test fun `los precios toleran datos faltantes`() = runTest {
        server.enqueue(json("""{"VOO":{"latestTrade":{"p":600.5,"t":"x"},"prevDailyBar":{"t":"x","c":590}},
            "REMX":{"latestTrade":null,"dailyBar":{"t":"x","c":70}},"NADA":null}"""))
        val q = broker.quotes(listOf("VOO", "REMX", "NADA"))
        assertEquals(setOf("VOO", "REMX"), q.keys)
        assertEquals(600.5 / 590 - 1, q["VOO"]!!.changePct, 1e-9)
        assertEquals(0.0, q["REMX"]!!.changePct, 0.0)
        assertTrue(server.takeRequest().path!!.contains("feed=iex"))
    }

    @Test fun `junta todas las paginas de la historia`() = runTest {
        server.enqueue(json("""{"bars":{"VOO":[{"t":"2026-12-07T05:00:00Z","c":1}]},"next_page_token":"abc"}"""))
        server.enqueue(json("""{"bars":{"VOO":[{"t":"2026-12-14T05:00:00Z","c":2}],"BND":[{"t":"2026-12-14T05:00:00Z","c":3}]},"next_page_token":null}"""))
        val bars = broker.weeklyCloses(listOf("VOO", "BND"))
        assertEquals(listOf(1.0, 2.0), bars["VOO"]!!.map { it.value })
        assertEquals(1, bars["BND"]!!.size)
        server.takeRequest()
        assertTrue(server.takeRequest().path!!.contains("page_token=abc"))
    }

    @Test fun `la historia de la cuenta empieza en el primer deposito`() = runTest {
        server.enqueue(json("""{"timestamp":[1,2,3,4],"equity":[0,null,100.5,101],"timeframe":"1D"}"""))
        assertEquals(listOf(100.5, 101.0), broker.history(HistoryRange.ANIO).map { it.value })
        assertEquals("/v2/account/portfolio/history?period=1A&timeframe=1D", server.takeRequest().path)
    }

    @Test fun `un activo que no existe es null y no un error`() = runTest {
        server.enqueue(json("""{"message":"asset not found for ZZZZ"}""", 404))
        assertNull(broker.asset("ZZZZ"))
    }

    @Test fun `cada modo apunta a su propio servidor`() {
        assertTrue(AlpacaBroker.PAPER_URL.contains("paper"))
        assertFalse(AlpacaBroker.LIVE_URL.contains("paper"))
    }

    @Test fun `la busqueda pone primero el simbolo exacto`() {
        fun a(s: String, n: String) = AssetInfo(s, n, true, true)
        val all = listOf(a("GOLD", "Barrick"), a("GLD", "SPDR Gold Shares"), a("AU", "AngloGold Ashanti"), a("X", "US Steel"))
        assertEquals(listOf("GOLD", "GLD", "AU"), AlpacaBroker.rankSearch(all, "gold").map { it.symbol })
    }
}
