package app.inversia.ui

import app.inversia.Graph
import app.inversia.MemoryVault
import app.inversia.ai.AiAdvisor
import app.inversia.ai.AiAsset
import app.inversia.ai.AiException
import app.inversia.ai.AiIdea
import app.inversia.ai.AiPlan
import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.core.OrderRequest
import app.inversia.core.PastFacts
import app.inversia.core.PlanContext
import app.inversia.core.ProposalStatus
import app.inversia.core.Side
import app.inversia.data.Broker
import app.inversia.data.BrokerException
import app.inversia.data.BrokerException.Kind
import app.inversia.data.CryptoBroker
import app.inversia.data.CryptoMarket
import app.inversia.data.DemoState
import app.inversia.data.InventedMarket
import app.inversia.data.Secret
import app.inversia.data.SimulatedCryptoBroker
import app.inversia.testStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.math.BigDecimal
import java.util.concurrent.Executors
import kotlin.coroutines.CoroutineContext

/** El ejemplo con un fallo programable al enviar, para simular cortes de red. */
private class FlakyBroker(private val inner: Broker, override val mode: Mode) : Broker by inner {
    val sent = mutableListOf<OrderRequest>()
    var failNext: BrokerException? = null
    var rejectsKeys = false
    override suspend fun account() =
        if (rejectsKeys) throw BrokerException(Kind.CLAVES, "Alpaca no reconoce esas claves.") else inner.account()

    override suspend fun placeOrder(request: OrderRequest): Order {
        sent += request
        failNext?.let { failNext = null; throw it }
        return inner.placeOrder(request)
    }
}

/** Una cuenta de Kraken de mentira que responde como si fuera real. */
private class FakeKraken(private val inner: CryptoBroker) : CryptoBroker by inner {
    override val mode = Mode.REAL
    var canWithdraw = false
    var down = false
    val sent = mutableListOf<OrderRequest>()
    override suspend fun checkKey() {
        if (canWithdraw) throw BrokerException(Kind.CLAVES, "Por seguridad no acepto esa clave.")
    }
    override suspend fun account() = if (down) throw BrokerException(Kind.SIN_CONEXION, "No pude conectar con Kraken.") else inner.account()
    override suspend fun placeOrder(request: OrderRequest): Order { sent += request; return inner.placeOrder(request) }
}

private class FakeAi : AiAdvisor {
    var failure: AiException? = null
    override suspend fun plan(ctx: PlanContext, facts: Map<String, PastFacts>) = AiPlan("Resumen de prueba", emptyList())
    override suspend fun explore(topic: String) = AiIdea("Explicación", "Riesgo", listOf(AiAsset("NVDA", false, "Chips"), AiAsset("INVENTADO", false, "No existe")))
    override suspend fun check() { failure?.let { throw it } }
}

