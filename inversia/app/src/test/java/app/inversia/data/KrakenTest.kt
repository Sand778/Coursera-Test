package app.inversia.data

import app.inversia.core.Mode
import app.inversia.core.OrderRequest
import app.inversia.core.OrderState
import app.inversia.core.Side
import app.inversia.data.BrokerException.Kind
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
import java.net.URLDecoder
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

class KrakenTest {
    private data class Call(val method: String, val params: Map<String, String>, val signature: String?)

    private val server = MockWebServer()
    private val calls = CopyOnWriteArrayList<Call>()

    /** Respuesta por método; el valor es el `result`, o un error si empieza por «E». */
    private val answers = mutableMapOf<String, (Call) -> Any>()
    private val secret = "kQH5HW/8p1uGOVjbgWA7FunAmGO8lsSUXNsu3eow76sz84Q18fWxnyRzBHCd3pd5nE9qa99HAZtuZuj6F1huXg=="
    private val id = "6d1b345e-2821-40e2-ad83-4ecb18a06876"
    private var clock = 1_800_000_000_000L
    private lateinit var api: KrakenApi
    private lateinit var broker: KrakenBroker

    private val allowed = listOf("query-funds", "query-open-trades", "query-closed-trades", "modify-trades", "close-trades")

    @Before fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl!!
                val body = request.body.readUtf8()
                val form = body.split("&").filter { "=" in it }
                    .associate { URLDecoder.decode(it.substringBefore("="), "UTF-8") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }
                val query = url.queryParameterNames.associateWith { url.queryParameter(it)!! }
                val call = Call(url.pathSegments.last(), form + query, request.getHeader("API-Sign"))
                if (url.pathSegments[1] == "private") {
                    assertEquals("La firma cubre justo lo enviado", KrakenApi.sign(secret, url.encodedPath, form.getValue("nonce"), body), call.signature)
                }
                calls += call
                return when (val a = answers[call.method]?.invoke(call) ?: "EGeneral:Unknown method") {
                    is MockResponse -> a
                    is String -> MockResponse().setBody(if (a.startsWith("E")) """{"error":["$a"]}""" else """{"error":[],"result":$a}""")
                    else -> error("respuesta")
                }
            }
        }
        server.start()
        answers["Time"] = { """{"unixtime":${clock / 1000},"rfc1123":"x"}""" }
        answers["GetApiKeyInfo"] = { """{"api_key_name":"x","permissions":[${allowed.joinToString(",") { p -> "\"$p\"" }}]}""" }
        answers["ClosedOrders"] = { """{"closed":{},"count":0}""" }
        answers["OpenOrders"] = { """{"open":{}}""" }
        answers["TradesHistory"] = { """{"trades":{}}""" }
        val http = OkHttpClient.Builder().readTimeout(300, TimeUnit.MILLISECONDS).build()
        api = KrakenApi(KrakenKeys("clave", secret), http, server.url("/"), retryPauses = listOf(1, 1), now = { clock })
        val market = KrakenMarket(KrakenApi(null, http, server.url("/"), listOf(1, 1)) { clock }) { clock }
        broker = KrakenBroker(api, market, { clock }, pause = { clock += it })
    }

    @After fun tearDown() = server.shutdown()

    private suspend fun expectFailure(block: suspend () -> Unit): BrokerException = try {
        block()
        fail("Debía fallar")
        error("")
    } catch (e: BrokerException) {
        e
    }

    private val buy = OrderRequest("BTC/USD", Side.COMPRAR, "inv-$id", qty = BigDecimal("0.0005"), limitPrice = BigDecimal("90900.1"))
    private fun closed(executed: String = "0.00050000", status: String = "closed") =
        """{"closed":{"OABC":{"status":"$status","opentm":1800000000.5,"cl_ord_id":"$id","vol":"0.00050000","vol_exec":"$executed","cost":"45.00000",
           "fee":"0.36","price":"90000.0","descr":{"pair":"XBTUSD","type":"buy","ordertype":"limit"}}},"count":1}"""
    private val lost = MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE)
    private fun sentOrders() = calls.filter { it.method == "AddOrder" }

    @Test fun `la firma coincide con el ejemplo oficial de Kraken`() {
        val body = "nonce=1616492376594&ordertype=limit&pair=XBTUSD&price=37500&type=buy&volume=1.25"
        assertEquals(
            "4/dpxb3iT4tp/ZCVEwSnEsLxx0bqyhLpdfOpc6fn7OR8+UClSV5n9E6aSS8MPtnRfp32bAb0nmbRn6H8ndwLUQ==",
            KrakenApi.sign(secret, "/0/private/AddOrder", "1616492376594", body),
        )
    }

    @Test fun `una clave privada mal copiada se explica`() {
        listOf("", "no es base64 %%").forEach {
            try {
                KrakenApi.sign(it, "/x", "1", "")
                fail()
            } catch (e: BrokerException) {
                assertEquals(Kind.CLAVES, e.kind)
            }
        }
    }

    @Test fun `los nombres de Kraken se traducen en los dos sentidos`() {
        assertEquals("XBTUSD", KrakenNames.ask("BTC/USD"))
        assertEquals("ETHUSD", KrakenNames.ask("ETH/USD"))
        listOf("XXBTZUSD", "XBTUSD", "XBT/USD", "BTC/USD", "XBT/ZUSD").forEach { assertEquals(it, "BTC/USD", KrakenNames.symbol(it)) }
        listOf("XETHZUSD", "ETHUSD").forEach { assertEquals(it, "ETH/USD", KrakenNames.symbol(it)) }
        assertEquals("DOGE/USD", KrakenNames.symbol("XDGUSD"))
        assertEquals("SOL/USD", KrakenNames.symbol("SOLUSD"))
        assertEquals("XTZ/USD", KrakenNames.symbol("XTZUSD"))
        assertNull(KrakenNames.symbol("XXBTZEUR"))
        assertEquals("BTC", KrakenNames.code("XBT.F"))
    }

    @Test fun `una clave que puede sacar dinero se rechaza`() = runTest {
        listOf("withdraw-funds", "add-withdraw-address", "update-withdraw-address").forEach { bad ->
            answers["GetApiKeyInfo"] = { """{"permissions":[${(allowed + bad).joinToString(",") { "\"$it\"" }}]}""" }
            val e = expectFailure { broker.checkKey() }
            assertEquals(Kind.CLAVES, e.kind)
            assertTrue(e.userMessage, "sacar dinero" in e.userMessage)
        }
    }

    @Test fun `si falta un permiso, dice cual marcar`() = runTest {
        answers["GetApiKeyInfo"] = { """{"permissions":["query-funds","query-open-trades","query-closed-trades","close-trades"]}""" }
        val e = expectFailure { broker.checkKey() }
        assertEquals("A la clave le falta marcar en Kraken: «Modify Orders».", e.userMessage)
    }

    @Test fun `una clave cambiada para sacar dinero tampoco puede comprar`() = runTest {
        answers["GetApiKeyInfo"] = { """{"permissions":["withdraw-funds"]}""" }
        expectFailure { broker.placeOrder(buy) }
        assertTrue(sentOrders().isEmpty())
    }

    @Test fun `la cuenta junta monedas, rendimientos y dolares`() = runTest {
        answers["BalanceEx"] = {
            """{"ZUSD":{"balance":"100.5000","hold_trade":"20.5000"},"USD.F":{"balance":"10.0000","hold_trade":"0"},
                "XXBT":{"balance":"0.0010000000","hold_trade":"0.0002"},"XBT.B":{"balance":"0.0010000000"},
                "SOL":{"balance":"0.0000000000","hold_trade":"0"},"AAPLx.T":{"balance":"3"}}"""
        }
        answers["Ticker"] = { """{"XXBTZUSD":{"a":["90010","1","1"],"b":["89990","1","1"],"c":["90000.0","0.1"],"o":"88000.0"}}""" }
        answers["TradesHistory"] = {
            """{"trades":{"T1":{"pair":"XXBTZUSD","time":1700000000.1,"type":"buy","cost":"120","fee":"0.96","vol":"0.0030000000"},
                "T2":{"pair":"XXBTZUSD","time":1700000100.1,"type":"sell","cost":"50","fee":"0.40","vol":"0.0010000000"}}}"""
        }
        val a = broker.account()
        assertEquals("290.50", a.equity.toPlainString())
        assertEquals("286.50", a.lastEquity.toPlainString())
        assertEquals("Lo apartado en órdenes no se puede gastar", "90.00", a.cashToInvest.toPlainString())

        val btc = broker.positions().single()
        assertEquals("BTC/USD", btc.symbol)
        assertEquals(0, btc.qty.compareTo(BigDecimal("0.002")))
        assertEquals("Ni lo apartado ni lo bloqueado se puede vender", 0, btc.available.compareTo(BigDecimal("0.0008")))
        assertEquals("Costo promedio con comisión: 120.96 × 2/3", "80.64", btc.costBasis.toPlainString())
        assertEquals("Dos lecturas seguidas usan una sola consulta", 1, calls.count { it.method == "BalanceEx" })
    }

    @Test fun `si las monedas no vinieron de ordenes, no inventa su costo`() = runTest {
        answers["BalanceEx"] = { """{"XXBT":{"balance":"0.5"}}""" }
        answers["Ticker"] = { """{"XXBTZUSD":{"c":["90000.0","0.1"],"o":["88000.0","1"]}}""" }
        val btc = broker.positions().single()
        assertFalse(btc.costKnown)
        assertEquals(BigDecimal.ZERO, btc.gain)
    }

    @Test fun `el historial largo se lee por paginas`() = runTest {
        answers["BalanceEx"] = { """{"XXBT":{"balance":"0.002"}}""" }
        answers["Ticker"] = { """{"XXBTZUSD":{"c":["90000.0","0.1"],"o":"88000.0"}}""" }
        answers["TradesHistory"] = { c ->
            fun t(name: String) = """{"$name":{"pair":"XBTUSD","time":1,"type":"buy","cost":"80","fee":"0","vol":"0.001"}}"""
            if (c.params["cursor"] == null) """{"trades":${t("A")},"cursor":{"next":"sig"}}""" else """{"trades":${t("B")},"cursor":null}"""
        }
        assertEquals("160.00", broker.positions().single().costBasis.toPlainString())
        assertEquals(listOf(null, "sig"), calls.filter { it.method == "TradesHistory" }.map { it.params["cursor"] })
    }

    @Test fun `una compra viaja con precio limite, hora limite e identificador`() = runTest {
        answers["AddOrder"] = { answers["ClosedOrders"] = { closed() }; """{"descr":{"order":"x"},"txid":["OABC"]}""" }
        val done = broker.placeOrder(buy)
        assertEquals(OrderState.COMPLETADA, done.state)
        assertEquals("inv-$id", done.clientOrderId)
        assertEquals("BTC/USD", done.symbol)
        assertEquals(0, done.filledValue!!.compareTo(BigDecimal("45")))
        val p = sentOrders().single().params
        assertEquals("limit", p["ordertype"])
        assertEquals("buy", p["type"])
        assertEquals("XBTUSD", p["pair"])
        assertEquals("0.0005", p["volume"])
        assertEquals("90900.1", p["price"])
        assertEquals("IOC", p["timeinforce"])
        assertEquals("fciq", p["oflags"])
        assertEquals(id, p["cl_ord_id"])
        assertEquals("2027-01-15T08:00:15Z", p["deadline"])
        assertNull("Nunca apalancado", p["leverage"])
    }

    @Test fun `si el precio se escapo, se cancela sin comprar`() = runTest {
        answers["AddOrder"] = { answers["ClosedOrders"] = { closed("0.00000000", "canceled") }; """{"txid":["OABC"]}""" }
        assertEquals(OrderState.CANCELADA, broker.placeOrder(buy).state)
        answers["ClosedOrders"] = { closed("0.00020000", "canceled") }
        assertEquals("Lo ejecutado en parte sí se compró", OrderState.COMPLETADA, broker.placeOrder(buy).state)
    }

    @Test fun `reintentar una orden que ya se ejecuto no compra dos veces`() = runTest {
        answers["ClosedOrders"] = { closed() }
        assertEquals(OrderState.COMPLETADA, broker.placeOrder(buy).state)
        assertTrue(sentOrders().isEmpty())
    }

    @Test fun `si se corta tras enviar, averigua si se ejecuto`() = runTest {
        answers["AddOrder"] = { answers["ClosedOrders"] = { closed() }; lost }
        assertEquals(OrderState.COMPLETADA, broker.placeOrder(buy).state)
        assertEquals("Una orden nunca se repite sola", 1, sentOrders().size)
    }

    @Test fun `si se corta y no llego, lo dice solo cuando ya no puede ejecutarse`() = runTest {
        answers["AddOrder"] = { lost }
        val start = clock
        val e = expectFailure { broker.placeOrder(buy) }
        assertEquals(Kind.SIN_CONEXION, e.kind)
        assertTrue("Esperó a que venciera la orden", clock - start >= 15_000)
        assertEquals(1, sentOrders().size)
    }

    @Test fun `si aparece justo antes de vencer, tambien la encuentra`() = runTest {
        answers["AddOrder"] = { lost }
        answers["ClosedOrders"] = { if (clock >= 1_800_000_015_000) closed() else """{"closed":{}}""" }
        assertEquals(OrderState.COMPLETADA, broker.placeOrder(buy).state)
    }

    @Test fun `si tampoco puede averiguarlo es incierto, y reintentar primero espera y busca`() = runTest {
        answers["AddOrder"] = { answers["ClosedOrders"] = { "EService:Unavailable" }; lost }
        assertEquals(Kind.INCIERTO, expectFailure { broker.placeOrder(buy) }.kind)

        answers["ClosedOrders"] = { closed() }
        val before = clock
        assertEquals(OrderState.COMPLETADA, broker.placeOrder(buy).state)
        assertTrue("Esperó a que el primer intento no pudiera ejecutarse", clock - before >= 15_000)
        assertEquals(1, sentOrders().size)
    }

    @Test fun `los rechazos se explican y no dejan dudas`() = runTest {
        mapOf(
            "EOrder:Insufficient funds" to Kind.SIN_FONDOS,
            "EOrder:Order minimum not met" to Kind.RECHAZADA,
            "EOrder:Rate limit exceeded" to Kind.LIMITE,
            "EAccount:Invalid permissions:BTC trading restricted for PA" to Kind.RECHAZADA,
            "EAPI:Invalid key" to Kind.CLAVES,
            "EGeneral:Permission denied" to Kind.CLAVES,
            "EService:Market in cancel_only mode" to Kind.RECHAZADA,
        ).forEach { (error, kind) ->
            answers["AddOrder"] = { error }
            assertEquals(error, kind, expectFailure { broker.placeOrder(buy) }.kind)
        }
    }

    @Test fun `con el reloj del telefono mal, toma la hora de Kraken y sigue`() = runTest {
        var refused = false
        answers["BalanceEx"] = { if (!refused) { refused = true; "EAPI:Invalid nonce" } else "{}" }
        broker.account()
        assertEquals(2, calls.count { it.method == "Time" })
        val nonces = calls.mapNotNull { it.params["nonce"]?.toLong() }
        assertEquals("Siempre crecientes", nonces.sorted().distinct(), nonces)
    }

    @Test fun `las consultas se repiten ante un fallo pasajero`() = runTest {
        var times = 0
        answers["BalanceEx"] = { if (times++ < 2) MockResponse().setResponseCode(502) else "{}" }
        broker.account()
        assertEquals(3, times)
    }

    @Test fun `una moneda retirada no deja sin precio a las demas`() = runTest {
        answers["Ticker"] = { c ->
            when {
                "DOTUSD" in c.params.getValue("pair") -> "EQuery:Unknown asset pair"
                else -> """{"XETHZUSD":{"c":["3000","1"],"o":"2900"}}"""
            }
        }
        assertEquals(setOf("ETH/USD"), broker.quotes(listOf("ETH/USD", "DOT/USD")).keys)
    }

    @Test fun `reglas de la moneda e historia semanal`() = runTest {
        answers["AssetPairs"] = {
            """{"XXBTZUSD":{"altname":"XBTUSD","wsname":"XBT/USD","pair_decimals":1,"lot_decimals":8,"ordermin":"0.00005","costmin":"0.5","tick_size":"0.1","status":"online"}}"""
        }
        val pair = broker.pair("BTC/USD")!!
        assertEquals("PA", calls.single { it.method == "AssetPairs" }.params["country_code"])
        assertEquals(BigDecimal("0.1"), pair.tick)
        assertEquals(BigDecimal("0.00005"), pair.minQty)
        assertTrue(pair.open)
        answers["AssetPairs"] = { """{"SOLUSD":{"status":"cancel_only"}}""" }
        assertFalse(broker.pair("SOL/USD")!!.open)
        answers["AssetPairs"] = { "{}" }
        assertNull("No se ofrece en Panamá", broker.pair("XRP/USD"))

        answers["OHLC"] = { """{"XXBTZUSD":[[1616662740,"52591.9","52599.9","52591.8","52599.9","52599.1","0.11",5],[1617267540,"1","1","1","53000.5","1","1",1]],"last":1616662920}""" }
        assertEquals(listOf(52599.9, 53000.5), broker.weeklyCloses(listOf("BTC/USD")).getValue("BTC/USD").map { it.value })
    }

    @Test fun `la comision sale en tanto por uno`() = runTest {
        answers["TradeVolume"] = { """{"currency":"ZUSD","volume":"0","fees":{"XXBTZUSD":{"fee":"0.8000","minfee":"0.1"}}}""" }
        assertEquals(0, broker.feeRate("BTC/USD").compareTo(BigDecimal("0.008")))
    }

    @Test fun `comprar con la orden preparada por la app`() = runTest {
        answers["AssetPairs"] = { """{"XXBTZUSD":{"lot_decimals":8,"ordermin":"0.00005","costmin":"0.5","tick_size":"0.1","status":"online"}}""" }
        answers["Ticker"] = { """{"XXBTZUSD":{"a":["90000.0","1","1"],"b":["89990.0","1","1"],"c":["90000.0","0.1"],"o":"88000.0"}}""" }
        answers["TradeVolume"] = { """{"fees":{"XXBTZUSD":{"fee":"0.8000"}}}""" }
        answers["BalanceEx"] = { """{"ZUSD":{"balance":"50.0000"}}""" }
        val p = Trader.prepare(broker, "BTC/USD", Side.COMPRAR, BigDecimal("50"), "inv-$id")
        assertEquals(Mode.REAL, p.mode)
        assertEquals(0, p.request.limitPrice!!.compareTo(BigDecimal("90900")))
        val reserved = p.request.qty!! * p.request.limitPrice!! * BigDecimal("1.008")
        assertTrue("Aun al peor precio alcanza el saldo", reserved <= BigDecimal("50"))
        assertTrue(p.approxAmount <= BigDecimal("50") && p.approxAmount > BigDecimal("49"))
    }
}
