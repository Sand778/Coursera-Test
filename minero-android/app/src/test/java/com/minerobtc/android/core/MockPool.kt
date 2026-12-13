package com.minerobtc.android.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.math.BigInteger
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections

/** Transacción coinbase real del bloque génesis. */
const val GENESIS_COINBASE =
    "01000000010000000000000000000000000000000000000000000000000000000000000000ffffffff4d04ffff001d" +
        "0104455468652054696d65732030332f4a616e2f32303039204368616e63656c6c6f72206f6e206272696e6b206f" +
        "66207365636f6e64206261696c6f757420666f722062616e6b73ffffffff0100f2052a01000000434104678afdb0" +
        "fe5548271967f1a67130b7105cd6a828e03909a67962e0ea1f61deb649f6bc3f4cef38c4f35504e51ec112de5c38" +
        "4df7ba0b8d578a4c702b6bf11d5fac00000000"

const val TEST_ADDRESS = "bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq"

data class MockJob(
    val id: String,
    val prevhash: String = "00000000".repeat(7) + "0000abcd",
    val coinb1: String = GENESIS_COINBASE.substring(0, 120),
    val coinb2: String = GENESIS_COINBASE.substring(136),
    val branch: List<String> = listOf("aa".repeat(32), "5b".repeat(32)),
    val version: String = "20000000",
    val nbits: String = "1d00ffff",
    val ntime: String = "495fab29",
)

/**
 * Pool Stratum simulado que valida cada acción de forma independiente, con el
 * método de cgminer (concatenar en hex e invertir cada palabra de 4 bytes), que
 * es distinto del que usa el minero: si ambos coinciden, el orden de bytes es correcto.
 */
class MockPool(
    @Volatile var difficulty: Double = 0.0005,
    private val authorize: Boolean = true,
    private val nbits: String = "1d00ffff",
) : Thread("pool-simulado") {
    private val server = ServerSocket(0, 5, InetAddress.getLoopbackAddress())
    private val lock = Any()
    private var conn: Socket? = null
    private val jobs = Collections.synchronizedMap(HashMap<String, MockJob>())
    private val seen = Collections.synchronizedSet(HashSet<String>())
    @Volatile private var stopped = false

    @Volatile var accepted = 0
    @Volatile var rejected = 0
    @Volatile var blocks = 0
    @Volatile var connections = 0
    @Volatile var suggested: Double? = null
    val rejectReasons: MutableList<String> = Collections.synchronizedList(ArrayList())
    val authorizedUsers: MutableList<String> = Collections.synchronizedList(ArrayList())
    val submittedJobs: MutableList<String> = Collections.synchronizedList(ArrayList())

    init {
        isDaemon = true
    }

    val url: String get() = "stratum+tcp://127.0.0.1:${server.localPort}"

    fun shutdown() {
        stopped = true
        dropConnection()
        server.close()
    }

    fun dropConnection() {
        val c = synchronized(lock) { conn.also { conn = null } }
        try {
            c?.close()
        } catch (_: IOException) {
        }
    }

    fun send(payload: JSONObject) {
        val c = synchronized(lock) { conn } ?: return
        try {
            synchronized(c) {
                c.getOutputStream().write((payload.toString() + "\n").toByteArray())
                c.getOutputStream().flush()
            }
        } catch (_: IOException) {
        }
    }

    fun notify(job: MockJob, clean: Boolean = true) {
        jobs[job.id] = job
        send(
            JSONObject().put("id", JSONObject.NULL).put("method", "mining.notify").put(
                "params",
                JSONArray().put(job.id).put(job.prevhash).put(job.coinb1).put(job.coinb2).put(JSONArray(job.branch))
                    .put(job.version).put(job.nbits).put(job.ntime).put(clean),
            ),
        )
    }

    override fun run() {
        while (!stopped) {
            val socket = try {
                server.accept()
            } catch (_: IOException) {
                return
            }
            synchronized(lock) { conn = socket }
            connections++
            try {
                socket.getInputStream().bufferedReader().forEachLine { line ->
                    if (line.isNotBlank()) onMessage(JSONObject(line))
                }
            } catch (_: IOException) {
            }
        }
    }

    private fun onMessage(msg: JSONObject) {
        val id = msg.opt("id")
        val params = msg.optJSONArray("params") ?: JSONArray()
        when (msg.optString("method")) {
            "mining.subscribe" -> send(
                JSONObject().put("id", id).put("error", JSONObject.NULL).put(
                    "result",
                    JSONArray().put(JSONArray().put(JSONArray().put("mining.notify").put("s1"))).put(EXTRANONCE1).put(4),
                ),
            )
            "mining.authorize" -> {
                authorizedUsers += params.getString(0)
                if (!authorize) {
                    send(JSONObject().put("id", id).put("result", false).put("error", JSONArray().put(24).put("Unauthorized worker").put(JSONObject.NULL)))
                    return
                }
                send(JSONObject().put("id", id).put("result", true).put("error", JSONObject.NULL))
                send(JSONObject().put("id", JSONObject.NULL).put("method", "mining.set_difficulty").put("params", JSONArray().put(difficulty)))
                notify(MockJob("job$connections", nbits = nbits), clean = true)
            }
            "mining.suggest_difficulty" -> {
                suggested = params.getDouble(0)
                send(JSONObject().put("id", id).put("result", true).put("error", JSONObject.NULL))
            }
            "mining.submit" -> submit(id, params)
        }
    }

    private fun submit(id: Any?, params: JSONArray) {
        val jobId = params.getString(1)
        val en2 = params.getString(2)
        val ntime = params.getString(3)
        val nonce = params.getString(4)
        val job = jobs[jobId]
        var reason: String? = null
        if (job == null) {
            reason = "Job not found"
        } else if (en2.length != 8 || nonce.length != 8) {
            reason = "Bad size"
        } else if (!seen.add("$jobId/$en2/$nonce")) {
            reason = "Duplicate share"
        } else {
            val value = Bitcoin.digestValue(cgminerStyleHash(job, en2, ntime, nonce))
            val target = BigInteger(Bitcoin.DIFF1_TARGET.toString()).toBigDecimal()
                .divide(java.math.BigDecimal(difficulty.toString()), 0, java.math.RoundingMode.DOWN).toBigInteger()
            if (value > target) {
                reason = "Low difficulty share"
            } else if (value <= Bitcoin.nbitsToTarget(job.nbits.toLong(16))) {
                blocks++
            }
        }
        if (reason != null) {
            rejected++
            rejectReasons += reason
            send(JSONObject().put("id", id).put("result", JSONObject.NULL).put("error", JSONArray().put(23).put(reason).put(JSONObject.NULL)))
        } else {
            accepted++
            submittedJobs += jobId
            send(JSONObject().put("id", id).put("result", true).put("error", JSONObject.NULL))
        }
    }

    companion object {
        const val EXTRANONCE1 = "f000000d"

        fun cgminerStyleHash(job: MockJob, en2: String, ntime: String, nonce: String): ByteArray {
            var root = Bitcoin.dsha256(Hex.decode(job.coinb1 + EXTRANONCE1 + en2 + job.coinb2))
            for (node in job.branch) root = Bitcoin.dsha256(root + Hex.decode(node))
            val headerHex = job.version + job.prevhash + Hex.encode(Hex.swapWords(root)) + ntime + job.nbits + nonce
            return Bitcoin.dsha256(Hex.swapWords(Hex.decode(headerHex)))
        }
    }
}

fun waitUntil(timeoutMs: Long = 20_000, condition: () -> Boolean): Boolean {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
        if (condition()) return true
        Thread.sleep(50)
    }
    return condition()
}
