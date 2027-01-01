package app.inversia.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.inversia.Graph
import app.inversia.ai.AiException
import app.inversia.core.AssetClass
import app.inversia.core.AssetInfo
import app.inversia.core.Catalog
import app.inversia.core.Crypto
import app.inversia.core.Estimator
import app.inversia.core.HistoryRange
import app.inversia.core.Market
import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.core.OrderState
import app.inversia.core.Proposal
import app.inversia.core.ProposalStatus
import app.inversia.core.Side
import app.inversia.data.AlpacaKeys
import app.inversia.data.BrokerException
import app.inversia.data.KrakenKeys
import app.inversia.data.ProposalBook
import app.inversia.data.Settings
import app.inversia.data.Trader
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.UUID

class MainViewModel(private val graph: Graph) : ViewModel() {
    val settings: StateFlow<Settings> = graph.settings.flow
    val proposals: StateFlow<ProposalBook> = graph.proposals.flow
    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var loading: Job? = null
    private var chartJob: Job? = null
    private var reviewJob: Job? = null
    private var searchJob: Job? = null
    private var detailJob: Job? = null
    private var orderJob: Job? = null

    init {
        viewModelScope.launch {
            settings.map { it.mode }.distinctUntilChanged().collect {
                // Otro modo es otra cuenta: no puede quedar en pantalla nada de la anterior.
                listOf(loading, chartJob, reviewJob, searchJob, detailJob, orderJob).forEach { it?.cancel() }
                _ui.update { old ->
                    UiState(range = old.range, connected = old.connected, hasKraken = old.hasKraken, hasClaudeKey = old.hasClaudeKey, connect = old.connect, message = old.message)
                }
                refreshConnections()
                refresh()
            }
        }
    }

    private suspend fun refreshConnections() {
        val connected = Mode.entries.filter { graph.isConnected(it) }.toSet()
        val kraken = graph.hasKraken()
        val claude = graph.hasClaudeKey()
        _ui.update { it.copy(connected = connected, hasKraken = kraken, hasClaudeKey = claude) }
    }

    // --- Cartera ---------------------------------------------------------------------------

    fun refresh() {
        loading?.cancel()
        loading = viewModelScope.launch {
            _ui.update { it.copy(refreshing = it.portfolio is Load.Ready || it.crypto is Load.Ready) }
            try {
                // Cada cuenta por su lado: si Kraken falla, la bolsa se ve igual, y al revés.
                coroutineScope {
                    launch { loadStocks() }
                    launch { loadCrypto() }
                }
            } finally {
                _ui.update { it.copy(refreshing = false) }
            }
        }
        loadChart()
    }

    private suspend fun loadStocks() {
        try {
            val broker = graph.broker()
            coroutineScope {
                val account = async { broker.account() }
                val positions = async { broker.positions() }
                val orders = async { broker.orders() }
                val portfolio = Portfolio(account.await(), positions.await())
                _ui.update { it.copy(portfolio = Load.Ready(portfolio), orders = Load.Ready(orders.await())) }
            }
            val symbols = (Catalog.symbols + _ui.value.portfolio.valueOrNull?.positions.orEmpty().map { it.symbol }).distinct()
            val quotes = broker.quotes(symbols)
            _ui.update { it.copy(quotes = it.quotes + quotes) }
        } catch (e: BrokerException) {
            val failed = e.asFailed()
            _ui.update {
                if (it.portfolio is Load.Ready && !failed.needsKeys) it.copy(message = e.userMessage) else it.copy(portfolio = failed, orders = failed)
            }
        }
    }

    private suspend fun loadCrypto() = coroutineScope {
        launch {
            try {
                val quotes = graph.coinPrices().quotes(Crypto.symbols)
                _ui.update { it.copy(quotes = it.quotes + quotes, coinPricesError = null) }
            } catch (e: BrokerException) {
                _ui.update { it.copy(coinPricesError = e.userMessage) }
            }
        }
        try {
            val broker = graph.crypto()
            // Una tras otra: Kraken cuenta las consultas privadas y las atiende de una en una.
            val portfolio = Portfolio(broker.account(), broker.positions())
            _ui.update { it.copy(crypto = Load.Ready(portfolio)) }
            val orders = broker.orders()
            _ui.update { it.copy(cryptoOrders = Load.Ready(orders)) }
        } catch (e: BrokerException) {
            val failed = e.asFailed()
            _ui.update {
                if (it.crypto is Load.Ready && !failed.needsKeys) it.copy(message = e.userMessage) else it.copy(crypto = failed, cryptoOrders = failed)
            }
        }
    }

