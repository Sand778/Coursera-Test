package app.inversia.data

import app.inversia.core.Account
import app.inversia.core.Crypto
import app.inversia.core.Order
import app.inversia.core.OrderRequest
import app.inversia.core.OrderState
import app.inversia.core.Mode
import app.inversia.core.Position
import app.inversia.core.Quote
import app.inversia.core.Side
import app.inversia.core.ValuePoint
import app.inversia.data.BrokerException.Kind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.Buffer
import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class KrakenKeys(val key: String, val secret: String) {
    override fun toString() = "KrakenKeys(oculta)"
}

/** Kraken llama XBT a Bitcoin y antepone X o Z a los nombres viejos: aquí se traducen. */
internal object KrakenNames {
    private val OLD = mapOf(
        "XXBT" to "BTC", "XBT" to "BTC", "XETH" to "ETH", "XXRP" to "XRP", "XLTC" to "LTC", "XXLM" to "XLM",
        "XXDG" to "DOGE", "XDG" to "DOGE", "XETC" to "ETC", "XZEC" to "ZEC", "XXMR" to "XMR", "XREP" to "REP", "XMLN" to "MLN",
        "ZUSD" to "USD", "ZEUR" to "EUR", "ZGBP" to "GBP", "ZCAD" to "CAD", "ZJPY" to "JPY", "ZAUD" to "AUD", "CHF" to "CHF",
    )
    val FIAT = setOf("USD", "EUR", "GBP", "CAD", "JPY", "AUD", "CHF", "ARS", "AED", "BRL", "COP", "MXN")

    fun code(asset: String): String = asset.substringBefore('.').let { OLD[it] ?: it }

    /** Nombre del par al preguntar: «BTC/USD» se pide como «XBTUSD». */
    fun ask(symbol: String): String = when (val code = Crypto.code(symbol)) {
        "BTC" -> "XBT"
        "DOGE" -> "XDG"
        else -> code
    } + "USD"

    /** Acepta cualquiera de las formas en que Kraken nombra un par; null si no es contra el dólar. */
    fun symbol(pair: String): String? {
        val base = when {
            '/' in pair -> pair.substringBefore('/').takeIf { code(pair.substringAfter('/')) == "USD" }
            pair.length == 8 && pair.startsWith("X") && pair.endsWith("ZUSD") -> pair.take(4)
            pair.length > 3 && pair.endsWith("USD") -> pair.dropLast(3)
            else -> null
        }
        return base?.let { Crypto.symbol(code(it)) }
    }
}

