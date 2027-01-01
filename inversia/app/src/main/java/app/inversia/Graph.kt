package app.inversia

import app.inversia.ai.AiAdvisor
import app.inversia.ai.ClaudeAdvisor
import app.inversia.core.Market
import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.data.AlpacaBroker
import app.inversia.data.AlpacaKeys
import app.inversia.data.Broker
import app.inversia.data.BrokerException
import app.inversia.data.BrokerException.Kind
import app.inversia.data.CachedSeries
import app.inversia.data.CryptoBroker
import app.inversia.data.CryptoMarket
import app.inversia.data.DemoBroker
import app.inversia.data.DemoState
import app.inversia.data.DemoTrade
import app.inversia.data.Guard
import app.inversia.data.InventedMarket
import app.inversia.data.JsonStore
import app.inversia.data.KrakenBroker
import app.inversia.data.KrakenKeys
import app.inversia.data.KrakenMarket
import app.inversia.data.PreparedOrder
import app.inversia.data.PriceHistory
import app.inversia.data.ProposalBook
import app.inversia.data.ReviewResult
import app.inversia.data.Reviewer
import app.inversia.data.Sealer
import app.inversia.data.Secret
import app.inversia.data.SecretStore
import app.inversia.data.Settings
import app.inversia.data.SimulatedCryptoBroker
import app.inversia.data.Spending
import app.inversia.data.Trader
import app.inversia.data.VaultSealer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import java.time.LocalDate

