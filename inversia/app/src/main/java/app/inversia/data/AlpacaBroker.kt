package app.inversia.data

import app.inversia.core.Account
import app.inversia.core.AssetInfo
import app.inversia.core.HistoryRange
import app.inversia.core.MarketClock
import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.core.OrderRequest
import app.inversia.core.OrderState
import app.inversia.core.Position
import app.inversia.core.Quote
import app.inversia.core.Side
import app.inversia.core.ValuePoint
import app.inversia.data.BrokerException.Kind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class AlpacaKeys(val id: String, val secret: String)

/**
 * Cuenta de Alpaca de la propia persona (Trading API). La app nunca custodia dinero:
 * solo envía órdenes a esa cuenta con las claves que la persona guardó en su teléfono.
 */
class AlpacaBroker(
    override val mode: Mode,
    private val keys: AlpacaKeys,
    private val client: OkHttpClient = defaultClient,
    private val tradingUrl: HttpUrl = (if (mode == Mode.REAL) LIVE_URL else PAPER_URL).toHttpUrl(),
    private val dataUrl: HttpUrl = DATA_URL.toHttpUrl(),
) : Broker {

    init {
        require(mode != Mode.EJEMPLO) { "El modo ejemplo no usa Alpaca" }
    }

    override suspend fun account(): Account {
        val a = get<AccountDto>(trading("account"))
        val cash = listOfNotNull(a.cash, a.nonMarginableBuyingPower).minOfOrNull { BigDecimal(it) } ?: BigDecimal.ZERO
        return Account(
            equity = a.equity.decimal(),
            lastEquity = a.lastEquity.decimal(),
            cashToInvest = cash.max(BigDecimal.ZERO),
            pendingDeposits = a.pendingTransferIn.decimal(),
            blocked = a.tradingBlocked || a.accountBlocked,
        )
    }

    override suspend fun positions(): List<Position> =
        get<List<PositionDto>>(trading("positions"))
            .filter { it.assetClass == "us_equity" && it.side == "long" }
            .map {
                Position(
                    symbol = it.symbol,
                    qty = it.qty.decimal(),
                    marketValue = it.marketValue.decimal(),
                    costBasis = it.costBasis.decimal(),
                    price = it.currentPrice.decimal(),
                )
            }
            .sortedByDescending { it.marketValue }

    override suspend fun history(range: HistoryRange): List<ValuePoint> {
        val period = when (range) {
            HistoryRange.MES -> "1M"
            HistoryRange.TRES_MESES -> "3M"
            HistoryRange.ANIO -> "1A"
            HistoryRange.TODO -> "5A"
        }
        val h = get<HistoryDto>(
            trading("account/portfolio/history") {
                addQueryParameter("period", period)
                addQueryParameter("timeframe", "1D")
            },
        )
        // Antes del primer depósito Alpaca devuelve ceros; no son parte de la historia.
        return h.timestamp.zip(h.equity)
            .mapNotNull { (t, v) -> v?.let { ValuePoint(t, it) } }
            .dropWhile { it.value <= 0.0 }
    }

    override suspend fun quotes(symbols: Collection<String>): Map<String, Quote> {
        if (symbols.isEmpty()) return emptyMap()
        val raw = get<Map<String, SnapshotDto?>>(
            data("stocks/snapshots") {
                addQueryParameter("symbols", symbols.joinToString(","))
                addQueryParameter("feed", "iex")
            },
        )
        return raw.mapNotNull { (symbol, s) ->
            if (s == null) return@mapNotNull null
            val price = s.latestTrade?.p ?: s.dailyBar?.c ?: return@mapNotNull null
            symbol to Quote(price, s.prevDailyBar?.c ?: price)
        }.toMap()
    }

    override suspend fun weeklyCloses(symbols: Collection<String>): Map<String, List<ValuePoint>> {
        if (symbols.isEmpty()) return emptyMap()
        val now = Instant.now()
        val out = mutableMapOf<String, MutableList<ValuePoint>>()
        var pageToken: String? = null
        do {
            val page = get<BarsDto>(
                data("stocks/bars") {
                    addQueryParameter("symbols", symbols.joinToString(","))
                    addQueryParameter("timeframe", "1Week")
                    addQueryParameter("start", LocalDate.now(ZoneOffset.UTC).minusYears(HISTORY_YEARS).toString())
                    // El plan gratuito no permite pedir los últimos 15 minutos del mercado completo.
                    addQueryParameter("end", now.minus(20, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.SECONDS).toString())
                    addQueryParameter("adjustment", "all")
                    addQueryParameter("feed", "sip")
                    addQueryParameter("limit", "10000")
                    pageToken?.let { addQueryParameter("page_token", it) }
                },
            )
            page.bars.orEmpty().forEach { (symbol, bars) ->
                out.getOrPut(symbol) { mutableListOf() } +=
                    bars.map { ValuePoint(Instant.parse(it.t).epochSecond, it.c) }
            }
            pageToken = page.nextPageToken
        } while (pageToken != null)
        return out
    }

    override suspend fun asset(symbol: String): AssetInfo? = try {
        get<AssetDto>(trading("assets/$symbol")).toInfo()
    } catch (e: NotFound) {
        null
    }

    private var allAssets: List<AssetInfo>? = null

    override suspend fun search(text: String): List<AssetInfo> {
        val query = text.trim()
        if (query.isEmpty()) return emptyList()
        val all = allAssets ?: get<List<AssetDto>>(
            trading("assets") {
                addQueryParameter("status", "active")
                addQueryParameter("asset_class", "us_equity")
            },
        ).filter { it.tradable }.map { it.toInfo() }.also { allAssets = it }
        return withContext(Dispatchers.Default) { rankSearch(all, query) }
    }

    override suspend fun clock(): MarketClock =
        get<ClockDto>(trading("clock")).let { MarketClock(it.isOpen, it.nextOpen) }

    override suspend fun placeOrder(request: OrderRequest): Order {
        val body = buildJsonObject {
            put("symbol", request.symbol)
            put("side", if (request.side == Side.COMPRAR) "buy" else "sell")
            put("type", "market")
            put("time_in_force", "day")
            put("client_order_id", request.clientOrderId)
            request.notional?.let { put("notional", it.toPlainString()) }
            request.qty?.let { put("qty", it.toPlainString()) }
        }.toString()
        val http = Request.Builder().url(trading("orders")).post(body.toRequestBody(JSON)).build()
        return try {
            decode<OrderDto>(execute(http)).toOrder()
        } catch (e: BrokerException) {
            when (e.kind) {
                // La orden pudo haber llegado aunque no recibimos respuesta: se pregunta por
                // su identificador en vez de suponer. También cubre el reintento duplicado.
                Kind.SIN_CONEXION, Kind.SERVIDOR, Kind.INCIERTO -> resolveUncertain(request, e)
                Kind.RECHAZADA -> findOrder(request.clientOrderId) ?: throw e
                else -> throw e
            }
        }
    }

    private suspend fun resolveUncertain(request: OrderRequest, original: BrokerException): Order {
        val found = try {
            findOrder(request.clientOrderId)
        } catch (e: BrokerException) {
            throw BrokerException(
                Kind.INCIERTO,
                "Se cortó la conexión y no sé si la orden llegó. Revisa Actividad antes de repetirla.",
                e,
            )
        }
        return found ?: throw original
    }

    private suspend fun findOrder(clientOrderId: String): Order? = try {
        get<OrderDto>(
            trading("orders:by_client_order_id") { addQueryParameter("client_order_id", clientOrderId) },
        ).toOrder()
    } catch (e: NotFound) {
        null
    }

    override suspend fun orders(): List<Order> =
        get<List<OrderDto>>(
            trading("orders") {
                addQueryParameter("status", "all")
                addQueryParameter("limit", "100")
                addQueryParameter("direction", "desc")
            },
        ).filter { it.assetClass == "us_equity" && it.symbol != null }.map { it.toOrder() }

    override suspend fun cancel(orderId: String) {
        execute(Request.Builder().url(trading("orders/$orderId")).delete().build())
    }

    // --- HTTP ---

    private fun trading(path: String, query: HttpUrl.Builder.() -> Unit = {}) =
        tradingUrl.newBuilder().addPathSegments("v2/$path").apply(query).build()

    private fun data(path: String, query: HttpUrl.Builder.() -> Unit = {}) =
        dataUrl.newBuilder().addPathSegments("v2/$path").apply(query).build()

    private suspend inline fun <reified T> get(url: HttpUrl): T =
        decode(execute(Request.Builder().url(url).get().build()))

    private suspend inline fun <reified T> decode(body: String): T = withContext(Dispatchers.Default) {
        try {
            json.decodeFromString<T>(body)
        } catch (e: IllegalArgumentException) {
            throw BrokerException(Kind.INCIERTO, "Alpaca respondió algo que la app no entiende. Inténtalo más tarde.", e)
        }
    }

    private suspend fun execute(request: Request): String {
        val signed = request.newBuilder()
            .header("APCA-API-KEY-ID", keys.id)
            .header("APCA-API-SECRET-KEY", keys.secret)
            .build()
        val (code, body) = try {
            client.newCall(signed).await()
        } catch (e: IOException) {
            throw BrokerException(Kind.SIN_CONEXION, "No pude conectar con Alpaca. Revisa tu internet.", e)
        }
        if (code in 200..299) return body
        throw failure(code, body)
    }

    private class NotFound : BrokerException(Kind.RECHAZADA, "Alpaca no encontró lo que pedí. Actualiza e inténtalo otra vez.")

    private fun failure(code: Int, body: String): BrokerException {
        val message = runCatching { json.decodeFromString<ErrorDto>(body).message }.getOrNull().orEmpty()
        return when {
            code == 404 -> NotFound()
            message.contains("insufficient", ignoreCase = true) ->
                BrokerException(Kind.SIN_FONDOS, "No tienes suficiente para esta orden. Revisa tu efectivo o lo que ya está en espera.")
            code == 401 || (code == 403 && (message.isEmpty() || message.contains("forbidden", ignoreCase = true))) ->
                BrokerException(
                    Kind.CLAVES,
                    "Alpaca no aceptó las claves. Las de práctica y las de dinero real son distintas: revisa cuáles pegaste.",
                )
            code == 429 -> BrokerException(Kind.LIMITE, "Demasiadas consultas seguidas. Espera un minuto.")
            code in 500..599 -> BrokerException(Kind.SERVIDOR, "Alpaca tiene problemas en este momento. Inténtalo más tarde.")
            else -> BrokerException(
                Kind.RECHAZADA,
                if (message.isEmpty()) "Alpaca rechazó la solicitud (código $code)." else "Alpaca rechazó la solicitud: $message",
            )
        }
    }

    companion object {
        const val PAPER_URL = "https://paper-api.alpaca.markets/"
        const val LIVE_URL = "https://api.alpaca.markets/"
        const val DATA_URL = "https://data.alpaca.markets/"
        private const val HISTORY_YEARS = 10L
        private val JSON = "application/json".toMediaType()
        private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

        val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .callTimeout(60, TimeUnit.SECONDS)
                .build()
        }

        internal fun rankSearch(all: List<AssetInfo>, query: String): List<AssetInfo> {
            val q = query.uppercase()
            return all.mapNotNull { a ->
                val name = a.name.uppercase()
                val score = when {
                    a.symbol == q -> 0
                    a.symbol.startsWith(q) -> 1
                    name.startsWith(q) -> 2
                    name.split(' ').any { it.startsWith(q) } -> 3
                    q.length >= 3 && name.contains(q) -> 4
                    else -> return@mapNotNull null
                }
                score to a
            }.sortedWith(compareBy({ it.first }, { it.second.symbol.length }, { it.second.symbol }))
                .take(30).map { it.second }
        }
    }
}

