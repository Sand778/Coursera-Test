package com.minerobtc.android.core

import java.math.BigInteger

/**
 * Un trabajo de minería tal como lo envía el pool (mining.notify), más los datos
 * de la sesión necesarios para armar el encabezado de bloque.
 */
data class StratumJob(
    val poolJobId: String,
    val prevhash: String,
    val coinb1: String,
    val coinb2: String,
    val merkleBranch: List<String>,
    val version: String,
    val nbits: String,
    val ntime: String,
    val clean: Boolean,
    val extranonce1: String,
    val extranonce2Size: Int,
    val difficulty: Double,
    val session: Int,
    val poolName: String,
    val receivedAt: Long = System.currentTimeMillis(),
) {
    /** Lanza IllegalArgumentException si el pool mandó un trabajo malformado. */
    fun validate() {
        fun hexOf(name: String, value: String, length: Int? = null) {
            require(length == null || value.length == length) { "campo $name con longitud incorrecta" }
            require(Hex.isHex(value)) { "campo $name no es hexadecimal" }
        }
        hexOf("prevhash", prevhash, 64)
        hexOf("version", version, 8)
        hexOf("nbits", nbits, 8)
        hexOf("ntime", ntime, 8)
        hexOf("coinb1", coinb1)
        hexOf("coinb2", coinb2)
        hexOf("extranonce1", extranonce1)
        require(extranonce2Size in 0..16) { "tamaño de extranonce2 no válido" }
        require(difficulty > 0 && difficulty.isFinite()) { "dificultad no válida" }
        for (node in merkleBranch) hexOf("merkle_branch", node, 64)
    }
}

/** Trabajo ya preparado por el motor: objetivos calculados y número de secuencia. */
class PreparedJob(val job: StratumJob, val seq: Long) {
    val shareTarget: BigInteger = Bitcoin.difficultyToTarget(job.difficulty)
    val networkTarget: BigInteger = Bitcoin.nbitsToTarget(job.nbits.toLong(16))

    /** 32 bits más altos del objetivo de acción: filtro rápido en el bucle caliente. */
    val shareTargetTop: Long = shareTarget.shiftRight(224).toLong()
}

object Work {
    /** Extranonce2 de [size] bytes; el contador da la vuelta si se desborda. */
    fun extranonce2Bytes(counter: Long, size: Int): ByteArray {
        if (size <= 0) return ByteArray(0)
        val out = ByteArray(size)
        var value = counter
        for (i in size - 1 downTo 0) {
            out[i] = value.toByte()
            value = value ushr 8
        }
        return out
    }

    fun buildCoinbase(job: StratumJob, extranonce2: ByteArray): ByteArray =
        Hex.decode(job.coinb1) + Hex.decode(job.extranonce1) + extranonce2 + Hex.decode(job.coinb2)

    /** Primeros 76 bytes del encabezado (todo menos el nonce). */
    fun buildHeaderPrefix(job: StratumJob, extranonce2: ByteArray): ByteArray {
        val root = Bitcoin.merkleRootFromBranch(buildCoinbase(job, extranonce2), job.merkleBranch)
        val header = Hex.decode(job.version).reversedArray() +
            Hex.swapWords(Hex.decode(job.prevhash)) +
            root +
            Hex.decode(job.ntime).reversedArray() +
            Hex.decode(job.nbits).reversedArray()
        check(header.size == 76) { "encabezado de longitud incorrecta" }
        return header
    }

    fun headerWithNonce(prefix: ByteArray, nonce: Int): ByteArray {
        val out = prefix.copyOf(80)
        out[76] = nonce.toByte()
        out[77] = (nonce ushr 8).toByte()
        out[78] = (nonce ushr 16).toByte()
        out[79] = (nonce ushr 24).toByte()
        return out
    }

    /** Formato del nonce en mining.submit (hex big-endian de 8 caracteres). */
    fun nonceToHex(nonce: Int): String = String.format("%08x", nonce.toLong() and 0xffffffffL)

    /** Altura del bloque codificada en la coinbase (BIP-34), si existe y es razonable. */
    fun coinbaseHeight(coinb1Hex: String): Int? = try {
        val data = Hex.decode(coinb1Hex)
        val scriptLenPos = 4 + 1 + 32 + 4
        val push = data[scriptLenPos + 1].toInt() and 0xff
        if (push !in 1..4) {
            null
        } else {
            val start = scriptLenPos + 2
            var height = 0L
            for (i in push - 1 downTo 0) height = (height shl 8) or (data[start + i].toLong() and 0xff)
            // Bloques anteriores a BIP-34 (o pools raros) no codifican la altura: se ignora.
            if (height in 1 until 20_000_000) height.toInt() else null
        }
    } catch (_: RuntimeException) {
        null
    }
}
