package com.minerobtc.android.core

/**
 * SHA-256 especializado para minar: calcula el doble SHA-256 de un encabezado de
 * bloque de 80 bytes variando solo el nonce.
 *
 * Optimizaciones (todas verificadas contra java.security.MessageDigest en las pruebas):
 *  - "Midstate": el primer bloque de 64 bytes del encabezado no cambia con el nonce,
 *    así que su compresión se calcula una sola vez.
 *  - Los relleno (padding) de ambos hashes son constantes y se precargan.
 *  - Sin asignación de memoria en el bucle caliente: todo usa arreglos reutilizados.
 */
object Sha256 {
    val K = intArrayOf(
        0x428a2f98, 0x71374491, -0x4a3f0431, -0x164a245b, 0x3956c25b, 0x59f111f1, -0x6dc07d5c, -0x54e3a12b,
        -0x27f85568, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, -0x7f214e02, -0x6423f959, -0x3e640e8c,
        -0x1b64963f, -0x1041b87a, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
        -0x67c1aeae, -0x57ce3993, -0x4ffcd838, -0x40a68039, -0x391ff40d, -0x2a586eb9, 0x06ca6351, 0x14292967,
        0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, -0x7e3d36d2, -0x6d8dd37b,
        -0x5d40175f, -0x57e599b5, -0x3db47490, -0x3893ae5d, -0x2e6d17e7, -0x2966f9dc, -0xbf1ca7b, 0x106aa070,
        0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
        0x748f82ee, 0x78a5636f, -0x7b3787ec, -0x7338fdf8, -0x6f410006, -0x5baf9315, -0x41065c09, -0x398e870e,
    )

    val INITIAL = intArrayOf(
        0x6a09e667, -0x4498517b, 0x3c6ef372, -0x5ab00ac6, 0x510e527f, -0x64fa9774, 0x1f83d9ab, 0x5be0cd19,
    )

    /**
     * Comprime un bloque. [w] trae las 16 palabras del bloque en w[0..15] y se usa
     * como espacio de trabajo (tamaño 64). [state] se actualiza en el lugar.
     */
    fun compress(state: IntArray, w: IntArray) {
        for (t in 16 until 64) {
            val x = w[t - 15]
            val y = w[t - 2]
            val s0 = Integer.rotateRight(x, 7) xor Integer.rotateRight(x, 18) xor (x ushr 3)
            val s1 = Integer.rotateRight(y, 17) xor Integer.rotateRight(y, 19) xor (y ushr 10)
            w[t] = w[t - 16] + s0 + w[t - 7] + s1
        }
        var a = state[0]; var b = state[1]; var c = state[2]; var d = state[3]
        var e = state[4]; var f = state[5]; var g = state[6]; var h = state[7]
        for (t in 0 until 64) {
            val s1 = Integer.rotateRight(e, 6) xor Integer.rotateRight(e, 11) xor Integer.rotateRight(e, 25)
            val ch = (e and f) xor (e.inv() and g)
            val t1 = h + s1 + ch + K[t] + w[t]
            val s0 = Integer.rotateRight(a, 2) xor Integer.rotateRight(a, 13) xor Integer.rotateRight(a, 22)
            val maj = (a and b) xor (a and c) xor (b and c)
            val t2 = s0 + maj
            h = g; g = f; f = e; e = d + t1; d = c; c = b; b = a; a = t1 + t2
        }
        state[0] += a; state[1] += b; state[2] += c; state[3] += d
        state[4] += e; state[5] += f; state[6] += g; state[7] += h
    }

    fun readIntBE(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xff) shl 24) or ((data[offset + 1].toInt() and 0xff) shl 16) or
            ((data[offset + 2].toInt() and 0xff) shl 8) or (data[offset + 3].toInt() and 0xff)

    /** Convierte las 8 palabras de estado en los 32 bytes del digest. */
    fun stateToBytes(state: IntArray): ByteArray {
        val out = ByteArray(32)
        for (i in 0 until 8) {
            val v = state[i]
            out[i * 4] = (v ushr 24).toByte()
            out[i * 4 + 1] = (v ushr 16).toByte()
            out[i * 4 + 2] = (v ushr 8).toByte()
            out[i * 4 + 3] = v.toByte()
        }
        return out
    }
}

/**
 * Calcula doble SHA-256 de un encabezado de 80 bytes para muchos nonces.
 * No es seguro para usar desde varios hilos: cada trabajador tiene el suyo.
 */
class HeaderHasher(prefix76: ByteArray) {
    private val midstate = IntArray(8)
    private val tail0: Int
    private val tail1: Int
    private val tail2: Int
    private val w = IntArray(64)
    private val state = IntArray(8)
    private val w2 = IntArray(64)

    /** Palabras del resultado final (digest en big-endian por palabra). */
    val out = IntArray(8)

    init {
        require(prefix76.size == 76) { "el encabezado sin nonce debe tener 76 bytes" }
        System.arraycopy(Sha256.INITIAL, 0, midstate, 0, 8)
        for (i in 0 until 16) w[i] = Sha256.readIntBE(prefix76, i * 4)
        Sha256.compress(midstate, w)
        tail0 = Sha256.readIntBE(prefix76, 64)
        tail1 = Sha256.readIntBE(prefix76, 68)
        tail2 = Sha256.readIntBE(prefix76, 72)
    }

    /**
     * Calcula el hash para [nonce] y deja el resultado en [out].
     * Devuelve las 32 bits más significativas del hash interpretado como número
     * little-endian (lo que se compara contra el objetivo), sin signo, en un Long.
     */
    fun hash(nonce: Int): Long {
        // Segundo bloque del encabezado: 12 bytes fijos + nonce + relleno de 80 bytes.
        w[0] = tail0; w[1] = tail1; w[2] = tail2
        w[3] = Integer.reverseBytes(nonce)
        w[4] = Int.MIN_VALUE // 0x80000000
        for (i in 5 until 15) w[i] = 0
        w[15] = 640
        System.arraycopy(midstate, 0, state, 0, 8)
        Sha256.compress(state, w)

        // Segundo SHA-256 sobre los 32 bytes resultantes.
        System.arraycopy(state, 0, w2, 0, 8)
        w2[8] = Int.MIN_VALUE
        for (i in 9 until 15) w2[i] = 0
        w2[15] = 256
        System.arraycopy(Sha256.INITIAL, 0, out, 0, 8)
        Sha256.compress(out, w2)
        return Integer.reverseBytes(out[7]).toLong() and 0xffffffffL
    }

    /** Digest crudo (32 bytes) del último hash calculado. */
    fun digest(): ByteArray = Sha256.stateToBytes(out)
}