/** Habla con la API de Kraken: firma, hora del servidor y errores traducidos. */
class KrakenApi(
    private val keys: KrakenKeys? = null,
    private val client: OkHttpClient = Web.client,
    private val base: HttpUrl = URL.toHttpUrl(),
    private val retryPauses: List<Long> = Web.RETRY_PAUSES,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val turn = Mutex()
    private var lastNonce = 0L

    /** Cuánto va adelantado el reloj de Kraken respecto al del teléfono. */
    private var clockGap: Long? = null

    class UnknownPair : BrokerException(Kind.RECHAZADA, "Kraken no ofrece esa moneda.")

    /** Una petición rechazada por su número de orden: Kraken no la ejecutó. */
    private class BadNonce : BrokerException(
        Kind.RECHAZADA,
        "Kraken rechazó la petición por su número de orden. Si se repite, crea una clave nueva y úsala solo en esta app.",
    )

    suspend fun <T> public(method: String, type: DeserializationStrategy<T>, vararg params: Pair<String, String>): T {
        val url = base.newBuilder().addPathSegments("0/public/$method")
            .apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }.build()
        return answer(Request.Builder().url(url).get().build(), repeatable = true, type)
    }

    /** [repeatable] solo para consultas. Las peticiones van de una en una: Kraken exige números siempre crecientes. */
    suspend fun <T> private(method: String, type: DeserializationStrategy<T>, vararg params: Pair<String, String>, repeatable: Boolean = true): T =
        turn.withLock {
            try {
                signed(method, type, params, repeatable)
            } catch (_: BadNonce) {
                // El reloj del teléfono cambió: se vuelve a tomar la hora de Kraken y se intenta una vez más.
                clockGap = null
                signed(method, type, params, repeatable)
            }
        }

    /** La hora de Kraken, para que un reloj mal puesto en el teléfono no afecte a las órdenes. */
    suspend fun serverNow(): Long {
        val gap = clockGap ?: (public("Time", TimeDto.serializer()).unixtime * 1000 - now()).also { clockGap = it }
        return now() + gap
    }

    private suspend fun <T> signed(method: String, type: DeserializationStrategy<T>, params: Array<out Pair<String, String>>, repeatable: Boolean): T {
        val keys = checkNotNull(keys) { "Falta la clave de Kraken" }
        val path = "/0/private/$method"
        var tries = 0
        while (true) {
            val nonce = maxOf(lastNonce + 1, serverNow()).also { lastNonce = it }
            val form = FormBody.Builder().add("nonce", nonce.toString()).apply { params.forEach { (k, v) -> add(k, v) } }.build()
            val body = Buffer().also(form::writeTo).readUtf8()
            val request = Request.Builder().url(base.newBuilder().addPathSegments(path.drop(1)).build())
                .header("API-Key", keys.key)
                .header("API-Sign", sign(keys.secret, path, nonce.toString(), body))
                .post(form).build()
            try {
                // Cada repetición necesita otro número y otra firma: por eso se repite aquí y no en Web.send.
                return answer(request, repeatable = false, type)
            } catch (e: BrokerException) {
                val passing = e.kind == Kind.SIN_CONEXION || e.kind == Kind.SERVIDOR
                if (!repeatable || !passing || tries >= retryPauses.size) throw e
                delay(retryPauses[tries++])
            }
        }
    }

    private suspend fun <T> answer(request: Request, repeatable: Boolean, type: DeserializationStrategy<T>): T {
        val (code, body) = try {
            Web.send(client, request, repeatable, retryPauses)
        } catch (e: IOException) {
            throw BrokerException(Kind.SIN_CONEXION, "No pude conectar con Kraken. Revisa tu internet.", e)
        }
        if (code == 429) throw BrokerException(Kind.LIMITE, TOO_MANY)
        if (code !in 200..299) throw BrokerException(Kind.SERVIDOR, "Kraken tiene problemas en este momento. Inténtalo más tarde.")
        return withContext(Dispatchers.Default) {
            try {
                val root = json.parseToJsonElement(body).jsonObject
                val errors = (root["error"] as? JsonArray).orEmpty().map { it.jsonPrimitive.content }.filter { it.startsWith("E") }
                if (errors.isNotEmpty()) throw failure(errors)
                json.decodeFromJsonElement(type, root["result"] ?: JsonObject(emptyMap()))
            } catch (e: IllegalArgumentException) {
                throw BrokerException(Kind.INCIERTO, "Kraken respondió algo que la app no entiende. Inténtalo más tarde.", e)
            }
        }
    }

    private fun failure(errors: List<String>): BrokerException {
        val all = errors.joinToString(" ")
        fun has(vararg parts: String) = parts.any { all.contains(it, ignoreCase = true) }
        return when {
            has("Invalid nonce") -> BadNonce()
            has("Invalid key", "Invalid signature") ->
                BrokerException(Kind.CLAVES, "Kraken no aceptó la clave. Revisa que pegaste las dos partes completas.")
            has("Permission denied") ->
                BrokerException(Kind.CLAVES, "A tu clave de Kraken le falta un permiso. Crea otra siguiendo los pasos de «Conectar Kraken».")
            has("Temporary lockout") ->
                BrokerException(Kind.LIMITE, "Kraken bloqueó las consultas por intentos con una clave que no existe. Espera unos 20 minutos.")
            has("Rate limit", "Too many requests", "limit exceeded") -> BrokerException(Kind.LIMITE, TOO_MANY)
            has("Insufficient") ->
                BrokerException(Kind.SIN_FONDOS, "No tienes suficiente para esta orden. Revisa tus dólares o lo que tienes apartado en Kraken.")
            has("minimum not met") -> BrokerException(Kind.RECHAZADA, "El monto es menor que el mínimo de Kraken para esta moneda.")
            has("Unknown asset pair") -> UnknownPair()
            has("EService:Market", "cancel_only", "post_only") ->
                BrokerException(Kind.RECHAZADA, "Kraken pausó esta moneda por ahora. Inténtalo más tarde.")
            has("Account temporary disabled", "Account unconfirmed", "EAccount", "Invalid permissions") ->
                BrokerException(Kind.RECHAZADA, "Kraken no permite esta operación en tu cuenta. Entra a su página: puede faltar verificarla o no estar disponible en Panamá.")
            has("EService", "Internal error") -> BrokerException(Kind.SERVIDOR, "Kraken tiene problemas en este momento. Inténtalo más tarde.")
            else -> BrokerException(Kind.RECHAZADA, "Kraken rechazó la solicitud: ${errors.first().substringAfter(':')}")
        }
    }

    internal companion object {
        const val URL = "https://api.kraken.com/"
        private const val TOO_MANY = "Demasiadas consultas seguidas a Kraken. Espera un minuto."
        private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

        fun sign(secret: String, path: String, nonce: String, body: String): String {
            val key = try {
                Base64.getDecoder().decode(secret.trim())
            } catch (_: IllegalArgumentException) {
                ByteArray(0)
            }
            if (key.isEmpty()) throw BrokerException(Kind.CLAVES, "La clave privada de Kraken está incompleta. Cópiala entera y pégala otra vez.")
            val digest = MessageDigest.getInstance("SHA-256").digest((nonce + body).toByteArray())
            val mac = Mac.getInstance("HmacSHA512").apply { init(SecretKeySpec(key, "HmacSHA512")) }
            return Base64.getEncoder().encodeToString(mac.doFinal(path.toByteArray() + digest))
        }
    }
}