private suspend fun Call.await(): Pair<Int, String> = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) = cont.resumeWithException(e)
        override fun onResponse(call: Call, response: Response) {
            val result = try {
                response.use { it.code to it.body!!.string() }
            } catch (e: IOException) {
                cont.resumeWithException(e)
                return
            }
            cont.resume(result)
        }
    })
}

private fun String?.decimal(): BigDecimal = this?.toBigDecimalOrNull() ?: BigDecimal.ZERO

@Serializable
private data class ErrorDto(val message: String = "")

@Serializable
private data class AccountDto(
    val equity: String? = null,
    @SerialName("last_equity") val lastEquity: String? = null,
    val cash: String? = null,
    @SerialName("non_marginable_buying_power") val nonMarginableBuyingPower: String? = null,
    @SerialName("pending_transfer_in") val pendingTransferIn: String? = null,
    @SerialName("trading_blocked") val tradingBlocked: Boolean = false,
    @SerialName("account_blocked") val accountBlocked: Boolean = false,
)

@Serializable
private data class PositionDto(
    val symbol: String,
    @SerialName("asset_class") val assetClass: String = "us_equity",
    val side: String = "long",
    val qty: String,
    @SerialName("market_value") val marketValue: String? = null,
    @SerialName("cost_basis") val costBasis: String? = null,
    @SerialName("current_price") val currentPrice: String? = null,
)

