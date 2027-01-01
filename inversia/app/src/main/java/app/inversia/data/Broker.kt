package app.inversia.data

import app.inversia.core.Account
import app.inversia.core.AssetInfo
import app.inversia.core.HistoryRange
import app.inversia.core.MarketClock
import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.core.OrderRequest
import app.inversia.core.Position
import app.inversia.core.Quote
import app.inversia.core.ValuePoint

interface Broker {
    val mode: Mode
    suspend fun account(): Account
    suspend fun positions(): List<Position>
    suspend fun history(range: HistoryRange): List<ValuePoint>
    suspend fun quotes(symbols: Collection<String>): Map<String, Quote>

    /** Cierres semanales, del más viejo al más nuevo, ajustados por divisiones y dividendos. */
    suspend fun weeklyCloses(symbols: Collection<String>): Map<String, List<ValuePoint>>
    suspend fun asset(symbol: String): AssetInfo?
    suspend fun search(text: String): List<AssetInfo>
    suspend fun clock(): MarketClock
    suspend fun placeOrder(request: OrderRequest): Order
    suspend fun orders(): List<Order>
    suspend fun cancel(orderId: String)
}

/** [userMessage] ya está redactado para mostrarse tal cual. */
open class BrokerException(
    val kind: Kind,
    val userMessage: String,
    cause: Throwable? = null,
) : Exception(userMessage, cause) {
    enum class Kind { SIN_CLAVES, CLAVES, SIN_CONEXION, SIN_FONDOS, RECHAZADA, LIMITE, INCIERTO, SERVIDOR }
}