/** Precios públicos de Kraken. */
class KrakenMarket(private val api: KrakenApi = KrakenApi(), private val now: () -> Long = System::currentTimeMillis) : CryptoMarket {
    private val pairs = ConcurrentHashMap<String, Pair<Long, CryptoPair?>>()

    private suspend fun tickers(symbols: Collection<String>): Map<String, TickerDto> {
        val asked = symbols.distinct()
        if (asked.isEmpty()) return emptyMap()
        val type = MapSerializer(String.serializer(), TickerDto.serializer())
        suspend fun get(list: List<String>) = api.public("Ticker", type, "pair" to list.joinToString(",", transform = KrakenNames::ask))
            .mapNotNull { (name, t) -> KrakenNames.symbol(name)?.let { it to t } }.toMap()
        return try {
            get(asked)
        } catch (e: KrakenApi.UnknownPair) {
            // Una sola moneda retirada no puede dejar sin precio a las demás.
            if (asked.size == 1) return emptyMap()
            asked.map { s -> try { get(listOf(s)) } catch (_: KrakenApi.UnknownPair) { emptyMap() } }.fold(emptyMap()) { a, b -> a + b }
        }
    }

    override suspend fun quotes(symbols: Collection<String>): Map<String, Quote> =
        tickers(symbols).mapNotNull { (symbol, t) ->
            val price = t.last.firstOrNull()?.toDoubleOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            symbol to Quote(price, t.openText()?.toDoubleOrNull() ?: price)
        }.toMap()

    override suspend fun book(symbol: String): Book {
        val t = tickers(listOf(symbol))[symbol]
        val bid = t?.bid?.firstOrNull()?.toBigDecimalOrNull()
        val ask = t?.ask?.firstOrNull()?.toBigDecimalOrNull()
        if (bid == null || ask == null || bid.signum() <= 0 || ask.signum() <= 0) {
            throw BrokerException(Kind.RECHAZADA, "No encontré el precio de ${Crypto.code(symbol)}. Inténtalo más tarde.")
        }
        return Book(bid, ask)
    }

    override suspend fun weeklyCloses(symbols: Collection<String>): Map<String, List<ValuePoint>> = symbols.distinct().mapNotNull { symbol ->
        val raw = try {
            api.public("OHLC", JsonObject.serializer(), "pair" to KrakenNames.ask(symbol), "interval" to WEEK_MINUTES)
        } catch (_: KrakenApi.UnknownPair) {
            return@mapNotNull null
        }
        val rows = raw.entries.firstOrNull { it.key != "last" }?.value as? JsonArray ?: return@mapNotNull null
        val points = rows.mapNotNull { row ->
            val cells = (row as? JsonArray)?.map { it.jsonPrimitive.content } ?: return@mapNotNull null
            val time = cells.getOrNull(0)?.toDoubleOrNull()?.toLong() ?: return@mapNotNull null
            val close = cells.getOrNull(4)?.toDoubleOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            ValuePoint(time, close)
        }
        symbol to points.takeLast(TEN_YEARS)
    }.toMap()