@Serializable
private data class HistoryDto(val timestamp: List<Long> = emptyList(), val equity: List<Double?> = emptyList())

@Serializable
private data class SnapshotDto(val latestTrade: TradeDto? = null, val dailyBar: BarDto? = null, val prevDailyBar: BarDto? = null)

@Serializable
private data class TradeDto(val p: Double)

@Serializable
private data class BarDto(val t: String, val c: Double)

@Serializable
private data class BarsDto(
    val bars: Map<String, List<BarDto>>? = null,
    @SerialName("next_page_token") val nextPageToken: String? = null,
)

@Serializable
private data class AssetDto(
    val symbol: String,
    val name: String? = null,
    val status: String = "active",
    val tradable: Boolean = false,
    val fractionable: Boolean = false,
) {
    fun toInfo() = AssetInfo(symbol, cleanName(name ?: symbol), tradable && status == "active", fractionable)

    private fun cleanName(n: String) = n
        .replace(Regex("""\s+(Class [A-C] )?(Common Stock|Common Shares|Ordinary Shares).*$""", RegexOption.IGNORE_CASE), "")
        .trim().ifEmpty { symbol }
}

@Serializable
private data class ClockDto(
    @SerialName("is_open") val isOpen: Boolean,
    @SerialName("next_open") val nextOpen: String? = null,
)

