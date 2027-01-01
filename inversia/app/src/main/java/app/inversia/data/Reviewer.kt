package app.inversia.data

import app.inversia.ai.AiAdvisor
import app.inversia.ai.AiException
import app.inversia.core.Account
import app.inversia.core.AssetClass
import app.inversia.core.Catalog
import app.inversia.core.Crypto
import app.inversia.core.CryptoContext
import app.inversia.core.CryptoPlanner
import app.inversia.core.Draft
import app.inversia.core.Estimator
import app.inversia.core.Mode
import app.inversia.core.PlanContext
import app.inversia.core.Planner
import app.inversia.core.Proposal
import app.inversia.core.ProposalStatus
import app.inversia.core.Side
import app.inversia.core.ThemeId
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.math.BigDecimal
import java.util.UUID

data class ReviewResult(val proposals: List<Proposal>, val note: String)

/** Revisa la cartera y deja propuestas pendientes de permiso. Nunca envía órdenes. */
class Reviewer(
    private val proposals: JsonStore<ProposalBook>,
    private val history: PriceHistory,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()

    /**
     * Revisa la bolsa ([broker]) y las criptomonedas ([crypto]). Cualquiera puede faltar: quien solo
     * conectó Kraken también recibe ideas.
     */
    suspend fun review(broker: Broker?, settings: Settings, ai: AiAdvisor?, crypto: CryptoBroker? = null): ReviewResult = mutex.withLock {
        val account = broker?.account()
        val coins = if (crypto != null && settings.cryptoIdeas) reviewCrypto(crypto, settings, account?.equity ?: BigDecimal.ZERO) else emptyList()
        val coinBuys = coins.filter { it.side == Side.COMPRAR }.sumOf { it.amount }
        // El presupuesto de la revisión es uno solo: lo que va a cripto se descuenta de la bolsa.
        val stocks = if (broker != null) reviewStocks(broker, account!!, settings, ai, BigDecimal(settings.budgetUsd) - coinBuys) else null
        val items = stocks?.proposals.orEmpty() + coins
        val note = when {
            stocks == null -> if (coins.isEmpty()) "Tus criptomonedas están dentro de tu plan. Hoy no hace falta hacer nada." else "Así queda tu parte de cripto dentro del tope de tu plan."
            stocks.proposals.isEmpty() && coins.isNotEmpty() -> "En la bolsa no hace falta hacer nada hoy. Hay una idea para tus criptomonedas."
            else -> stocks.note
        }
        val mode = broker?.mode ?: crypto?.mode ?: settings.mode
        proposals.update { book ->
            // Una revisión nueva reemplaza lo pendiente: las anteriores usaban saldos y precios viejos.
            val closed = book.items.filter { it.status != ProposalStatus.PENDIENTE || it.mode != mode }
            ProposalBook((items + closed).take(MAX_KEPT), note)
        }
        ReviewResult(items, note)
    }

    /** Si Kraken falla, la revisión de la bolsa sigue adelante. */
    private suspend fun reviewCrypto(broker: CryptoBroker, settings: Settings, stocks: BigDecimal): List<Proposal> = try {
        val account = broker.account()
        val positions = broker.positions()
        val symbols = (listOf("BTC/USD", "ETH/USD") + positions.map { it.symbol }).distinct()
        val ctx = CryptoContext(
            positions, account.cashToInvest, wealth = stocks + account.equity, BigDecimal(settings.budgetUsd), settings.profile,
            tradable = tradable(broker, symbols),
        )
        val drafts = CryptoPlanner.plan(ctx)
        val closes = history.weekly(broker, drafts.map { it.symbol }).mapValues { (_, p) -> p.map { it.value } }
        drafts.map { toProposal(it, broker.mode, closes[it.symbol].orEmpty(), fromAi = false) }
    } catch (_: BrokerException) {
        emptyList()
    }

    private suspend fun reviewStocks(broker: Broker, account: Account, settings: Settings, ai: AiAdvisor?, budget: BigDecimal): ReviewResult {
        val positions = broker.positions()
        val universe = (
            Catalog.themes.filter { it.id == ThemeId.CORE || it.id == ThemeId.BONDS || it.id in settings.themes }
                .flatMap { t -> t.instruments.map { it.symbol } } + positions.map { it.symbol }
            ).distinct()
        val tradable = tradable(broker, universe)
        val ctx = PlanContext(
            positions = positions,
            cash = account.cashToInvest,
            budget = budget,
            profile = settings.profile,
            themes = settings.themes,
            tradable = tradable,
        )
        val closes = history.weekly(broker, tradable).mapValues { (_, p) -> p.map { it.value } }
        val facts = closes.mapNotNull { (s, c) -> Estimator.pastFacts(c)?.let { s to it } }.toMap()

        val fewFunds = ctx.spendable < Planner.MIN_PROPOSAL
        var fromAi = false
        var note: String
        val drafts: List<Draft> = if (ai != null && !(fewFunds && positions.isEmpty())) {
            try {
                val plan = ai.plan(ctx, facts)
                fromAi = true
                note = plan.summary
                plan.drafts
            } catch (e: AiException) {
                note = "${e.userMessage} Mientras tanto usé las reglas de tu plan."
                Planner.ruleBased(ctx)
            }
        } else {
            note = ""
            Planner.ruleBased(ctx)
        }

        val approved = Planner.enforce(ctx, drafts)
        if (!fromAi && note.isEmpty()) {
            note = when {
                approved.isEmpty() && fewFunds -> "No tienes efectivo para invertir. Deposita y vuelve a pedir una revisión."
                approved.isEmpty() -> "Tu cartera ya está cerca de tu plan. Hoy no hace falta hacer nada."
                fewFunds -> "No tienes efectivo para comprar, pero hay algo que conviene ajustar."
                else -> "Así se acerca tu cartera a tu plan de largo plazo."
            }
        }
        return ReviewResult(approved.map { toProposal(it, broker.mode, closes[it.symbol].orEmpty(), fromAi) }, note)
    }

    private fun toProposal(d: Draft, mode: Mode, closes: List<Double>, fromAi: Boolean) = Proposal(
        id = UUID.randomUUID().toString(),
        mode = mode,
        symbol = d.symbol,
        name = Catalog.instrument(d.symbol)?.name ?: Crypto.code(d.symbol),
        side = d.side,
        amountUsd = d.amount.toPlainString(),
        reason = d.reason,
        risks = d.risks,
        fromAi = fromAi,
        createdAtMillis = now(),
        estimates = Estimator.estimates(closes, AssetClass.of(d.symbol)).orEmpty(),
        past = Estimator.pastFacts(closes),
    )

    fun setStatus(id: String, status: ProposalStatus) {
        proposals.update { b -> b.copy(items = b.items.map { if (it.id == id) it.copy(status = status) else it }) }
    }

    private val knownTradable = mutableMapOf<Pair<Mode, String>, Boolean>()

    private suspend fun tradable(broker: Broker, symbols: List<String>): Set<String> = coroutineScope {
        symbols.map { s ->
            async {
                val key = broker.mode to s
                val ok = synchronized(knownTradable) { knownTradable[key] }
                    ?: (broker.asset(s)?.tradable == true).also { synchronized(knownTradable) { knownTradable[key] = it } }
                s.takeIf { ok }
            }
        }.awaitAll().filterNotNull().toSet()
    }

    private companion object {
        const val MAX_KEPT = 60
    }
}
