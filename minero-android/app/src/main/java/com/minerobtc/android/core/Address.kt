package com.minerobtc.android.core

import java.math.BigInteger

/** Resultado de validar una dirección, con un mensaje listo para mostrar. */
data class AddressCheck(val valid: Boolean, val message: String, val type: String = "", val network: String = "")

/**
 * Validación de direcciones de Bitcoin (Legacy, P2SH, SegWit y Taproot).
 *
 * Implementa Base58Check y Bech32/Bech32m (BIP-173 y BIP-350) para detectar
 * errores de copiado. Una dirección con un solo carácter equivocado haría que
 * cualquier recompensa se perdiera para siempre.
 */
object Address {
    private const val B58_ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
    private const val BECH32_CHARSET = "qpzry9x8gf2tvdw0s3jn54khce6mua7l"
    private const val BECH32M_CONST = 0x2bc830a3
    private val FIFTY_EIGHT = BigInteger.valueOf(58)

    private val BASE58_VERSIONS = mapOf(
        0x00 to ("mainnet" to "Legacy (P2PKH)"),
        0x05 to ("mainnet" to "Script (P2SH)"),
        0x6f to ("testnet" to "Legacy (P2PKH)"),
        0xc4 to ("testnet" to "Script (P2SH)"),
    )
    private val SEGWIT_HRPS = mapOf("bc" to "mainnet", "tb" to "testnet", "bcrt" to "regtest")

    private class AddressException(message: String) : Exception(message)

    fun validate(text: String?): AddressCheck {
        val address = text.orEmpty().trim()
        if (address.isEmpty()) return AddressCheck(false, "Escribe o pega tu dirección de Bitcoin.")
        if (address.length !in 14..90) {
            return AddressCheck(false, "La longitud no corresponde a una dirección de Bitcoin.")
        }
        val lowered = address.lowercase()
        val prefix = if ('1' in lowered) lowered.substringBefore('1') else ""
        val network: String
        val type: String
        if (prefix in SEGWIT_HRPS) {
            try {
                val (hrp, data, encoding) = bech32Decode(address)
                if (data.isEmpty()) throw AddressException("la dirección está vacía")
                val version = data[0]
                val program = convertBits(data.subList(1, data.size), 5, 8, false)
                if (program == null || program.size !in 2..40 || version > 16) {
                    throw AddressException("el contenido de la dirección no es válido")
                }
                if (version == 0 && program.size != 20 && program.size != 32) {
                    throw AddressException("longitud de programa SegWit incorrecta")
                }
                if ((version == 0) != (encoding == "bech32")) {
                    throw AddressException("codificación incorrecta para esta versión de SegWit")
                }
                network = SEGWIT_HRPS.getValue(hrp)
                type = segwitType(version, program.size)
            } catch (e: AddressException) {
                return AddressCheck(false, "Dirección no válida: ${e.message}.")
            }
        } else {
            val payload = try {
                base58DecodeCheck(address)
            } catch (e: AddressException) {
                return AddressCheck(false, "Dirección no válida: ${e.message}.")
            }
            val info = BASE58_VERSIONS[payload[0].toInt() and 0xff]
            if (payload.size != 21 || info == null) {
                return AddressCheck(false, "Dirección no válida: no es una dirección de Bitcoin.")
            }
            network = info.first
            type = info.second
        }
        if (network != "mainnet") {
            return AddressCheck(
                false,
                "Es una dirección de $network (red de pruebas). Usa una dirección de la red principal " +
                    "que empiece por 1, 3 o bc1.",
                type, network,
            )
        }
        return AddressCheck(true, "Dirección válida · $type", type, network)
    }

    /** Normaliza la dirección para guardarla (bech32 siempre en minúsculas). */
    fun normalize(text: String): String {
        val trimmed = text.trim()
        return if (trimmed.lowercase().startsWith("bc1")) trimmed.lowercase() else trimmed
    }

