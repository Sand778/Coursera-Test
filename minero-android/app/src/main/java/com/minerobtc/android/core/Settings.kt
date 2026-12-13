package com.minerobtc.android.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** Un pool tal como lo guarda el usuario. */
data class PoolSettings(val name: String, val url: String, val password: String = "x")

/**
 * Configuración de la app. Los valores por defecto son conservadores a propósito:
 * en un teléfono, minar calienta la batería, así que solo se mina mientras carga,
 * a media intensidad y con la mitad de los núcleos.
 */
data class Settings(
    val address: String = "",
    val workerName: String = "android",
    val pools: List<PoolSettings> = PRESET_POOLS,
    val threads: Int = defaultThreads(),
    val intensity: Int = 50,
    val suggestedDifficulty: Double = 0.0,
    val onlyWhileCharging: Boolean = true,
    val maxBatteryTemp: Int = 40,
    val minBatteryLevel: Int = 50,
    val pauseOnPowerSave: Boolean = true,
    val pauseOnThermal: Boolean = true,
    /** Ajusta sola la intensidad para la mayor velocidad sostenida sin recalentar. */
    val adaptiveEnabled: Boolean = true,
    val startOnBoot: Boolean = false,
    val pricePerKwh: Double = 0.15,
    val watts: Double = 5.0,
    val currency: String = "USD",
    val onboardingDone: Boolean = false,
    /** El usuario quiere que se mine: se respeta tras reinicios del sistema o de la app. */
    val miningEnabled: Boolean = false,
) {
    /** Pools con el usuario ya armado ("dirección.nombre_equipo"). */
    fun poolEndpoints(): List<PoolEndpoint> {
        val user = if (workerName.isNotEmpty()) "$address.$workerName" else address
        return pools.map { PoolEndpoint(it.name, it.url, user, it.password.ifEmpty { "x" }) }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("version", 1)
        put("direccion", address)
        put("nombre_equipo", workerName)
        put("pools", JSONArray().apply {
            pools.forEach { put(JSONObject().put("nombre", it.name).put("url", it.url).put("contrasena", it.password)) }
        })
        put("hilos", threads)
        put("intensidad", intensity)
        put("dificultad_sugerida", suggestedDifficulty)
        put("solo_cargando", onlyWhileCharging)
        put("temperatura_maxima", maxBatteryTemp)
        put("bateria_minima", minBatteryLevel)
        put("pausar_ahorro_energia", pauseOnPowerSave)
        put("pausar_calor_sistema", pauseOnThermal)
        put("optimizacion_automatica", adaptiveEnabled)
        put("arrancar_al_encender", startOnBoot)
        put("precio_kwh", pricePerKwh)
        put("consumo_watts", watts)
        put("moneda", currency)
        put("bienvenida_completada", onboardingDone)
        put("minando", miningEnabled)
    }

    companion object {
        const val MIN_TEMP = 35
        const val MAX_TEMP = 50
        val CORES: Int get() = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        val PRESET_POOLS = listOf(
            PoolSettings("Public Pool (solo, 0 % comisión)", "stratum+tcp://public-pool.io:21496"),
            PoolSettings("CKPool Solo (2 % comisión)", "stratum+tcp://solo.ckpool.org:3333"),
        )

        fun defaultThreads(): Int = (CORES / 2).coerceAtLeast(1)

        private val WORKER_RE = Regex("[^A-Za-z0-9_-]")

        fun cleanWorkerName(text: String): String = text.replace(WORKER_RE, "").take(32)

        /**
         * Completa campos faltantes y ajusta valores fuera de rango. Con [strict]
         * lanza [SettingsException] ante valores que el usuario debe corregir.
         */
        fun fromJson(raw: JSONObject?, strict: Boolean = false): Settings {
            val d = Settings()
            if (raw == null) return d

            var address = raw.optString("direccion", "").trim()
            if (address.isNotEmpty()) {
                val check = Address.validate(address)
                address = when {
                    check.valid -> Address.normalize(address)
                    strict -> throw SettingsException(check.message)
                    else -> "" // nunca se guarda una dirección inválida
                }
            }

            val pools = ArrayList<PoolSettings>()
            val poolsJson = raw.optJSONArray("pools")
            if (poolsJson != null) {
                for (i in 0 until poolsJson.length()) {
                    val item = poolsJson.optJSONObject(i) ?: continue
                    val url = item.optString("url", "").trim()
                    if (url.isEmpty()) continue
                    try {
                        parsePoolUrl(url)
                    } catch (e: IllegalArgumentException) {
                        if (strict) throw SettingsException("La dirección del pool «$url» no es válida: ${e.message}.")
                        continue
                    }
                    pools += PoolSettings(
                        item.optString("nombre", "").ifBlank { url }.take(60),
                        url,
                        item.optString("contrasena", "").ifBlank { "x" }.take(120),
                    )
                }
            }
            if (pools.isEmpty() && strict && poolsJson != null) throw SettingsException("Elige al menos un pool.")

            val currency = raw.optString("moneda", "USD").uppercase()
            return Settings(
                address = address,
                workerName = cleanWorkerName(raw.optString("nombre_equipo", d.workerName)).ifEmpty { d.workerName },
                pools = if (pools.isEmpty()) PRESET_POOLS else pools.take(5),
                threads = clampInt(raw, "hilos", 1, CORES, d.threads),
                intensity = clampInt(raw, "intensidad", 10, 100, d.intensity),
                suggestedDifficulty = clampDouble(raw, "dificultad_sugerida", 0.0, 1e12, 0.0),
                onlyWhileCharging = raw.optBoolean("solo_cargando", d.onlyWhileCharging),
                maxBatteryTemp = clampInt(raw, "temperatura_maxima", MIN_TEMP, MAX_TEMP, d.maxBatteryTemp),
                minBatteryLevel = clampInt(raw, "bateria_minima", 10, 100, d.minBatteryLevel),
                pauseOnPowerSave = raw.optBoolean("pausar_ahorro_energia", d.pauseOnPowerSave),
                pauseOnThermal = raw.optBoolean("pausar_calor_sistema", d.pauseOnThermal),
                adaptiveEnabled = raw.optBoolean("optimizacion_automatica", d.adaptiveEnabled),
                startOnBoot = raw.optBoolean("arrancar_al_encender", d.startOnBoot),
                pricePerKwh = clampDouble(raw, "precio_kwh", 0.0, 100.0, d.pricePerKwh),
                watts = clampDouble(raw, "consumo_watts", 0.5, 5000.0, d.watts),
                currency = if (currency in setOf("USD", "EUR")) currency else "USD",
                onboardingDone = raw.optBoolean("bienvenida_completada", false),
                miningEnabled = raw.optBoolean("minando", false),
            )
        }

        private fun clampInt(raw: JSONObject, key: String, low: Int, high: Int, default: Int): Int {
            val value = raw.optDouble(key, Double.NaN)
            if (value.isNaN() || value.isInfinite()) return default
            return Math.round(value.coerceIn(low.toDouble(), high.toDouble())).toInt()
        }

        private fun clampDouble(raw: JSONObject, key: String, low: Double, high: Double, default: Double): Double {
            val value = raw.optDouble(key, Double.NaN)
            if (value.isNaN() || value.isInfinite()) return default
            return value.coerceIn(low, high)
        }
    }
}

