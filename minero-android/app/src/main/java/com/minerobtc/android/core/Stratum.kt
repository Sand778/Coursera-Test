package com.minerobtc.android.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.math.min
import kotlin.random.Random

const val USER_AGENT = "MineroBTC-Android/1.0.0"

/** Un pool configurado, con el usuario ya armado (dirección.nombre_equipo). */
data class PoolEndpoint(val name: String, val url: String, val user: String, val password: String = "x")

data class PoolAddress(val host: String, val port: Int, val tls: Boolean)

enum class PoolState(val label: String) {
    DISCONNECTED("Desconectado"),
    CONNECTING("Conectando"),
    CONNECTED("Conectado"),
    RECONNECTING("Reconectando"),
    ERROR("Error"),
}

/** Datos que acompañan a una acción enviada, para registrar su resultado. */
data class ShareContext(
    val seq: Long,
    val difficulty: Double,
    val hash: String,
    val isBlock: Boolean,
    var latencyMs: Double? = null,
)

interface StratumListener {
    fun onJob(job: StratumJob)
    fun onShareResult(context: ShareContext, accepted: Boolean, reason: String)
    fun onState(state: PoolState, detail: String)
}

/** Devuelve servidor, puerto y si usa TLS a partir de "stratum+tcp://host:puerto". */
fun parsePoolUrl(url: String): PoolAddress {
    var text = url.trim()
    if (!text.contains("://")) text = "stratum+tcp://$text"
    val uri = try {
        URI(text)
    } catch (e: Exception) {
        throw IllegalArgumentException("dirección del pool no válida")
    }
    val scheme = uri.scheme?.lowercase() ?: ""
    require(scheme in setOf("stratum+tcp", "stratum+ssl", "stratum+tls", "tcp", "ssl", "tls", "stratum")) {
        "esquema no soportado: ${uri.scheme}"
    }
    val host = uri.host
    require(!host.isNullOrBlank()) { "falta el servidor del pool" }
    require(uri.port in 1..65535) { "falta el puerto del pool (por ejemplo :3333)" }
    return PoolAddress(host, uri.port, scheme.endsWith("ssl") || scheme.endsWith("tls"))
}

private class AuthorizationException(message: String) : Exception(message)

/**
 * Cliente Stratum V1: mantiene la conexión con el pool y entrega trabajos.
 *
 * Robustez: reconexión con espera exponencial y aleatoria, conmutación a pools de
 * respaldo y regreso al principal, detección de conexiones "zombis", TLS,
 * client.reconnect, mining.set_extranonce y mining.suggest_difficulty. Ningún
 * error del pool puede tumbar la app: todo queda registrado.
 */
