package com.minerobtc.android.core

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.security.MessageDigest

/**
 * Funciones del protocolo Bitcoin: hashes, objetivos (targets) y dificultad.
 *
 * Convenciones de orden de bytes (la parte más delicada de un minero):
 *  - El encabezado de bloque (80 bytes) se serializa en little-endian.
 *  - El doble SHA-256 del encabezado, leído como número little-endian, debe ser
 *    menor o igual que el objetivo para que el trabajo sea válido.
 *  - El hash "para mostrar" (el de los exploradores de bloques) es el digest invertido.
 */
object Bitcoin {
    /** Objetivo de dificultad 1 en los pools (el "pdiff 1" de Stratum). */
    val DIFF1_TARGET: BigInteger = BigInteger("00000000FFFF0000000000000000000000000000000000000000000000000000", 16)
    val MAX_TARGET: BigInteger = BigInteger.ONE.shiftLeft(256).subtract(BigInteger.ONE)
    const val NONCE_SPACE: Double = 4294967296.0
    const val SATOSHIS_PER_BTC = 100_000_000L
    const val HALVING_INTERVAL = 210_000

    private val DIFF1_DECIMAL = BigDecimal(DIFF1_TARGET)

    fun sha256(data: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(data)

    /** Doble SHA-256, la función de prueba de trabajo de Bitcoin. */
    fun dsha256(data: ByteArray): ByteArray = sha256(sha256(data))

    fun merkleRootFromBranch(coinbase: ByteArray, branch: List<String>): ByteArray {
        var root = dsha256(coinbase)
        for (node in branch) root = dsha256(root + Hex.decode(node))
        return root
    }

    /** Convierte el campo compacto "nbits" del encabezado al objetivo completo. */
    fun nbitsToTarget(nbits: Long): BigInteger {
        val exponent = ((nbits ushr 24) and 0xff).toInt()
        val mantissa = BigInteger.valueOf(nbits and 0x007fffff)
        if (nbits and 0x00800000L != 0L) return BigInteger.ZERO // objetivo negativo: inválido
        return if (exponent <= 3) mantissa.shiftRight(8 * (3 - exponent)) else mantissa.shiftLeft(8 * (exponent - 3))
    }

    /** Objetivo correspondiente a una dificultad de pool (acepta decimales). */
    fun difficultyToTarget(difficulty: Double): BigInteger {
        require(difficulty > 0 && difficulty.isFinite()) { "la dificultad debe ser positiva" }
        val target = DIFF1_DECIMAL.divide(BigDecimal(difficulty.toString()), 0, RoundingMode.DOWN).toBigInteger()
        return target.min(MAX_TARGET)
    }

    fun targetToDifficulty(target: BigInteger): Double =
        if (target.signum() <= 0) Double.POSITIVE_INFINITY
        else DIFF1_DECIMAL.divide(BigDecimal(target), java.math.MathContext.DECIMAL64).toDouble()

    /** Número (little-endian) que representa un digest crudo. */
    fun digestValue(digest: ByteArray): BigInteger = BigInteger(1, digest.reversedArray())

    /** Dificultad que "alcanza" un hash (digest crudo, little-endian). */
    fun hashToDifficulty(digest: ByteArray): Double = targetToDifficulty(digestValue(digest))

    fun networkDifficultyFromNbits(nbitsHex: String): Double =
        targetToDifficulty(nbitsToTarget(nbitsHex.toLong(16)))

    /** Recompensa base de un bloque (sin comisiones) a una altura dada. */
    fun blockSubsidyBtc(height: Int): Double {
        val halvings = height / HALVING_INTERVAL
        if (halvings >= 64) return 0.0
        return ((50L * SATOSHIS_PER_BTC) shr halvings).toDouble() / SATOSHIS_PER_BTC
    }

    /** Hash en el formato que usan los exploradores de bloques. */
    fun displayHash(digest: ByteArray): String = Hex.encode(digest.reversedArray())
}

object Hex {
    private val DIGITS = "0123456789abcdef".toCharArray()

    fun encode(data: ByteArray): String {
        val out = CharArray(data.size * 2)
        for (i in data.indices) {
            val v = data[i].toInt() and 0xff
            out[i * 2] = DIGITS[v ushr 4]
            out[i * 2 + 1] = DIGITS[v and 0x0f]
        }
        return String(out)
    }

    fun decode(text: String): ByteArray {
        require(text.length % 2 == 0) { "hexadecimal de longitud impar" }
        val out = ByteArray(text.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(text[i * 2], 16)
            val lo = Character.digit(text[i * 2 + 1], 16)
            require(hi >= 0 && lo >= 0) { "carácter hexadecimal no válido" }
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    fun isHex(text: String): Boolean = text.length % 2 == 0 && text.all { Character.digit(it, 16) >= 0 }

    /** Invierte el orden de bytes dentro de cada palabra de 4 bytes. */
    fun swapWords(data: ByteArray): ByteArray {
        require(data.size % 4 == 0) { "la longitud debe ser múltiplo de 4" }
        val out = ByteArray(data.size)
        for (i in data.indices step 4) {
            out[i] = data[i + 3]; out[i + 1] = data[i + 2]; out[i + 2] = data[i + 1]; out[i + 3] = data[i]
        }
        return out
    }
}