class SettingsException(message: String) : Exception(message)

/** Acceso seguro (sincronizado y con escritura atómica) al archivo de configuración. */
class SettingsStore(private val file: File) {
    @Volatile
    var current: Settings = load()
        private set

    private fun load(): Settings {
        if (!file.exists()) return Settings().also { write(it) }
        return try {
            Settings.fromJson(JSONObject(file.readText(Charsets.UTF_8)))
        } catch (e: Exception) {
            val backup = File(file.parentFile, "config.corrupto-${System.currentTimeMillis()}.json")
            MinerLog.e("Config", "Configuración dañada; copia guardada en ${backup.name}. Se usan valores por defecto.", e)
            file.renameTo(backup)
            Settings().also { write(it) }
        }
    }

    /** Aplica cambios validados; lanza [SettingsException] si algo no es válido. */
    @Synchronized
    fun update(transform: (Settings) -> Settings): Settings {
        val validated = Settings.fromJson(transform(current).toJson(), strict = true)
        write(validated)
        current = validated
        return validated
    }

    private fun write(settings: Settings) {
        try {
            writeAtomic(file, settings.toJson().toString(2))
        } catch (e: IOException) {
            MinerLog.e("Config", "No se pudo guardar la configuración", e)
        }
    }
}

/** Escribe un archivo sin riesgo de dejarlo a medias si se apaga el teléfono. */
fun writeAtomic(file: File, text: String) {
    file.parentFile?.mkdirs()
    val tmp = File(file.parentFile, "${file.name}.tmp")
    FileOutputStream(tmp).use { out ->
        out.write(text.toByteArray(Charsets.UTF_8))
        out.flush()
        out.fd.sync()
    }
    if (!tmp.renameTo(file)) {
        tmp.delete()
        throw IOException("no se pudo reemplazar ${file.name}")
    }
}