    private fun base58DecodeCheck(text: String): ByteArray {
        var number = BigInteger.ZERO
        for (char in text) {
            val index = B58_ALPHABET.indexOf(char)
            if (index < 0) throw AddressException("el carácter «$char» no es válido en una dirección")
            number = number.multiply(FIFTY_EIGHT).add(BigInteger.valueOf(index.toLong()))
        }
        var body = number.toByteArray()
        if (body.isNotEmpty() && body[0].toInt() == 0) body = body.copyOfRange(1, body.size)
        if (number.signum() == 0) body = ByteArray(0)
        val leadingZeros = text.takeWhile { it == '1' }.length
        val raw = ByteArray(leadingZeros) + body
        if (raw.size < 5) throw AddressException("la dirección es demasiado corta")
        val payload = raw.copyOfRange(0, raw.size - 4)
        val checksum = raw.copyOfRange(raw.size - 4, raw.size)
        if (!Bitcoin.dsha256(payload).copyOf(4).contentEquals(checksum)) {
            throw AddressException("la suma de verificación no coincide (¿un carácter mal copiado?)")
        }
        return payload
    }

    private fun bech32Polymod(values: List<Int>): Int {
        val generator = intArrayOf(0x3b6a57b2, 0x26508e6d, 0x1ea119fa, 0x3d4233dd, 0x2a1462b3)
        var chk = 1
        for (value in values) {
            val top = chk ushr 25
            chk = ((chk and 0x1ffffff) shl 5) xor value
            for (i in 0 until 5) if ((top ushr i) and 1 == 1) chk = chk xor generator[i]
        }
        return chk
    }

    private fun hrpExpand(hrp: String): List<Int> =
        hrp.map { it.code ushr 5 } + listOf(0) + hrp.map { it.code and 31 }

    private fun bech32Decode(input: String): Triple<String, List<Int>, String> {
        if (input.any { it.code < 33 || it.code > 126 }) throw AddressException("contiene caracteres no válidos")
        if (input.lowercase() != input && input.uppercase() != input) {
            throw AddressException("mezcla mayúsculas y minúsculas")
        }
        val text = input.lowercase()
        val pos = text.lastIndexOf('1')
        if (pos < 1 || pos + 7 > text.length || text.length > 90) throw AddressException("formato bech32 incorrecto")
        if (text.substring(pos + 1).any { it !in BECH32_CHARSET }) {
            throw AddressException("contiene caracteres que no existen en bech32 (b, i, o o 1)")
        }
        val hrp = text.substring(0, pos)
        val data = text.substring(pos + 1).map { BECH32_CHARSET.indexOf(it) }
        val encoding = when (bech32Polymod(hrpExpand(hrp) + data)) {
            1 -> "bech32"
            BECH32M_CONST -> "bech32m"
            else -> throw AddressException("la suma de verificación no coincide (¿un carácter mal copiado?)")
        }
        return Triple(hrp, data.subList(0, data.size - 6), encoding)
    }

    private fun convertBits(data: List<Int>, fromBits: Int, toBits: Int, pad: Boolean): List<Int>? {
        var acc = 0
        var bits = 0
        val out = ArrayList<Int>()
        val maxv = (1 shl toBits) - 1
        val maxAcc = (1 shl (fromBits + toBits - 1)) - 1
        for (value in data) {
            if (value < 0 || (value ushr fromBits) != 0) return null
            acc = ((acc shl fromBits) or value) and maxAcc
            bits += fromBits
            while (bits >= toBits) {
                bits -= toBits
                out.add((acc ushr bits) and maxv)
            }
        }
        if (pad) {
            if (bits > 0) out.add((acc shl (toBits - bits)) and maxv)
        } else if (bits >= fromBits || ((acc shl (toBits - bits)) and maxv) != 0) {
            return null
        }
        return out
    }

    private fun segwitType(version: Int, programLength: Int): String = when {
        version == 0 && programLength == 20 -> "SegWit nativa (P2WPKH)"
        version == 0 && programLength == 32 -> "SegWit nativa (P2WSH)"
        version == 1 && programLength == 32 -> "Taproot (P2TR)"
        else -> "SegWit versión $version"
    }
}