    private fun BrokerException.asFailed() =
        Load.Failed(userMessage, kind == BrokerException.Kind.SIN_CLAVES || kind == BrokerException.Kind.CLAVES)

    fun selectRange(range: HistoryRange) {
        _ui.update { it.copy(range = range, chart = Load.Loading) }
        loadChart()
    }

    private fun loadChart() {
        chartJob?.cancel()
        val range = _ui.value.range
        chartJob = viewModelScope.launch {
            val next = try {
                Load.Ready(graph.broker().history(range))
            } catch (e: BrokerException) {
                Load.Failed(e.userMessage)
            }
            _ui.update { it.copy(chart = next) }
        }
    }

    fun cancelOrder(order: Order) {
        viewModelScope.launch {
            try {
                graph.brokerFor(order.symbol).cancel(order.id)
                _ui.update { it.copy(message = "Pediste cancelar la orden.") }
            } catch (e: BrokerException) {
                _ui.update { it.copy(message = e.userMessage) }
            }
            refresh()
        }
    }

    // --- Ideas -----------------------------------------------------------------------------

    fun review() {
        if (_ui.value.reviewing) return
        reviewJob = viewModelScope.launch {
            _ui.update { it.copy(reviewing = true, reviewError = null) }
            try {
                graph.review()
            } catch (e: BrokerException) {
                _ui.update { it.copy(reviewError = e.userMessage) }
            } finally {
                _ui.update { it.copy(reviewing = false) }
            }
        }
    }

    fun discard(id: String) = graph.reviewer.setStatus(id, ProposalStatus.DESCARTADA)

    // --- Explorar --------------------------------------------------------------------------

    fun search(text: String) {
        searchJob?.cancel()
        _ui.update { it.copy(explore = ExploreUi(query = text, searching = text.isNotBlank())) }
        if (text.isBlank()) return
        val coins = Crypto.search(text).map { AssetInfo(it.symbol, it.name, tradable = true, fractionable = true) }
        _ui.update { it.copy(explore = it.explore.copy(results = coins)) }
        searchJob = viewModelScope.launch {
            delay(350)
            try {
                val found = coins + graph.broker().search(text)
                _ui.update { it.copy(explore = it.explore.copy(results = found, searching = false)) }
            } catch (e: BrokerException) {
                _ui.update { it.copy(explore = it.explore.copy(error = e.userMessage, searching = false)) }
            }
        }
    }

