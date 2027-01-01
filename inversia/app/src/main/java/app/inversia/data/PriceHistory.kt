package app.inversia.data

import app.inversia.core.Mode
import app.inversia.core.ValuePoint
import kotlinx.serialization.Serializable

@Serializable
data class CachedSeries(val fetchedAtMillis: Long, val times: List<Long>, val closes: List<Double>)

/** Evita volver a descargar diez años de precios cada vez que se abre una pantalla. */
class PriceHistory(
    private val store: JsonStore<Map<String, CachedSeries>>,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend fun weekly(broker: Broker, symbols: Collection<String>): Map<String, List<ValuePoint>> {
        if (broker.mode == Mode.EJEMPLO) return broker.weeklyCloses(symbols)
        val fresh = store.value.filterValues { now() - it.fetchedAtMillis < MAX_AGE_MILLIS }
        val missing = symbols.filter { it !in fresh }
        val fetched = if (missing.isEmpty()) emptyMap() else broker.weeklyCloses(missing)
        if (fetched.isNotEmpty()) {
            store.update { old ->
                old + fetched.mapValues { (_, p) -> CachedSeries(now(), p.map { it.epochSeconds }, p.map { it.value }) }
            }
        }
        return symbols.mapNotNull { s ->
            val series = fetched[s] ?: fresh[s]?.let { c -> c.times.zip(c.closes) { t, v -> ValuePoint(t, v) } }
            series?.let { s to it }
        }.toMap()
    }

    fun clear() {
        store.update { emptyMap() }
    }

    private companion object {
        const val MAX_AGE_MILLIS = 20 * 60 * 60 * 1000L
    }
}
