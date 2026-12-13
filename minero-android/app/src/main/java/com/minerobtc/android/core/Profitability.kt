package com.minerobtc.android.core

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.expm1

/** Datos de la red de Bitcoin necesarios para la calculadora. */
data class NetworkData(
    val difficulty: Double,
    val networkHashrate: Double,
    val height: Int,
    val feesPerBlockBtc: Double,
    val priceUsd: Double,
    val priceEur: Double,
    val source: String,
    val approximate: Boolean,
    val fetchedAt: Long = System.currentTimeMillis(),
) {
    fun price(currency: String) = if (currency == "EUR") priceEur else priceUsd

    companion object {
        /** Valores aproximados para cuando no hay internet (solo dan un orden de magnitud). */
        val FALLBACK = NetworkData(
            difficulty = 1.5e14,
            networkHashrate = 1.0e21,
            height = 925_000,
            feesPerBlockBtc = 0.02,
            priceUsd = 100_000.0,
            priceEur = 90_000.0,
            source = "valores aproximados (sin conexión)",
            approximate = true,
        )
    }
}

data class ProfitResult(
    val hashrate: Double,
    val currency: String,
    val btcPrice: Double,
    val blockRewardBtc: Double,
    val networkShare: Double,
    val blocksPerDay: Double,
    val probabilityDay: Double,
    val probabilityYear: Double,
    val yearsToBlock: Double,
    val btcPerDay: Double,
    val incomePerMonth: Double,
    val kwhPerDay: Double,
    val costPerMonth: Double,
    val balancePerMonth: Double,
    val prizeIfBlock: Double,
    val asicTimesFaster: Double?,
    val summary: String,
)

/**
 * Calculadora de rentabilidad con datos reales de la red, para que el usuario vea
 * con números honestos qué puede esperar de su teléfono.
 */
object Profitability {
    private const val CACHE_MS = 10 * 60_000L
    private const val TIMEOUT_MS = 8_000
    private const val SECONDS_PER_DAY = 86_400.0
    const val UNIVERSE_AGE_YEARS = 13.8e9
    const val ASIC_REFERENCE_HS = 200e12 // un minero ASIC moderno ronda los 200 TH/s

    @Volatile private var cache: NetworkData? = null

    /** Lector de URLs reemplazable (las pruebas no salen a internet). */
    @Volatile var fetcher: (String) -> String = ::httpGet

    private fun httpGet(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("User-Agent", USER_AGENT)
        try {
            if (connection.responseCode !in 200..299) throw java.io.IOException("HTTP ${connection.responseCode}")
            return connection.inputStream.use { it.readBytes().decodeToString().trim() }
        } finally {
            connection.disconnect()
        }
    }

    private fun fromMempool(): NetworkData {
        val base = "https://mempool.space/api"
        val mining = JSONObject(fetcher("$base/v1/mining/hashrate/3d"))
        val height = fetcher("$base/blocks/tip/height").toInt()
        val prices = JSONObject(fetcher("$base/v1/prices"))
        val fees = try {
            val rewards = JSONObject(fetcher("$base/v1/mining/reward-stats/144"))
            val blocks = rewards.getLong("endBlock") - rewards.getLong("startBlock") + 1
            rewards.getString("totalFee").toDouble() / blocks.coerceAtLeast(1) / 1e8
        } catch (_: Exception) {
            NetworkData.FALLBACK.feesPerBlockBtc
        }
        return NetworkData(
            difficulty = mining.getDouble("currentDifficulty"),
            networkHashrate = mining.getDouble("currentHashrate"),
            height = height,
            feesPerBlockBtc = fees,
            priceUsd = prices.getDouble("USD"),
            priceEur = prices.getDouble("EUR"),
            source = "mempool.space",
            approximate = false,
        )
    }