/** Piezas compartidas por la pantalla y por la revisión en segundo plano. */
class Graph(
    private val filesDir: File,
    cacheDir: File,
    val vault: SecretStore,
    /** Por qué este teléfono no es seguro para dinero real; null si lo es. */
    danger: () -> String?,
    private val makeBroker: (Mode, AlpacaKeys) -> Broker = { mode, keys -> AlpacaBroker(mode, keys) },
    private val makeAi: (String) -> AiAdvisor = { key -> ClaudeAdvisor(key) },
    private val makeKraken: (KrakenKeys) -> CryptoBroker = { keys -> KrakenBroker(keys) },
    private val cryptoPrices: CryptoMarket = KrakenMarket(),
) {
    private val sealer: Sealer = VaultSealer(vault)
    private fun <T> store(name: String, serializer: KSerializer<T>, default: T, dir: File = filesDir) =
        JsonStore(File(dir, name), serializer, default, sealer)

    val settings = store("settings.json", Settings.serializer(), Settings())
    val proposals = store("proposals.json", ProposalBook.serializer(), ProposalBook())
    val guard = Guard(store("spending.json", Spending.serializer(), Spending()), { settings.value.dailyLimitUsd }, danger)
    val demo by lazy { DemoBroker(store("demo.json", DemoState.serializer(), DemoState())) }

    private val cryptoDemo by lazy {
        val invented = InventedMarket()
        SimulatedCryptoBroker(Mode.EJEMPLO, store("crypto_demo.json", DemoState.serializer(), DemoState()), invented, seed = invented::sample)
    }
    private val cryptoPractice by lazy {
        SimulatedCryptoBroker(Mode.PRACTICA, store("crypto_practice.json", DemoState.serializer(), DemoState()), cryptoPrices) {
            DemoState(listOf(DemoTrade("sim-start", "sim-start", LocalDate.now().toEpochDay(), cash = "$PRACTICE_CASH.00")))
        }
    }

    val history = PriceHistory(
        store("prices.json", MapSerializer(String.serializer(), CachedSeries.serializer()), emptyMap(), cacheDir),
    )
    val reviewer = Reviewer(proposals, history)

    private val brokers = mutableMapOf<Pair<Mode, AlpacaKeys>, Broker>()
    private val krakens = mutableMapOf<KrakenKeys, CryptoBroker>()
    private val advisors = mutableMapOf<String, AiAdvisor>()

    /** El bróker de bolsa del modo pedido. Lee el llavero del teléfono, así que trabaja fuera del hilo principal. */
    suspend fun broker(mode: Mode = settings.value.mode): Broker = withContext(Dispatchers.IO) {
        if (mode == Mode.EJEMPLO) return@withContext demo
        val keys = keys(mode) ?: throw BrokerException(
            Kind.SIN_CLAVES,
            if (mode == Mode.REAL) "Para invertir en la bolsa con dinero real, conecta tu cuenta de Alpaca."
            else "Para practicar en la bolsa, conecta una cuenta de práctica de Alpaca. Es gratis.",
        )
        synchronized(brokers) { brokers.getOrPut(mode to keys) { makeBroker(mode, keys) } }
    }

    /** La cuenta de criptomonedas del modo pedido. Practicar no necesita ninguna cuenta. */
    suspend fun crypto(mode: Mode = settings.value.mode): CryptoBroker = withContext(Dispatchers.IO) {
        when (mode) {
            Mode.EJEMPLO -> cryptoDemo
            Mode.PRACTICA -> cryptoPractice
            Mode.REAL -> {
                val keys = krakenKeys() ?: throw BrokerException(Kind.SIN_CLAVES, "Para comprar criptomonedas de verdad, conecta tu cuenta de Kraken.")
                synchronized(krakens) { krakens.getOrPut(keys) { makeKraken(keys) } }
            }
        }
    }

    /** De dónde salen los precios de las monedas. Verlos no necesita cuenta en ningún modo. */
    suspend fun coinPrices(mode: Mode = settings.value.mode): CryptoBroker = withContext(Dispatchers.IO) {
        if (mode == Mode.EJEMPLO) cryptoDemo else cryptoPractice
    }

    suspend fun pricesFor(symbol: String, mode: Mode = settings.value.mode): Broker =
        if (Market.of(symbol) == Market.CRIPTO) coinPrices(mode) else broker(mode)

    suspend fun brokerFor(symbol: String, mode: Mode = settings.value.mode): Broker =
        if (Market.of(symbol) == Market.CRIPTO) crypto(mode) else broker(mode)

    /** Único camino por el que sale una orden: pasa siempre por [guard]. */
    suspend fun send(prepared: PreparedOrder): Order {
        val broker = brokerFor(prepared.request.symbol, prepared.mode)
        withContext(Dispatchers.IO) { guard.reserve(prepared) }
        try {
            return Trader.send(broker, prepared).also { guard.settle(prepared, it) }
        } catch (e: BrokerException) {
            if (e.kind != Kind.INCIERTO) guard.release(prepared)
            throw e
        }
    }

    /** Revisa lo que esté conectado en el modo actual; falla solo si no hay nada conectado. */
    suspend fun review(): ReviewResult {
        val current = settings.value
        val crypto = optional { crypto(current.mode) }
        val stocks = if (crypto == null) broker(current.mode) else optional { broker(current.mode) }
        return reviewer.review(stocks, current, ai(), crypto)
    }

    private suspend fun <T> optional(get: suspend () -> T): T? = try {
        get()
    } catch (e: BrokerException) {
        if (e.kind == Kind.SIN_CLAVES) null else throw e
    }

    /** null si no hay clave de Claude o la persona apagó la IA. */
    suspend fun ai(): AiAdvisor? = withContext(Dispatchers.IO) {
        if (!settings.value.aiEnabled) return@withContext null
        vault.get(Secret.CLAUDE_KEY)?.let { key -> synchronized(advisors) { advisors.getOrPut(key) { makeAi(key) } } }
    }

    suspend fun checkPhone() = withContext(Dispatchers.IO) { guard.checkPhone() }

    fun tryBroker(mode: Mode, keys: AlpacaKeys): Broker = makeBroker(mode, keys)
    fun tryKraken(keys: KrakenKeys): CryptoBroker = makeKraken(keys)
    fun tryAi(key: String): AiAdvisor = makeAi(key)

    suspend fun saveKeys(mode: Mode, keys: AlpacaKeys) = withContext(Dispatchers.IO) {
        val (id, secret) = slots(mode)
        vault.put(id, keys.id)
        vault.put(secret, keys.secret)
    }

    suspend fun forgetKeys(mode: Mode) = withContext(Dispatchers.IO) {
        slots(mode).toList().forEach(vault::remove)
        synchronized(brokers) { brokers.keys.removeAll { it.first == mode } }
    }

    suspend fun saveKraken(keys: KrakenKeys) = withContext(Dispatchers.IO) {
        vault.put(Secret.KRAKEN_KEY, keys.key)
        vault.put(Secret.KRAKEN_SECRET, keys.secret)
    }

    suspend fun forgetKraken() = withContext(Dispatchers.IO) {
        vault.remove(Secret.KRAKEN_KEY)
        vault.remove(Secret.KRAKEN_SECRET)
        synchronized(krakens) { krakens.clear() }
    }

    suspend fun isConnected(mode: Mode): Boolean = withContext(Dispatchers.IO) { mode == Mode.EJEMPLO || keys(mode) != null }
    suspend fun hasKraken(): Boolean = withContext(Dispatchers.IO) { krakenKeys() != null }

    suspend fun saveClaudeKey(key: String?) = withContext(Dispatchers.IO) {
        if (key == null) {
            vault.remove(Secret.CLAUDE_KEY)
            synchronized(advisors) { advisors.clear() }
        } else {
            vault.put(Secret.CLAUDE_KEY, key)
        }
    }

    suspend fun hasClaudeKey(): Boolean = withContext(Dispatchers.IO) { vault.get(Secret.CLAUDE_KEY) != null }

    fun simulatedDeposit(market: Market, mode: Mode, amount: java.math.BigDecimal) = when {
        mode == Mode.REAL -> error("El dinero real no se simula")
        market == Market.BOLSA -> demo.deposit(amount)
        mode == Mode.EJEMPLO -> cryptoDemo.deposit(amount)
        else -> cryptoPractice.deposit(amount)
    }

    /** Deja la app como recién instalada. No toca las cuentas de Alpaca ni de Kraken. */
    suspend fun wipe() = withContext(Dispatchers.IO) {
        vault.clear()
        synchronized(brokers) { brokers.clear() }
        synchronized(krakens) { krakens.clear() }
        synchronized(advisors) { advisors.clear() }
        history.clear()
        proposals.update { ProposalBook() }
        demo.reset()
        cryptoDemo.reset()
        cryptoPractice.reset()
        settings.update { Settings() }
        // Las copias de respaldo todavía tienen los datos anteriores.
        filesDir.listFiles { f -> f.name.endsWith(".bak") }?.forEach { it.delete() }
    }

    private fun keys(mode: Mode): AlpacaKeys? {
        val (id, secret) = slots(mode)
        return AlpacaKeys(vault.get(id) ?: return null, vault.get(secret) ?: return null)
    }

    private fun krakenKeys(): KrakenKeys? = KrakenKeys(vault.get(Secret.KRAKEN_KEY) ?: return null, vault.get(Secret.KRAKEN_SECRET) ?: return null)

    private fun slots(mode: Mode): Pair<Secret, Secret> = when (mode) {
        Mode.PRACTICA -> Secret.ALPACA_PAPER_ID to Secret.ALPACA_PAPER_SECRET
        Mode.REAL -> Secret.ALPACA_LIVE_ID to Secret.ALPACA_LIVE_SECRET
        Mode.EJEMPLO -> error("El modo ejemplo no usa claves")
    }

    private companion object {
        const val PRACTICE_CASH = 1_000
    }
}