    override suspend fun pair(symbol: String): CryptoPair? {
        pairs[symbol]?.let { (at, pair) -> if (now() - at < PAIR_MILLIS) return pair }
        val found = try {
            api.public(
                "AssetPairs", MapSerializer(String.serializer(), PairDto.serializer()),
                "pair" to KrakenNames.ask(symbol), "country_code" to COUNTRY,
            ).values.firstOrNull()?.toPair(symbol)
        } catch (_: KrakenApi.UnknownPair) {
            null
        }
        pairs[symbol] = now() to found
        return found
    }

    private companion object {
        /** Kraken responde solo con lo que ofrece en ese país. */
        const val COUNTRY = "PA"
        const val WEEK_MINUTES = "10080"
        const val TEN_YEARS = 521
        const val PAIR_MILLIS = 10 * 60 * 1000L
    }
}

/**
 * Cuenta de Kraken de la propia persona. La clave que acepta la app puede mirar, comprar y vender,
 * pero NO sacar monedas ni dólares: quien robe el teléfono no puede llevárselos a otra dirección.
 */
class KrakenBroker(
    private val api: KrakenApi,
    private val market: CryptoMarket,
    private val now: () -> Long = System::currentTimeMillis,
    private val pause: suspend (Long) -> Unit = { delay(it) },
) : CryptoBroker, CryptoMarket by market {
    constructor(keys: KrakenKeys) : this(KrakenApi(keys), KrakenMarket())

    override val mode = Mode.REAL

    private val balances = Recent(10_000) { api.private("BalanceEx", MapSerializer(String.serializer(), BalanceDto.serializer())) }
    private val fills = Recent(60_000) { loadFills() }
    private val closed = Recent(10_000) { api.private("ClosedOrders", ClosedDto.serializer()).closed.orEmpty() }
    private val open = Recent(4_000) { api.private("OpenOrders", OpenDto.serializer()).open.orEmpty() }
    private val fees = ConcurrentHashMap<String, BigDecimal>()
    private var keyChecked = false

    /** Hasta cuándo podría ejecutarse todavía un intento cuya respuesta nunca llegó. */
    private val inFlight = ConcurrentHashMap<String, Long>()

    /** Rechaza una clave capaz de sacar dinero y explica qué permiso falta si no alcanza. */
    override suspend fun checkKey() {
        val granted = api.private("GetApiKeyInfo", KeyInfoDto.serializer()).permissions.toSet()
        if (granted.any { it in DANGEROUS }) {
            throw BrokerException(
                Kind.CLAVES,
                "Por seguridad no acepto esa clave: puede sacar dinero de tu cuenta. Crea otra en Kraken sin marcar «Withdraw Funds» y borra esta.",
            )
        }
        val missing = NEEDED.filterKeys { it !in granted }.values
        if (missing.isNotEmpty()) {
            throw BrokerException(Kind.CLAVES, "A la clave le falta marcar en Kraken: ${missing.joinToString(", ") { "«$it»" }}.")
        }
        keyChecked = true
    }

    private class Holding(var total: BigDecimal, var available: BigDecimal)

    /** Junta cada moneda con sus variantes en rendimiento (.F, .S, .B, .M), que también son de la persona. */
    private suspend fun holdings(): Map<String, Holding> {
        val out = linkedMapOf<String, Holding>()
        balances.get().forEach { (asset, b) ->
            val kind = asset.substringAfter('.', "")
            if (kind == "T") return@forEach // acciones tokenizadas: no son criptomonedas
            val total = b.balance.decimal()
            if (total.signum() <= 0) return@forEach
            val free = if (kind in LOCKED) BigDecimal.ZERO else total - b.holdTrade.decimal()
            out.getOrPut(KrakenNames.code(asset)) { Holding(BigDecimal.ZERO, BigDecimal.ZERO) }.let {
                it.total += total
                it.available += free.max(BigDecimal.ZERO)
            }
        }
        return out
    }

    private suspend fun coins() = holdings().filterKeys { it !in KrakenNames.FIAT }.mapKeys { Crypto.symbol(it.key) }

    override suspend fun account(): Account {
        val usd = holdings()["USD"]
        val coins = coins()
        val quotes = if (coins.isEmpty()) emptyMap() else market.quotes(coins.keys)
        fun total(price: (Quote) -> Double) = ((usd?.total ?: BigDecimal.ZERO) +
            coins.entries.sumOf { (s, h) -> h.total * (quotes[s]?.let(price) ?: 0.0).toBigDecimal() }).setScale(2, RoundingMode.HALF_UP)
        return Account(
            equity = total { it.price },
            lastEquity = total { it.previousClose },
            cashToInvest = (usd?.available ?: BigDecimal.ZERO).setScale(2, RoundingMode.DOWN),
            pendingDeposits = BigDecimal.ZERO,
            blocked = false,
        )
    }

    override suspend fun positions(): List<Position> {
        val coins = coins()
        if (coins.isEmpty()) return emptyList()
        val quotes = market.quotes(coins.keys)
        val lots = fills.get()
        return coins.mapNotNull { (symbol, h) ->
            val price = (quotes[symbol] ?: return@mapNotNull null).price.toBigDecimal()
            val lot = lots[symbol]
            // Si lo comprado por órdenes no coincide con lo que hay (monedas recibidas o compradas con
            // tarjeta), el costo sería falso: se deja como desconocido.
            val known = lot != null && (lot.qty - h.total).abs() <= h.total * COST_TOLERANCE
            Position(
                symbol, h.total, (h.total * price).setScale(2, RoundingMode.HALF_UP),
                if (known) lot.cost.setScale(2, RoundingMode.HALF_UP) else BigDecimal.ZERO, price, available = h.available,
            )
        }.filter { it.marketValue >= DUST }.sortedByDescending { it.marketValue }
    }

    private suspend fun loadFills(): Map<String, Lot> {
        val all = mutableMapOf<String, FillDto>()
        var cursor: String? = null
        for (page in 0 until MAX_PAGES) {
            val params = listOfNotNull("limit" to PAGE, "with_cursor" to "true", cursor?.let { "cursor" to it })
            val got = api.private("TradesHistory", TradesDto.serializer(), *params.toTypedArray())
            all += got.trades.orEmpty()
            cursor = got.cursor?.next ?: break
        }
        return all.values.sortedBy { it.time }.groupBy { KrakenNames.symbol(it.pair) }.mapNotNull { (symbol, trades) ->
            symbol?.let {
                it to trades.fold(Lot.NONE) { lot, t ->
                    val value = t.cost.decimal()
                    if (t.type == "buy") lot.after(t.vol.decimal(), (value + t.fee.decimal()).negate())
                    else lot.after(t.vol.decimal().negate(), value - t.fee.decimal())
                }
            }
        }.toMap()
    }

    override suspend fun feeRate(symbol: String): BigDecimal = fees[symbol] ?: try {
        api.private("TradeVolume", VolumeDto.serializer(), "pair" to KrakenNames.ask(symbol)).fees.orEmpty().values.firstOrNull()
            ?.fee?.toBigDecimalOrNull()?.movePointLeft(2)?.also { fees[symbol] = it } ?: USUAL_FEE
    } catch (e: BrokerException) {
        if (e.kind == Kind.SIN_CONEXION || e.kind == Kind.CLAVES) throw e
        USUAL_FEE
    }

    override suspend fun placeOrder(request: OrderRequest): Order {
        val id = krakenId(request.clientOrderId)
        val qty = requireNotNull(request.qty) { "Las órdenes de cripto llevan cantidad" }
        val limit = requireNotNull(request.limitPrice) { "Las órdenes de cripto llevan precio límite" }
        if (!keyChecked) checkKey()

        // Kraken solo evita duplicados entre órdenes abiertas, y estas se cierran al instante: antes de
        // enviar se comprueba que un intento anterior con el mismo identificador no se haya ejecutado.
        inFlight[id]?.let { until -> waitUntil(until) }
        find(id, request)?.let { return it.also { inFlight.remove(id) } }

        val deadline = api.serverNow() + DEADLINE_MILLIS
        inFlight[id] = deadline
        val sent = try {
            api.private(
                "AddOrder", AddedDto.serializer(),
                "ordertype" to "limit",
                "type" to if (request.side == Side.COMPRAR) "buy" else "sell",
                "pair" to KrakenNames.ask(request.symbol),
                "volume" to qty.toPlainString(),
                "price" to limit.toPlainString(),
                // Se ejecuta ya o se cancela: nunca queda una orden olvidada.
                "timeinforce" to "IOC",
                "oflags" to "fciq",
                "cl_ord_id" to id,
                "deadline" to Instant.ofEpochMilli(deadline).toString(),
                repeatable = false,
            )
        } catch (e: BrokerException) {
            when (e.kind) {
                Kind.SIN_CONEXION, Kind.SERVIDOR, Kind.INCIERTO -> return resolveUncertain(id, request, deadline, e)
                else -> {
                    inFlight.remove(id)
                    throw e
                }
            }
        } finally {
            forget()
        }
        inFlight.remove(id)
        repeat(4) { i ->
            pause(400L * (i + 1))
            val done = try { find(id, request) } catch (_: BrokerException) { null }
            if (done != null && !done.isOpen) return done.also { forget() }
        }
        forget()
        return Order(
            sent.txid.firstOrNull().orEmpty(), request.clientOrderId, request.symbol, request.side, OrderState.EN_ESPERA,
            notional = null, qty = qty, filledQty = BigDecimal.ZERO, filledPrice = null, submittedAt = Instant.ofEpochMilli(now()).toString(),
        )
    }

    /** Pasada la hora límite Kraken ya no puede ejecutarla, así que no encontrarla significa que no se compró. */
    private suspend fun resolveUncertain(id: String, request: OrderRequest, deadline: Long, original: BrokerException): Order {
        val found = try {
            find(id, request) ?: run {
                waitUntil(deadline)
                find(id, request)
            }
        } catch (e: BrokerException) {
            throw BrokerException(
                Kind.INCIERTO,
                "Se cortó la conexión y no sé si la orden llegó a Kraken. Revisa Actividad antes de repetirla.",
                e,
            )
        } finally {
            forget()
        }
        inFlight.remove(id)
        return found ?: throw original
    }

    private suspend fun waitUntil(serverMillis: Long) {
        val left = serverMillis + 1_000 - api.serverNow()
        if (left > 0) pause(left)
    }

    private suspend fun find(id: String, request: OrderRequest): Order? {
        fun Map<String, KrakenOrderDto>.match() = entries.firstOrNull { it.value.clientId == id }?.let { (txid, o) -> o.toOrder(txid) }
        val done = api.private("ClosedOrders", ClosedDto.serializer(), "cl_ord_id" to id).closed.orEmpty().match()
            ?: api.private("OpenOrders", OpenDto.serializer(), "cl_ord_id" to id).open.orEmpty().match()
        return done?.copy(clientOrderId = request.clientOrderId, symbol = request.symbol)
    }

    override suspend fun orders(): List<Order> {
        return (open.get() + closed.get()).mapNotNull { (txid, o) -> o.toOrder(txid) }.sortedByDescending { it.submittedAt }
    }

    override suspend fun cancel(orderId: String) {
        api.private("CancelOrder", JsonElement.serializer(), "txid" to orderId, repeatable = false)
        forget()
    }

    private fun forget() {
        balances.clear()
        fills.clear()
        closed.clear()
        open.clear()
    }

    /** Recuerda una respuesta unos segundos: Kraken limita mucho las consultas por minuto. */
    private inner class Recent<T : Any>(private val millis: Long, private val load: suspend () -> T) {
        private val lock = Mutex()
        private var at = 0L
        private var value: T? = null

        suspend fun get(): T = lock.withLock {
            value?.takeIf { now() - at in 0 until millis } ?: load().also { value = it; at = now() }
        }

        fun clear() {
            at = 0L
        }
    }

    companion object {
        /** Comisión de entrada de Kraken Pro para quien compra al precio del momento (diciembre de 2026). */
        val USUAL_FEE: BigDecimal = BigDecimal("0.008")
        private val DUST = BigDecimal("0.01")
        private val COST_TOLERANCE = BigDecimal("0.01")
        private val LOCKED = setOf("S", "M", "B")
        private const val DEADLINE_MILLIS = 15_000L
        private const val PAGE = "100"
        private const val MAX_PAGES = 6

        private val DANGEROUS = setOf("withdraw-funds", "add-withdraw-address", "update-withdraw-address")
        private val NEEDED = linkedMapOf(
            "query-funds" to "Query Funds",
            "query-open-trades" to "Query Open Orders & Trades",
            "query-closed-trades" to "Query Closed Orders & Trades",
            "modify-trades" to "Modify Orders",
            "close-trades" to "Cancel/Close Orders",
        )

        /** Kraken pide un UUID; el identificador de la app es ese mismo UUID con un prefijo. */
        internal fun krakenId(clientOrderId: String) = clientOrderId.removePrefix("inv-")
    }
}