@Serializable
private data class OrderDto(
    val id: String,
    @SerialName("client_order_id") val clientOrderId: String = "",
    val symbol: String? = null,
    @SerialName("asset_class") val assetClass: String? = "us_equity",
    val side: String = "buy",
    val status: String,
    val notional: String? = null,
    val qty: String? = null,
    @SerialName("filled_qty") val filledQty: String? = null,
    @SerialName("filled_avg_price") val filledAvgPrice: String? = null,
    @SerialName("submitted_at") val submittedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
) {
    fun toOrder() = Order(
        id = id,
        clientOrderId = clientOrderId,
        symbol = symbol.orEmpty(),
        side = if (side == "sell") Side.VENDER else Side.COMPRAR,
        state = when (status) {
            "filled" -> OrderState.COMPLETADA
            "partially_filled" -> OrderState.PARCIAL
            "canceled", "expired", "replaced", "done_for_day" -> OrderState.CANCELADA
            "rejected", "suspended" -> OrderState.RECHAZADA
            else -> OrderState.EN_ESPERA
        },
        notional = notional?.toBigDecimalOrNull(),
        qty = qty?.toBigDecimalOrNull(),
        filledQty = filledQty.decimal(),
        filledPrice = filledAvgPrice?.toBigDecimalOrNull(),
        submittedAt = submittedAt ?: createdAt.orEmpty(),
    )
}