class StratumClient(
    private val pools: List<PoolEndpoint>,
    private val listener: StratumListener,
    private val suggestDifficulty: (() -> Double)? = null,
    private val timing: Timing = Timing(),
) : Thread("stratum") {

    /** Tiempos configurables (las pruebas usan valores cortos). */
    data class Timing(
        val handshakeTimeoutMs: Long = 30_000,
        val inactivityTimeoutMs: Long = 300_000,
        val submitTimeoutMs: Long = 90_000,
        val returnToPrimaryAfterMs: Long = 15 * 60_000,
        val maxBackoffMs: Long = 60_000,
        val authRetryMs: Long = 60_000,
        val connectTimeoutMs: Int = 15_000,
    )

    private class Pending(val method: String, val sentAt: Long, val context: ShareContext?)

    private val tag = "Stratum"
    private val ids = AtomicInteger(1)
    private val pending = ConcurrentHashMap<Int, Pending>()
    private val sendLock = Any()
    private val stopLock = Object()

    @Volatile private var stopped = false
    @Volatile private var socket: Socket? = null
    @Volatile private var output: OutputStream? = null
    @Volatile private var reconnectTo: Pair<String, Int>? = null
    @Volatile private var authFailed = false

    @Volatile var poolIndex = 0; private set
    @Volatile var session = 0; private set
    @Volatile var state = PoolState.DISCONNECTED; private set
    @Volatile var stateDetail = ""; private set
    @Volatile var extranonce1: String? = null; private set
    @Volatile var extranonce2Size = 4; private set
    @Volatile var difficulty = 1.0; private set
    @Volatile var authorized = false; private set
    @Volatile var connectedSince: Long? = null; private set
    @Volatile var lastJobAt: Long? = null; private set
    @Volatile var latencyMs: Double? = null; private set
    @Volatile private var lastMessageAt = 0L

    init {
        require(pools.isNotEmpty()) { "se necesita al menos un pool" }
        isDaemon = true
    }

    val currentPool: PoolEndpoint get() = pools[poolIndex]

    fun shutdown() {
        stopped = true
        synchronized(stopLock) { stopLock.notifyAll() }
        closeSocket()
    }

    /** Envía una acción (share). Devuelve false si no se pudo enviar. */
    fun submit(job: StratumJob, extranonce2Hex: String, nonceHex: String, context: ShareContext): Boolean {
        if (job.session != session || socket == null) return false
        val params = JSONArray().put(currentPool.user).put(job.poolJobId).put(extranonce2Hex).put(job.ntime).put(nonceHex)
        return call("mining.submit", params, context) != null
    }

    // ------------------------------------------------------------------ bucle principal

    override fun run() {
        var failures = 0
        var primaryLeftAt: Long? = null
        while (!stopped) {
            val pool = currentPool
            val started = now()
            authFailed = false
            var authError = ""
            try {
                runSession(pool)
            } catch (e: AuthorizationException) {
                authError = "El pool «${pool.name}» rechazó la dirección o el usuario (${e.message})"
                setState(PoolState.ERROR, authError)
                MinerLog.e(tag, "Autorización rechazada por ${pool.name}: ${e.message}")
            } catch (e: IOException) {
                if (!stopped) MinerLog.w(tag, "Conexión con ${pool.name} perdida: ${e.message}")
            } catch (e: IllegalArgumentException) {
                if (!stopped) MinerLog.w(tag, "Conexión con ${pool.name} perdida: ${e.message}")
            } catch (e: Exception) {
                if (!stopped) MinerLog.e(tag, "Error inesperado en la conexión con el pool", e)
            } finally {
                closeSocket()
                failPending("conexión cerrada")
            }
            if (stopped) break

            val healthy = authorized && now() - started > 60_000
            failures = if (healthy) 0 else failures + 1
            val delay: Long
            if (reconnectTo != null) {
                delay = 1_000
            } else {
                if (failures >= 3 && pools.size > 1) {
                    poolIndex = (poolIndex + 1) % pools.size
                    failures = 0
                    if (primaryLeftAt == null) primaryLeftAt = now()
                    MinerLog.i(tag, "Cambiando al pool de respaldo: ${currentPool.name}")
                } else if (poolIndex != 0 && primaryLeftAt != null &&
                    now() - primaryLeftAt > timing.returnToPrimaryAfterMs
                ) {
                    poolIndex = 0
                    primaryLeftAt = null
                    MinerLog.i(tag, "Intentando volver al pool principal: ${currentPool.name}")
                }
                if (poolIndex == 0) primaryLeftAt = null
                val base = if (authError.isNotEmpty()) {
                    timing.authRetryMs
                } else {
                    min(timing.maxBackoffMs, 1000L shl min(failures, 6))
                }
                delay = (base * Random.nextDouble(0.75, 1.25)).toLong()
            }
            if (authError.isNotEmpty()) {
                // El estado de error queda visible mientras se espera para reintentar.
                stateDetail = "$authError. Nuevo intento en ${(delay + 500) / 1000} s."
            } else {
                setState(PoolState.RECONNECTING, "Reintentando en ${(delay + 500) / 1000} s")
            }
            synchronized(stopLock) { if (!stopped) stopLock.wait(delay) }
        }
        setState(PoolState.DISCONNECTED, "")
    }

    private fun runSession(pool: PoolEndpoint) {
        var (host, port, tls) = parsePoolUrl(pool.url)
        reconnectTo?.let {
            host = it.first; port = it.second
            reconnectTo = null
        }
        session += 1
        authorized = false
        extranonce1 = null
        connectedSince = null
        lastJobAt = null
        setState(PoolState.CONNECTING, "${pool.name} ($host:$port)")
        MinerLog.i(tag, "Conectando a ${pool.name} ($host:$port${if (tls) ", TLS" else ""})")

        val began = now()
        var sock = Socket()
        sock.connect(InetSocketAddress(host, port), timing.connectTimeoutMs)
        latencyMs = (now() - began).toDouble()
        sock.keepAlive = true
        sock.tcpNoDelay = true
        if (tls) {
            val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(sock, host, port, true) as SSLSocket
            ssl.startHandshake()
            sock = ssl
        }
        sock.soTimeout = 1000
        socket = sock
        output = sock.getOutputStream()
        val input: InputStream = sock.getInputStream()
        lastMessageAt = now()
        val handshakeDeadline = now() + timing.handshakeTimeoutMs
        if (stopped) return

        call("mining.subscribe", JSONArray().put(USER_AGENT))

        val chunk = ByteArray(65536)
        val buffer = java.io.ByteArrayOutputStream()
        while (!stopped) {
            val read = try {
                input.read(chunk)
            } catch (_: SocketTimeoutException) {
                0
            }
            if (read < 0) throw IOException("el pool cerró la conexión")
            if (read > 0) {
                var start = 0
                for (i in 0 until read) {
                    if (chunk[i] == '\n'.code.toByte()) {
                        buffer.write(chunk, start, i - start)
                        val line = buffer.toString("UTF-8").trim()
                        buffer.reset()
                        start = i + 1
                        if (line.isNotEmpty()) {
                            lastMessageAt = now()
                            handleLine(line)
                        }
                    }
                }
                buffer.write(chunk, start, read - start)
                if (buffer.size() > MAX_LINE) throw IOException("mensaje del pool demasiado grande")
            }
            val t = now()
            if (authFailed) throw AuthorizationException(stateDetail.ifEmpty { "usuario no autorizado" })
            if (reconnectTo != null) throw IOException("el pool pidió reconectar")
            if (!authorized && t > handshakeDeadline) throw IOException("el pool no respondió al saludo inicial")
            if (t - lastMessageAt > timing.inactivityTimeoutMs) {
                throw IOException("sin mensajes del pool durante ${timing.inactivityTimeoutMs / 60_000} minutos")
            }
            expirePending(t)
        }
    }

    // ------------------------------------------------------------------ mensajes

    private fun call(method: String, params: JSONArray, context: ShareContext? = null): Int? {
        val id = ids.getAndIncrement()
        val payload = JSONObject().put("id", id).put("method", method).put("params", params).toString() + "\n"
        pending[id] = Pending(method, now(), context)
        if (!send(payload)) {
            pending.remove(id)
            return null
        }
        return id
    }

    private fun send(payload: String): Boolean = synchronized(sendLock) {
        val out = output ?: return false
        try {
            out.write(payload.toByteArray(Charsets.UTF_8))
            out.flush()
            true
        } catch (e: IOException) {
            MinerLog.w(tag, "No se pudo enviar al pool: ${e.message}")
            false
        }
    }

    private fun handleLine(line: String) {
        val msg = try {
            JSONObject(line)
        } catch (_: Exception) {
            MinerLog.d(tag, "Línea no JSON del pool ignorada: ${line.take(200)}")
            return
        }
        val method = msg.optString("method", "")
        if (method.isNotEmpty()) {
            handleNotification(method, msg.optJSONArray("params") ?: JSONArray(), msg.opt("id"))
        } else if (!msg.isNull("id")) {
            handleResponse(msg)
        }
    }

    private fun handleResponse(msg: JSONObject) {
        val id = when (val raw = msg.opt("id")) {
            is Number -> raw.toInt()
            is String -> raw.toIntOrNull() ?: return
            else -> return
        }
        val request = pending.remove(id) ?: return
        val result = msg.opt("result")
        val error = msg.opt("error").takeUnless { it == JSONObject.NULL }
        when (request.method) {
            "mining.subscribe" -> {
                if (error != null || result !is JSONArray || result.length() < 3) {
                    throw IOException("suscripción rechazada: ${errorText(error).ifEmpty { result.toString() }}")
                }
                val en1 = result.get(1).toString()
                require(Hex.isHex(en1)) { "extranonce1 no válido" }
                extranonce1 = en1
                extranonce2Size = result.getInt(2)
                latencyMs = (now() - request.sentAt).toDouble()
                val pool = currentPool
                call("mining.authorize", JSONArray().put(pool.user).put(pool.password))
                suggestDifficulty?.invoke()?.takeIf { it > 0 && it.isFinite() }?.let {
                    call("mining.suggest_difficulty", JSONArray().put(roundDifficulty(it)))
                }
            }
            "mining.authorize" -> {
                if (result == true && error == null) {
                    authorized = true
                    connectedSince = System.currentTimeMillis()
                    setState(PoolState.CONNECTED, currentPool.name)
                    MinerLog.i(tag, "Conectado y autorizado en ${currentPool.name}")
                } else {
                    authFailed = true
                    stateDetail = errorText(error).ifEmpty { "usuario no autorizado" }
                }
            }
            "mining.submit" -> {
                val context = request.context ?: return
                context.latencyMs = (now() - request.sentAt).toDouble()
                safe { listener.onShareResult(context, result == true && error == null, errorText(error)) }
            }
            "mining.suggest_difficulty" -> if (error != null) {
                MinerLog.d(tag, "El pool ignoró la dificultad sugerida: ${errorText(error)}")
            }
        }
    }

    private fun handleNotification(method: String, params: JSONArray, id: Any?) {
        val hasId = id != null && id != JSONObject.NULL
        when (method) {
            "mining.notify" -> handleNotify(params)
            "mining.set_difficulty" -> {
                val value = params.optDouble(0, Double.NaN)
                if (value > 0 && value.isFinite()) {
                    if (value != difficulty) MinerLog.i(tag, "El pool fijó la dificultad de acciones en ${"%.6g".format(value)}")
                    difficulty = value
                } else {
                    MinerLog.w(tag, "Dificultad inválida del pool: $params")
                }
            }
            "mining.set_extranonce" -> {
                val en1 = params.opt(0)?.toString().orEmpty()
                val size = params.optInt(1, -1)
                if (Hex.isHex(en1) && size in 0..16) {
                    extranonce1 = en1
                    extranonce2Size = size
                } else {
                    MinerLog.w(tag, "set_extranonce inválido: $params")
                }
            }
            "client.reconnect" -> {
                val current = parsePoolUrl(currentPool.url)
                val host = params.optString(0, "").ifEmpty { current.host }
                val port = params.opt(1)?.toString()?.toIntOrNull()?.takeIf { it in 1..65535 } ?: current.port
                MinerLog.i(tag, "El pool pidió reconectar a $host:$port")
                reconnectTo = host to port
            }
            "client.show_message" -> MinerLog.i(tag, "Mensaje del pool: ${params.optString(0, "")}")
            "client.get_version" -> if (hasId) {
                send(JSONObject().put("id", id).put("result", USER_AGENT).put("error", JSONObject.NULL).toString() + "\n")
            }
            else -> if (hasId) {
                val err = JSONArray().put(20).put("método no soportado").put(JSONObject.NULL)
                send(JSONObject().put("id", id).put("result", JSONObject.NULL).put("error", err).toString() + "\n")
            }
        }
    }

    private fun handleNotify(params: JSONArray) {
        val en1 = extranonce1
        if (en1 == null) {
            MinerLog.d(tag, "Trabajo recibido antes de la suscripción; se ignora")
            return
        }
        val job = try {
            val branchJson = params.getJSONArray(4)
            StratumJob(
                poolJobId = params.get(0).toString(),
                prevhash = params.getString(1),
                coinb1 = params.getString(2),
                coinb2 = params.getString(3),
                merkleBranch = List(branchJson.length()) { branchJson.getString(it) },
                version = params.getString(5),
                nbits = params.getString(6),
                ntime = params.getString(7),
                clean = params.optBoolean(8, false),
                extranonce1 = en1,
                extranonce2Size = extranonce2Size,
                difficulty = difficulty,
                session = session,
                poolName = currentPool.name,
            ).also { it.validate() }
        } catch (e: Exception) {
            MinerLog.w(tag, "Trabajo malformado del pool ignorado: ${e.message}")
            return
        }
        lastJobAt = System.currentTimeMillis()
        safe { listener.onJob(job) }
    }

    // ------------------------------------------------------------------ utilidades

    private fun expirePending(t: Long) {
        for ((id, request) in pending) {
            if (t - request.sentAt > timing.submitTimeoutMs && pending.remove(id) != null) {
                request.context?.let { safe { listener.onShareResult(it, false, "sin respuesta del pool") } }
            }
        }
    }

    private fun failPending(reason: String) {
        for (id in pending.keys.toList()) {
            val request = pending.remove(id) ?: continue
            request.context?.let { safe { listener.onShareResult(it, false, reason) } }
        }
    }

    private fun closeSocket() {
        val sock: Socket?
        synchronized(sendLock) {
            sock = socket
            socket = null
            output = null
        }
        try {
            sock?.close()
        } catch (_: IOException) {
        }
    }

    private fun setState(newState: PoolState, detail: String) {
        state = newState
        stateDetail = detail
        safe { listener.onState(newState, detail) }
    }

    private inline fun safe(block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            MinerLog.e(tag, "Error procesando un evento del pool", e)
        }
    }

    private fun now() = System.nanoTime() / 1_000_000

    companion object {
        private const val MAX_LINE = 1 shl 20

        fun errorText(error: Any?): String = when (error) {
            null, JSONObject.NULL -> ""
            is JSONArray -> if (error.length() >= 2) error.opt(1).toString() else error.toString()
            is JSONObject -> error.optString("message", error.toString())
            else -> error.toString()
        }

        private fun roundDifficulty(value: Double): Double =
            java.math.BigDecimal(value).round(java.math.MathContext(8)).toDouble()
    }
}