@Serializable
private data class TimeDto(val unixtime: Long)

@Serializable
private data class TickerDto(
    @SerialName("a") val ask: List<String> = emptyList(),
    @SerialName("b") val bid: List<String> = emptyList(),
    @SerialName("c") val last: List<String> = emptyList(),
    /** Precio al empezar el día (medianoche UTC). Kraken lo manda como texto o como lista. */
    @SerialName("o") val open: JsonElement? = null,
) {
    fun openText(): String? = when (val o = open) {
        is JsonArray -> o.jsonArray.firstOrNull()?.jsonPrimitive?.content
        is JsonPrimitive -> o.content
        else -> null
    }
}

@Serializable
private data class PairDto(
    @SerialName("pair_decimals") val pairDecimals: Int = 2,
    @SerialName("lot_decimals") val lotDecimals: Int = 8,
    @SerialName("tick_size") val tickSize: String? = null,
    val ordermin: String? = null,
    val costmin: String? = null,
    val status: String = "online",
) {
    fun toPair(symbol: String) = CryptoPair(
        symbol, lotDecimals,
        tick = tickSize?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: BigDecimal.ONE.movePointLeft(pairDecimals),
        minQty = ordermin.decimal(), minCost = costmin.decimal(),
        open = status == "online" || status == "limit_only",
    )
}

