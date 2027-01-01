package app.inversia

import app.inversia.ai.AiAdvisor
import app.inversia.ai.ClaudeAdvisor
import app.inversia.core.Mode
import app.inversia.data.AlpacaBroker
import app.inversia.data.AlpacaKeys
import app.inversia.data.Broker
import app.inversia.data.BrokerException
import app.inversia.data.CachedSeries
import app.inversia.data.DemoBroker
import app.inversia.data.DemoState
import app.inversia.data.JsonStore
import app.inversia.data.PriceHistory
import app.inversia.data.ProposalBook
import app.inversia.data.Reviewer
import app.inversia.data.Secret
import app.inversia.data.SecretStore
import app.inversia.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File

/** Piezas compartidas por la pantalla y por la revisión en segundo plano. */
class Graph(
    filesDir: File,
    cacheDir: File,
    val vault: SecretStore,
    private val makeBroker: (Mode, AlpacaKeys) -> Broker = { mode, keys -> AlpacaBroker(mode, keys) },
    private val makeAi: (String) -> AiAdvisor = { key -> ClaudeAdvisor(key) },
) {
    val settings = JsonStore(File(filesDir, "settings.json"), Settings.serializer(), Settings())
    val proposals = JsonStore(File(filesDir, "proposals.json"), ProposalBook.serializer(), ProposalBook())
    val demo by lazy { DemoBroker(JsonStore(File(filesDir, "demo.json"), DemoState.serializer(), DemoState())) }
    val history = PriceHistory(
        JsonStore(
            File(cacheDir, "prices.json"),
            MapSerializer(String.serializer(), CachedSeries.serializer()),
            emptyMap(),
        ),
    )
    val reviewer = Reviewer(proposals, history)

    private val brokers = mutableMapOf<Pair<Mode, AlpacaKeys>, Broker>()
    private val advisors = mutableMapOf<String, AiAdvisor>()

    /** El bróker del modo pedido. Lee el llavero del teléfono, así que trabaja fuera del hilo principal. */
    suspend fun broker(mode: Mode = settings.value.mode): Broker = withContext(Dispatchers.IO) {
        if (mode == Mode.EJEMPLO) return@withContext demo
        val keys = keys(mode) ?: throw BrokerException(
            BrokerException.Kind.SIN_CLAVES,
            "Falta conectar tu cuenta de Alpaca. Puedes hacerlo en Ajustes.",
        )
        synchronized(brokers) { brokers.getOrPut(mode to keys) { makeBroker(mode, keys) } }
    }

    /** null si no hay clave de Claude o la persona apagó la IA. */
    suspend fun ai(): AiAdvisor? = withContext(Dispatchers.IO) {
        if (!settings.value.aiEnabled) return@withContext null
        vault.get(Secret.CLAUDE_KEY)?.let { key -> synchronized(advisors) { advisors.getOrPut(key) { makeAi(key) } } }
    }

    fun tryBroker(mode: Mode, keys: AlpacaKeys): Broker = makeBroker(mode, keys)
    fun tryAi(key: String): AiAdvisor = makeAi(key)

    suspend fun saveKeys(mode: Mode, keys: AlpacaKeys) = withContext(Dispatchers.IO) {
        val (id, secret) = slots(mode)
        vault.put(id, keys.id)
        vault.put(secret, keys.secret)
    }

    suspend fun forgetKeys(mode: Mode) = withContext(Dispatchers.IO) {
        slots(mode).toList().forEach(vault::remove)
    }

    suspend fun isConnected(mode: Mode): Boolean = withContext(Dispatchers.IO) { mode == Mode.EJEMPLO || keys(mode) != null }

    suspend fun saveClaudeKey(key: String?) = withContext(Dispatchers.IO) {
        if (key == null) vault.remove(Secret.CLAUDE_KEY) else vault.put(Secret.CLAUDE_KEY, key)
    }

    suspend fun hasClaudeKey(): Boolean = withContext(Dispatchers.IO) { vault.get(Secret.CLAUDE_KEY) != null }

    /** Deja la app como recién instalada. No toca la cuenta de Alpaca. */
    suspend fun wipe() = withContext(Dispatchers.IO) {
        vault.clear()
        synchronized(brokers) { brokers.clear() }
        synchronized(advisors) { advisors.clear() }
        history.clear()
        proposals.update { ProposalBook() }
        demo.reset()
        settings.update { Settings() }
    }

    private fun keys(mode: Mode): AlpacaKeys? {
        val (id, secret) = slots(mode)
        return AlpacaKeys(vault.get(id) ?: return null, vault.get(secret) ?: return null)
    }

    private fun slots(mode: Mode): Pair<Secret, Secret> = when (mode) {
        Mode.PRACTICA -> Secret.ALPACA_PAPER_ID to Secret.ALPACA_PAPER_SECRET
        Mode.REAL -> Secret.ALPACA_LIVE_ID to Secret.ALPACA_LIVE_SECRET
        Mode.EJEMPLO -> error("El modo ejemplo no usa claves")
    }
}