    private fun fromBlockchainInfo(): NetworkData {
        val difficulty = fetcher("https://blockchain.info/q/getdifficulty").toDouble()
        val height = fetcher("https://blockchain.info/q/getblockcount").toInt()
        val ticker = JSONObject(fetcher("https://blockchain.info/ticker"))
        return NetworkData(
            difficulty = difficulty,
            networkHashrate = difficulty * Bitcoin.NONCE_SPACE / 600,
            height = height,
            feesPerBlockBtc = NetworkData.FALLBACK.feesPerBlockBtc,
            priceUsd = ticker.getJSONObject("USD").getDouble("last"),
            priceEur = ticker.getJSONObject("EUR").getDouble("last"),
            source = "blockchain.info",
            approximate = false,
        )
    }

    /** Datos actuales de la red (con caché de 10 minutos y respaldo sin conexión). Bloquea: llamar fuera del hilo principal. */
    fun networkData(force: Boolean = false): NetworkData {
        val cached = cache
        if (!force && cached != null && System.currentTimeMillis() - cached.fetchedAt < CACHE_MS) return cached
        val errors = ArrayList<String>()
        for ((name, source) in listOf("mempool.space" to ::fromMempool, "blockchain.info" to ::fromBlockchainInfo)) {
            try {
                val data = source()
                require(data.difficulty > 0 && data.priceUsd > 0) { "datos incoherentes" }
                cache = data
                return data
            } catch (e: Exception) {
                errors += "$name: ${e.message}"
            }
        }
        MinerLog.i("Rentabilidad", "Sin datos de la red en línea (${errors.joinToString("; ")}); se usan valores aproximados.")
        return NetworkData.FALLBACK.copy(fetchedAt = System.currentTimeMillis())
    }

    fun calculate(hashrate: Double, watts: Double, pricePerKwh: Double, network: NetworkData, currency: String = "USD"): ProfitResult {
        val rate = hashrate.coerceAtLeast(0.0)
        val price = network.price(currency)
        val reward = Bitcoin.blockSubsidyBtc(network.height) + network.feesPerBlockBtc
        val netRate = if (network.networkHashrate > 0) network.networkHashrate else network.difficulty * Bitcoin.NONCE_SPACE / 600

        val blocksPerDay = rate * SECONDS_PER_DAY / (network.difficulty * Bitcoin.NONCE_SPACE)
        val btcPerDay = blocksPerDay * reward
        val incomePerDay = btcPerDay * price
        val kwhPerDay = watts * 24 / 1000
        val costPerDay = kwhPerDay * pricePerKwh
        val years = if (blocksPerDay == 0.0) Double.POSITIVE_INFINITY else 1 / (blocksPerDay * 365)

        val summary = buildString {
            append("Con ${Format.hashrate(rate)} tardarías en promedio ${Format.years(years)} en encontrar un bloque en solitario.")
            if (years > UNIVERSE_AGE_YEARS) append(" Eso es más que la edad del universo (13.800 millones de años).")
            if (costPerDay > incomePerDay && incomePerDay > 0) {
                append(" La electricidad te costaría unas ${Format.bigNumber(costPerDay / incomePerDay)} veces más de lo que ganarías en promedio.")
            }
        }
        return ProfitResult(
            hashrate = rate,
            currency = currency,
            btcPrice = price,
            blockRewardBtc = reward,
            networkShare = if (netRate > 0) rate / netRate else 0.0,
            blocksPerDay = blocksPerDay,
            probabilityDay = -expm1(-blocksPerDay),
            probabilityYear = -expm1(-blocksPerDay * 365),
            yearsToBlock = years,
            btcPerDay = btcPerDay,
            incomePerMonth = incomePerDay * 30,
            kwhPerDay = kwhPerDay,
            costPerMonth = costPerDay * 30,
            balancePerMonth = (incomePerDay - costPerDay) * 30,
            prizeIfBlock = reward * price,
            asicTimesFaster = if (rate > 0) ASIC_REFERENCE_HS / rate else null,
            summary = summary,
        )
    }
}