@Serializable
private data class BalanceDto(val balance: String? = null, @SerialName("hold_trade") val holdTrade: String? = null)

@Serializable
private data class KeyInfoDto(val permissions: List<String> = emptyList())

@Serializable
private data class TradesDto(val trades: Map<String, FillDto>? = null, val cursor: CursorDto? = null)

@Serializable
private data class CursorDto(val next: String? = null)

@Serializable
private data class FillDto(
    val pair: String, val time: Double = 0.0, val type: String = "buy",
    val cost: String? = null, val fee: String? = null, val vol: String? = null,
)

@Serializable
private data class VolumeDto(val fees: Map<String, FeeDto>? = null)

@Serializable
private data class FeeDto(val fee: String? = null)

@Serializable
private data class AddedDto(val txid: List<String> = emptyList())

@Serializable
private data class ClosedDto(val closed: Map<String, KrakenOrderDto>? = null)

@Serializable
private data class OpenDto(val open: Map<String, KrakenOrderDto>? = null)

@Serializable
private data class KrakenOrderDto(
    val status: String = "open",
    val opentm: Double = 0.0,
    val descr: DescrDto = DescrDto(),
    val vol: String? = null,
    @SerialName("vol_exec") val volExec: String? = null,
    val cost: String? = null,
    @SerialName("cl_ord_id") val clientId: String? = null,
) {
    fun toOrder(txid: String): Order? {
        val done = volExec.decimal()
        val value = cost.decimal()
        return Order(
            id = txid,
            clientOrderId = clientId ?: txid,
            symbol = KrakenNames.symbol(descr.pair) ?: return null,
            side = if (descr.type == "sell") Side.VENDER else Side.COMPRAR,
            state = when {
                status == "open" && done.signum() > 0 -> OrderState.PARCIAL
                status == "open" || status == "pending" -> OrderState.EN_ESPERA
                // Cancelar lo que sobró de una orden ya ejecutada en parte no deshace lo comprado.
                done.signum() > 0 -> OrderState.COMPLETADA
                else -> OrderState.CANCELADA
            },
            notional = null,
            qty = vol?.toBigDecimalOrNull(),
            filledQty = done,
            filledPrice = if (done.signum() > 0) value.divide(done, 8, RoundingMode.HALF_UP) else null,
            submittedAt = Instant.ofEpochMilli((opentm * 1000).toLong()).toString(),
        )
    }
}

@Serializable
private data class DescrDto(val pair: String = "", val type: String = "buy")
