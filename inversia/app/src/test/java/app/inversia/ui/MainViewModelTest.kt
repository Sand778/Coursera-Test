package app.inversia.ui

import app.inversia.Graph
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
import app.inversia.data.Secret
import app.inversia.data.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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

private class MemoryVault : SecretStore {
    val map = mutableMapOf<Secret, String>()
    override fun get(secret: Secret) = map[secret]
    override fun put(secret: Secret, value: String) { map[secret] = value }
    override fun remove(secret: Secret) { map.remove(secret) }
    override fun clear() = map.clear()
}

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

private class FakeAi : AiAdvisor {
    var failure: AiException? = null
    override suspend fun plan(ctx: PlanContext, facts: Map<String, PastFacts>) = AiPlan("Resumen de prueba", emptyList())
    override suspend fun explore(topic: String) = AiIdea("Explicación", "Riesgo", listOf(AiAsset("NVDA", false, "Chips"), AiAsset("INVENTADO", false, "No existe")))
    override suspend fun check() { failure?.let { throw it } }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private val vault = MemoryVault()
    private val ai = FakeAi()
    private lateinit var graph: Graph
    private lateinit var broker: FlakyBroker
    private lateinit var vm: MainViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        graph = Graph(tmp.newFolder(), tmp.newFolder(), vault, makeBroker = { mode, _ -> if (broker.mode == mode) broker else error("modo") }, makeAi = { ai })
        broker = FlakyBroker(graph.demo, Mode.REAL)
        vm = MainViewModel(graph)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun waitFor(what: String, check: (UiState) -> Boolean): UiState = runBlocking {
        try {
            withTimeout(10_000) { vm.ui.first(check) }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            throw AssertionError("No llegó: $what. Estado: ${vm.ui.value}", e)
        }
    }

    private fun goLive() {
        vm.connectAlpaca(Mode.REAL, " id ", " secreto ")
        waitFor("conexión") { it.connect.saved }
        waitFor("cartera real") { it.portfolio is Load.Ready && Mode.REAL in it.connected }
    }

    @Test
    fun `las claves solo se guardan si el broker las acepta`() {
        broker.rejectsKeys = true
        vm.connectAlpaca(Mode.REAL, "id", "mala")
        assertEquals("Alpaca no reconoce esas claves.", waitFor("error") { it.connect.error != null }.connect.error)
        assertTrue(vault.map.isEmpty())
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
        vm.review()
        waitFor("fin de revisión") { !it.reviewing }
        val idea = vm.proposals.value.items.first { it.status == ProposalStatus.PENDIENTE }
        assertTrue("Revisar no debe enviar órdenes", broker.sent.isEmpty())

        vm.openOrder(idea)
        val ready = waitFor("orden preparada") { it.order?.prepared != null && !it.order.busy }
        assertEquals(0, idea.amount.compareTo(ready.order!!.prepared!!.approxAmount))
        assertTrue("Preparar no debe enviar órdenes", broker.sent.isEmpty())

        vm.sendOrder()
        waitFor("orden enviada") { it.order?.done != null }
        assertEquals(1, broker.sent.size)
        assertEquals(ProposalStatus.APROBADA, vm.proposals.value.items.first { it.id == idea.id }.status)
    }

    @Test
    fun `tras un corte de red se reintenta la misma orden`() {
        goLive()
        vm.openOrder("VOO", "Vanguard S&P 500", Side.COMPRAR)
        vm.setAmount("25")
        vm.prepareOrder()
        waitFor("preparada") { it.order?.prepared != null && !it.order.busy }
        broker.failNext = BrokerException(Kind.INCIERTO, "No sabemos si llegó.")
        vm.sendOrder()
        val unsure = waitFor("error incierto") { it.order?.error != null && !it.order.busy }
        assertTrue(unsure.order!!.uncertain)

        vm.editAmount()
        assertNotNull("Con una orden incierta no se puede cambiar el monto", vm.ui.value.order!!.prepared)

        vm.sendOrder()
        waitFor("enviada") { it.order?.done != null }
        assertEquals(2, broker.sent.size)
        assertEquals(broker.sent[0], broker.sent[1])
    }

    @Test
    fun `aprobar todas envia cada idea y marca solo las que salieron`() {
        goLive()
        vm.review()
        waitFor("fin de revisión") { !it.reviewing }
        val ideas = vm.proposals.value.items.filter { it.status == ProposalStatus.PENDIENTE }
        assertTrue("Hacen falta al menos dos ideas", ideas.size >= 2)

        vm.openBatch(ideas)
        waitFor("lote preparado") { it.batch?.busy == false }
        assertTrue(broker.sent.isEmpty())
        broker.failNext = BrokerException(Kind.RECHAZADA, "No se pudo.")
        vm.sendBatch()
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
        vm.openOrder("VOO", "Vanguard S&P 500", Side.COMPRAR)
        vm.change { it.copy(mode = Mode.EJEMPLO) }
        assertNull(vm.ui.value.order)
    }

    @Test
    fun `desconectar el modo real vuelve al ejemplo y borra las claves`() {
        goLive()
        vm.disconnectAlpaca(Mode.REAL)
        waitFor("desconexión") { Mode.REAL !in it.connected }
        assertEquals(Mode.EJEMPLO, vm.settings.value.mode)
        assertFalse(Secret.ALPACA_LIVE_SECRET in vault.map)
    }

    @Test
    fun `los conceptos de la IA solo muestran lo que existe en el broker`() {
        vm.connectClaude("clave")
        waitFor("IA conectada") { it.hasClaudeKey }
        vm.search("tarjetas gráficas")
        vm.askConcept()
        val idea = waitFor("idea") { it.explore.idea != null && !it.explore.asking }.explore.idea!!
        assertEquals(listOf("NVDA"), idea.assets.map { it.symbol })
    }

    @Test
    fun `una clave de Claude invalida no se guarda`() {
        ai.failure = AiException("Claude no reconoce esa clave.")
        vm.connectClaude("mala")
        assertEquals("Claude no reconoce esa clave.", waitFor("error") { it.connect.error != null }.connect.error)
        assertFalse(Secret.CLAUDE_KEY in vault.map)
    }

    @Test
    fun `borrar todo deja la app como nueva`() {
        goLive()
        vm.wipe()
        waitFor("borrado") { it.connected == setOf(Mode.EJEMPLO) && it.portfolio is Load.Ready }
        assertTrue(vault.map.isEmpty())
        assertFalse(vm.settings.value.onboarded)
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