    fun askConcept() {
        val topic = _ui.value.explore.query.trim()
        if (topic.isEmpty() || _ui.value.explore.asking) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _ui.update { it.copy(explore = it.explore.copy(asking = true, searching = false, error = null, idea = null, ideaTopic = topic)) }
            try {
                val ai = graph.ai() ?: return@launch
                val broker = graph.broker()
                val idea = ai.explore(topic)
                // La IA puede equivocarse de símbolo: solo se muestra lo que el bróker confirma.
                val real = coroutineScope {
                    idea.assets.map { a -> async { a.takeIf { broker.asset(a.symbol)?.tradable == true } } }.awaitAll().filterNotNull()
                }
                _ui.update { it.copy(explore = it.explore.copy(idea = idea.copy(assets = real))) }
            } catch (e: AiException) {
                _ui.update { it.copy(explore = it.explore.copy(error = e.userMessage)) }
            } catch (e: BrokerException) {
                _ui.update { it.copy(explore = it.explore.copy(error = e.userMessage)) }
            } finally {
                _ui.update { it.copy(explore = it.explore.copy(asking = false)) }
            }
        }
    }

    fun openDetail(symbol: String) {
        if (_ui.value.detail?.symbol == symbol && _ui.value.detail?.prices is Load.Ready) return
        detailJob?.cancel()
        val known = Catalog.instrument(symbol)
        val listed = _ui.value.explore
        _ui.update {
            it.copy(
                detail = DetailUi(
                    symbol = symbol,
                    name = known?.name ?: listed.results.firstOrNull { r -> r.symbol == symbol }?.name ?: symbol,
                    what = known?.what ?: listed.idea?.assets?.firstOrNull { a -> a.symbol == symbol }?.what,
                    quote = it.quotes[symbol],
                ),
            )
        }
        detailJob = viewModelScope.launch {
            fun change(f: (DetailUi) -> DetailUi) =
                _ui.update { s -> if (s.detail?.symbol == symbol) s.copy(detail = f(s.detail)) else s }
            try {
                val broker = graph.pricesFor(symbol)
                if (known == null) broker.asset(symbol)?.let { a -> change { it.copy(name = a.name) } }
                broker.quotes(listOf(symbol))[symbol]?.let { q -> change { it.copy(quote = q) } }
                val series = graph.history.weekly(broker, listOf(symbol))[symbol].orEmpty()
                val closes = series.map { it.value }
                change {
                    it.copy(
                        prices = Load.Ready(series),
                        estimates = Estimator.estimates(closes, AssetClass.of(symbol)).orEmpty(),
                        past = Estimator.pastFacts(closes),
                    )
                }
            } catch (e: BrokerException) {
                change { it.copy(prices = Load.Failed(e.userMessage)) }
            }
        }
    }

    // --- Comprar y vender ------------------------------------------------------------------

    fun openOrder(symbol: String, name: String, side: Side) {
        orderJob?.cancel()
        _ui.update { it.copy(order = OrderUi(symbol, name, side, "inv-${UUID.randomUUID()}", limit = limitFor(it, symbol, side))) }
    }

    fun openOrder(proposal: Proposal) {
        orderJob?.cancel()
        _ui.update {
            it.copy(
                order = OrderUi(
                    proposal.symbol, proposal.name, proposal.side,
                    clientOrderId = "inv-${proposal.id}",
                    amountText = proposal.amount.toPlainString(),
                    limit = limitFor(it, proposal.symbol, proposal.side),
                    proposalId = proposal.id,
                ),
            )
        }
        prepareOrder()
    }

    private fun limitFor(state: UiState, symbol: String, side: Side): BigDecimal? {
        val p = (if (Market.of(symbol) == Market.CRIPTO) state.crypto else state.portfolio).valueOrNull ?: return null
        return if (side == Side.COMPRAR) p.account.cashToInvest else p.positions.firstOrNull { it.symbol == symbol }?.marketValue
    }

    fun setAmount(text: String) {
        if (Amounts.accepts(text)) changeOrder { it.copy(amountText = text, error = null) }
    }

    fun editAmount() = changeOrder { if (it.uncertain) it else it.copy(prepared = null, error = null) }

    fun prepareOrder() {
        val order = _ui.value.order ?: return
        val amount = order.amount ?: return
        runOrder {
            val prepared = Trader.prepare(graph.brokerFor(order.symbol), order.symbol, order.side, amount, order.clientOrderId)
            changeOrder { it.copy(prepared = prepared) }
        }
    }

    /** La pantalla solo llama aquí después de la confirmación (y de la huella o el PIN en modo real). */
    fun sendOrder() {
        val order = _ui.value.order ?: return
        val prepared = order.prepared ?: return
        runOrder {
            val sent = graph.send(prepared)
            order.proposalId?.let { close(it, sent.state) }
            changeOrder { it.copy(done = sent, uncertain = false) }
            refreshAfterTrade()
        }
    }

    /** El resumen diario de lo ya gastado, para la pantalla de seguridad. */
    val spentToday: BigDecimal get() = graph.guard.spentToday

    private fun runOrder(block: suspend () -> Unit) {
        if (_ui.value.order?.busy == true) return
        orderJob = viewModelScope.launch {
            changeOrder { it.copy(busy = true, error = null) }
            try {
                block()
            } catch (e: BrokerException) {
                changeOrder { it.copy(error = e.userMessage, uncertain = it.uncertain || e.kind == BrokerException.Kind.INCIERTO) }
            } finally {
                changeOrder { it.copy(busy = false) }
            }
        }
    }

    private fun changeOrder(f: (OrderUi) -> OrderUi) = _ui.update { s -> s.order?.let { s.copy(order = f(it)) } ?: s }

    fun closeOrder() {
        if (_ui.value.order?.busy == true && _ui.value.order?.prepared != null) return
        orderJob?.cancel()
        _ui.update { it.copy(order = null) }
    }

    private fun close(proposalId: String, state: OrderState) {
        val failed = state == OrderState.RECHAZADA || state == OrderState.CANCELADA
        graph.reviewer.setStatus(proposalId, if (failed) ProposalStatus.DESCARTADA else ProposalStatus.APROBADA)
    }

    fun openBatch(items: List<Proposal>) {
        orderJob?.cancel()
        _ui.update { it.copy(batch = BatchUi(items.map { p -> BatchLine(p) })) }
        orderJob = viewModelScope.launch {
            val lines = coroutineScope { items.map { p -> async { prepareLine(p) } }.awaitAll() }
            _ui.update { it.copy(batch = BatchUi(lines, busy = false)) }
        }
    }

    private suspend fun prepareLine(p: Proposal): BatchLine = try {
        BatchLine(p, prepared = Trader.prepare(graph.brokerFor(p.symbol), p.symbol, p.side, p.amount, "inv-${p.id}"))
    } catch (e: BrokerException) {
        BatchLine(p, error = e.userMessage)
    }

    fun sendBatch() {
        val batch = _ui.value.batch ?: return
        if (batch.busy || batch.finished) return
        _ui.update { it.copy(batch = batch.copy(busy = true)) }
        orderJob = viewModelScope.launch {
            batch.lines.forEachIndexed { i, line ->
                val prepared = line.prepared ?: return@forEachIndexed
                val next = try {
                    val sent = graph.send(prepared)
                    close(line.proposal.id, sent.state)
                    line.copy(done = sent)
                } catch (e: BrokerException) {
                    line.copy(error = e.userMessage)
                }
                _ui.update { s ->
                    s.copy(batch = s.batch?.let { b -> b.copy(lines = b.lines.mapIndexed { j, l -> if (i == j) next else l }) })
                }
            }
            _ui.update { it.copy(batch = it.batch?.copy(busy = false, finished = true)) }
            refreshAfterTrade()
        }
    }

    fun closeBatch() {
        val sending = _ui.value.batch?.let { b -> b.busy && b.lines.any { it.prepared != null } } ?: return
        if (sending) return
        orderJob?.cancel()
        _ui.update { it.copy(batch = null) }
    }

    /** Las órdenes de mercado suelen completarse en uno o dos segundos. */
    private fun refreshAfterTrade() {
        viewModelScope.launch {
            refresh()
            delay(2_500)
            refresh()
        }
    }

    // --- Cuenta y ajustes ------------------------------------------------------------------

    fun simulatedDeposit(market: Market, amount: BigDecimal) {
        graph.simulatedDeposit(market, settings.value.mode, amount)
        _ui.update { it.copy(message = "Agregaste ${Format.usd(amount)} virtuales.") }
        refresh()
    }

    fun change(transform: (Settings) -> Settings) {
        graph.settings.update(transform)
    }

    fun connectAlpaca(mode: Mode, id: String, secret: String) = connect {
        if (mode == Mode.REAL) graph.checkPhone()
        val keys = AlpacaKeys(id.trim(), secret.trim())
        graph.tryBroker(mode, keys).account()
        graph.saveKeys(mode, keys)
        graph.settings.update { it.copy(mode = mode) }
    }

    fun connectKraken(key: String, secret: String) = connect {
        graph.checkPhone()
        val keys = KrakenKeys(key.trim(), secret.trim())
        graph.tryKraken(keys).checkKey()
        graph.saveKraken(keys)
        graph.settings.update { it.copy(mode = Mode.REAL) }
    }

    fun connectClaude(key: String) = connect {
        graph.tryAi(key.trim()).check()
        graph.saveClaudeKey(key.trim())
        graph.settings.update { it.copy(aiEnabled = true) }
    }

    private fun connect(block: suspend () -> Unit) {
        if (_ui.value.connect.busy) return
        viewModelScope.launch {
            _ui.update { it.copy(connect = ConnectUi(busy = true)) }
            val result = try {
                block()
                refreshConnections()
                refresh()
                ConnectUi(saved = true)
            } catch (e: BrokerException) {
                ConnectUi(error = e.userMessage)
            } catch (e: AiException) {
                ConnectUi(error = e.userMessage)
            }
            _ui.update { it.copy(connect = result) }
        }
    }

    fun resetConnect() = _ui.update { it.copy(connect = ConnectUi()) }

    fun disconnectAlpaca(mode: Mode) = disconnect { graph.forgetKeys(mode) }
    fun disconnectKraken() = disconnect { graph.forgetKraken() }

    private fun disconnect(forget: suspend () -> Unit) {
        viewModelScope.launch {
            forget()
            val nothingReal = !graph.isConnected(Mode.REAL) && !graph.hasKraken()
            if (settings.value.mode == Mode.REAL && nothingReal) graph.settings.update { it.copy(mode = Mode.EJEMPLO) }
            // Que no quede en pantalla la cuenta que se acaba de olvidar.
            _ui.update { it.copy(portfolio = Load.Loading, crypto = Load.Loading, orders = Load.Loading, cryptoOrders = Load.Loading) }
            refreshConnections()
            refresh()
        }
    }

    fun disconnectClaude() {
        viewModelScope.launch {
            graph.saveClaudeKey(null)
            refreshConnections()
        }
    }

    fun wipe() {
        viewModelScope.launch {
            graph.wipe()
            refreshConnections()
            refresh()
        }
    }

    fun messageShown() = _ui.update { it.copy(message = null) }
}