/** Un solo hilo que no se hace cola a sí mismo, igual que el principal de Android. */
private class OneThread : CoroutineDispatcher() {
    private var thread: Thread? = null
    private val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "principal").also { thread = it } }
    override fun isDispatchNeeded(context: CoroutineContext) = Thread.currentThread() !== thread
    override fun dispatch(context: CoroutineContext, block: Runnable) = executor.execute(block)
    fun close() = executor.shutdown()
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private val main = OneThread()
    @get:Rule val tmp = TemporaryFolder()
    private val vault = MemoryVault()
    private val ai = FakeAi()
    private lateinit var graph: Graph
    private lateinit var broker: FlakyBroker
    private lateinit var vm: MainViewModel
    private lateinit var kraken: FakeKraken
    private val coins = InventedMarket()
    private var danger: String? = null
    private var coinsDown = false

    @Before
    fun setUp() {
        Dispatchers.setMain(main)
        graph = Graph(
            tmp.newFolder(), tmp.newFolder(), vault, danger = { danger },
            makeBroker = { mode, _ -> if (broker.mode == mode) broker else error("modo") }, makeAi = { ai },
            makeKraken = { kraken },
            cryptoPrices = object : CryptoMarket by coins {
                override suspend fun quotes(symbols: Collection<String>) =
                    if (coinsDown) throw BrokerException(Kind.SIN_CONEXION, "Sin conexión.") else coins.quotes(symbols)
            },
        )
        kraken = FakeKraken(SimulatedCryptoBroker(Mode.PRACTICA, testStore(tmp.root.resolve("k.json"), DemoState.serializer(), DemoState()), coins, seed = coins::sample))
        broker = FlakyBroker(graph.demo, Mode.REAL)
        act { vm = MainViewModel(graph) }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        main.close()
    }

    /** Toca la pantalla: como en el teléfono, todo lo que hace el usuario pasa por el hilo principal. */
    private fun act(block: () -> Unit) = runBlocking(main) { block() }

    private fun waitFor(what: String, check: (UiState) -> Boolean): UiState = runBlocking {
        try {
            withTimeout(10_000) { vm.ui.first(check) }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            throw AssertionError("No llegó: $what. Estado: ${vm.ui.value}", e)
        }
    }

    private fun goLive() {
        act { vm.connectAlpaca(Mode.REAL, " id ", " secreto ") }
        waitFor("conexión") { it.connect.saved }
        waitFor("cartera real") { it.portfolio is Load.Ready && Mode.REAL in it.connected }
    }

    @Test
    fun `las claves solo se guardan si el broker las acepta`() {
        broker.rejectsKeys = true
        act { vm.connectAlpaca(Mode.REAL, "id", "mala") }
        assertEquals("Alpaca no reconoce esas claves.", waitFor("error") { it.connect.error != null }.connect.error)
        assertTrue(vault.keys.isEmpty())
        assertEquals(Mode.EJEMPLO, vm.settings.value.mode)

        broker.rejectsKeys = false
        goLive()
        assertEquals("id", vault.map[Secret.ALPACA_LIVE_ID])
        assertEquals("secreto", vault.map[Secret.ALPACA_LIVE_SECRET])
        assertEquals(Mode.REAL, vm.settings.value.mode)
    }

    @Test
    fun `revisar no compra nada y aprobar compra una sola vez`() {
        goLive()
        act { vm.review() }
        waitFor("fin de revisión") { !it.reviewing }
        val idea = vm.proposals.value.items.first { it.status == ProposalStatus.PENDIENTE }
        assertTrue("Revisar no debe enviar órdenes", broker.sent.isEmpty())

        act { vm.openOrder(idea) }
        val ready = waitFor("orden preparada") { it.order?.prepared != null && !it.order.busy }
        assertEquals(0, idea.amount.compareTo(ready.order!!.prepared!!.approxAmount))
        assertTrue("Preparar no debe enviar órdenes", broker.sent.isEmpty())

        act { vm.sendOrder() }
        waitFor("orden enviada") { it.order?.done != null }
        assertEquals(1, broker.sent.size)
        assertEquals(ProposalStatus.APROBADA, vm.proposals.value.items.first { it.id == idea.id }.status)
    }

    @Test
    fun `tras un corte de red se reintenta la misma orden`() {
        goLive()
        act { vm.openOrder("VOO", "Vanguard S&P 500", Side.COMPRAR) }
        act { vm.setAmount("25") }
        act { vm.prepareOrder() }
        waitFor("preparada") { it.order?.prepared != null && !it.order.busy }
        broker.failNext = BrokerException(Kind.INCIERTO, "No sabemos si llegó.")
        act { vm.sendOrder() }
        val unsure = waitFor("error incierto") { it.order?.error != null && !it.order.busy }
        assertTrue(unsure.order!!.uncertain)

        act { vm.editAmount() }
        assertNotNull("Con una orden incierta no se puede cambiar el monto", vm.ui.value.order!!.prepared)

        act { vm.sendOrder() }
        waitFor("enviada") { it.order?.done != null }
        assertEquals(2, broker.sent.size)
        assertEquals(broker.sent[0], broker.sent[1])
    }

    @Test
    fun `aprobar todas envia cada idea y marca solo las que salieron`() {
        goLive()
        act { vm.review() }
        waitFor("fin de revisión") { !it.reviewing }
        val ideas = vm.proposals.value.items.filter { it.status == ProposalStatus.PENDIENTE }
        assertTrue("Hacen falta al menos dos ideas", ideas.size >= 2)

        act { vm.openBatch(ideas) }
        waitFor("lote preparado") { it.batch?.busy == false }
        assertTrue(broker.sent.isEmpty())
        broker.failNext = BrokerException(Kind.RECHAZADA, "No se pudo.")
        act { vm.sendBatch() }
        val end = waitFor("lote enviado") { it.batch?.finished == true }.batch!!

        assertEquals("No se pudo.", end.lines[0].error)
        assertNull(end.lines[0].done)
        assertTrue(end.lines.drop(1).all { it.done != null })
        val status = vm.proposals.value.items.associate { it.id to it.status }
        assertEquals(ProposalStatus.PENDIENTE, status[ideas[0].id])
        assertTrue(ideas.drop(1).all { status[it.id] == ProposalStatus.APROBADA })
    }

    @Test
    fun `al cambiar de modo no queda nada de la otra cuenta`() {
        goLive()
        act { vm.openOrder("VOO", "Vanguard S&P 500", Side.COMPRAR) }
        act { vm.change { it.copy(mode = Mode.EJEMPLO) } }
        assertNull(vm.ui.value.order)
    }

    @Test
    fun `desconectar el modo real vuelve al ejemplo y borra las claves`() {
        goLive()
        act { vm.disconnectAlpaca(Mode.REAL) }
        waitFor("desconexión") { Mode.REAL !in it.connected }
        assertEquals(Mode.EJEMPLO, vm.settings.value.mode)
        assertFalse(Secret.ALPACA_LIVE_SECRET in vault.map)
    }

    @Test
    fun `los conceptos de la IA solo muestran lo que existe en el broker`() {
        act { vm.connectClaude("clave") }
        waitFor("IA conectada") { it.hasClaudeKey }
        act { vm.search("tarjetas gráficas") }
        act { vm.askConcept() }
        val idea = waitFor("idea") { it.explore.idea != null && !it.explore.asking }.explore.idea!!
        assertEquals(listOf("NVDA"), idea.assets.map { it.symbol })
    }

    @Test
    fun `una clave de Claude invalida no se guarda`() {
        ai.failure = AiException("Claude no reconoce esa clave.")
        act { vm.connectClaude("mala") }
        assertEquals("Claude no reconoce esa clave.", waitFor("error") { it.connect.error != null }.connect.error)
        assertFalse(Secret.CLAUDE_KEY in vault.map)
    }

    @Test
    fun `borrar todo deja la app como nueva`() {
        goLive()
        act { vm.wipe() }
        waitFor("borrado") { it.connected == setOf(Mode.EJEMPLO) && it.portfolio is Load.Ready }
        assertTrue(vault.keys.isEmpty())
        assertFalse(vm.settings.value.onboarded)
    }

    private fun connectKraken() {
        act { vm.connectKraken(" k ", " s ") }
        waitFor("Kraken") { it.connect.saved && it.hasKraken }
        waitFor("cripto") { it.crypto is Load.Ready }
    }

    @Test
    fun `el ejemplo muestra bolsa y cripto sin conectar nada`() {
        val s = waitFor("las dos carteras") { it.portfolio is Load.Ready && it.crypto is Load.Ready && it.cryptoOrders is Load.Ready && "BTC/USD" in it.quotes && "VOO" in it.quotes }
        assertEquals(listOf("BTC/USD", "ETH/USD"), s.crypto.valueOrNull!!.positions.map { it.symbol })
    }

    @Test
    fun `practicar con cripto no necesita cuenta y la bolsa pide la suya`() {
        act { vm.change { it.copy(mode = Mode.PRACTICA) } }
        val s = waitFor("práctica") { it.crypto is Load.Ready && it.portfolio is Load.Failed }
        assertEquals(BigDecimal("1000.00"), s.crypto.valueOrNull!!.account.cashToInvest)
        assertTrue((s.portfolio as Load.Failed).needsKeys)

        act { vm.openOrder("BTC/USD", "Bitcoin", Side.COMPRAR) }
        act { vm.setAmount("40") }
        act { vm.prepareOrder() }
        waitFor("preparada") { it.order?.prepared != null && !it.order.busy }
        act { vm.sendOrder() }
        waitFor("comprada") { it.order?.done != null }
        waitFor("en la cartera") { s2 -> s2.crypto.valueOrNull?.positions?.any { it.symbol == "BTC/USD" } == true }
    }

    @Test
    fun `sin internet explica por que no hay precios de monedas y se recupera`() {
        coinsDown = true
        act { vm.change { it.copy(mode = Mode.PRACTICA) } }
        val s = waitFor("aviso") { it.coinPricesError != null && it.crypto is Load.Ready }
        assertEquals("Sin conexión.", s.coinPricesError)
        assertFalse("BTC/USD" in s.quotes)
        coinsDown = false
        act { vm.refresh() }
        waitFor("precios") { it.coinPricesError == null && "BTC/USD" in it.quotes }
    }

    @Test
    fun `solo con Kraken se puede usar dinero real y pedir ideas`() {
        connectKraken()
        assertEquals(Mode.REAL, vm.settings.value.mode)
        assertEquals("k", vault.map[Secret.KRAKEN_KEY])
        assertEquals("s", vault.map[Secret.KRAKEN_SECRET])
        act { vm.review() }
        assertNull(waitFor("fin de revisión") { !it.reviewing }.reviewError)
        act { vm.disconnectKraken() }
        waitFor("desconexión") { !it.hasKraken }
        assertEquals(Mode.EJEMPLO, vm.settings.value.mode)
        assertTrue(vault.keys.isEmpty())
    }

    @Test
    fun `una clave de Kraken que puede sacar dinero no se guarda`() {
        kraken.canWithdraw = true
        act { vm.connectKraken("k", "s") }
        waitFor("rechazo") { it.connect.error != null }
        assertTrue(vault.keys.isEmpty())
    }

    @Test
    fun `si Kraken no responde, la bolsa se ve igual`() {
        goLive()
        kraken.down = true
        act { vm.connectKraken("k", "s") }
        val s = waitFor("fallo de Kraken") { it.hasKraken && (it.crypto as? Load.Failed)?.needsKeys == false }
        assertTrue(s.portfolio is Load.Ready)
    }

    @Test
    fun `el tope diario frena la compra antes de enviarla`() {
        connectKraken()
        act { vm.change { it.copy(dailyLimitUsd = 50) } }
        fun buy(usd: String): UiState {
            act { vm.openOrder("BTC/USD", "Bitcoin", Side.COMPRAR) }
            act { vm.setAmount(usd) }
            act { vm.prepareOrder() }
            waitFor("preparada") { it.order?.prepared != null && !it.order.busy }
            act { vm.sendOrder() }
            return waitFor("respuesta") { it.order?.busy == false && (it.order.done != null || it.order.error != null) }
        }
        assertNotNull(buy("40").order!!.done)
        assertTrue(buy("20").order!!.error!!.contains("tope"))
        assertEquals(1, kraken.sent.size)
    }

    @Test
    fun `en un telefono inseguro no se conecta dinero real`() {
        danger = "Este teléfono está modificado"
        act { vm.connectKraken("k", "s") }
        assertEquals(danger, waitFor("rechazo") { it.connect.error != null }.connect.error)
        act { vm.connectAlpaca(Mode.REAL, "id", "s") }
        waitFor("rechazo") { it.connect.error != null }
        assertTrue(vault.keys.isEmpty())
    }

    @Test
    fun `buscar encuentra monedas aunque la bolsa no este conectada`() {
        act { vm.change { it.copy(mode = Mode.PRACTICA) } }
        act { vm.search("bitco") }
        assertEquals(listOf("BTC/USD"), vm.ui.value.explore.results.map { it.symbol })
        act { vm.openDetail("BTC/USD") }
        assertEquals("Bitcoin", waitFor("detalle") { it.detail?.prices is Load.Ready }.detail!!.name)
    }

    @Test
    fun `montos escritos`() {
        assertEquals(BigDecimal("12.50"), Amounts.parse("12,50"))
        assertEquals(BigDecimal("0.5"), Amounts.parse("0.5"))
        assertNull(Amounts.parse(""))
        assertNull(Amounts.parse("0"))
        assertNull(Amounts.parse("."))
        assertFalse("1,000 podría leerse como mil o como uno", Amounts.accepts("1,000"))
        assertFalse(Amounts.accepts("-5"))
    }
}
