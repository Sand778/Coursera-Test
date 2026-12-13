package com.minerobtc.android.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random

class HashingTest {
    private val genesisHash = "000000000019d6689c085ae165831e934ff763ae46a2a6c172b3f1b60a8ce26f"
    private val genesisMerkle = "4a5e1e4baab89f3a32518a88c31bc87f618f76673e2cc77ab2127b7afdeda33b"

    private fun genesisHeader(): ByteArray = ByteBuffer.allocate(80).order(ByteOrder.LITTLE_ENDIAN).apply {
        putInt(1)
        put(ByteArray(32))
        put(Hex.decode(genesisMerkle).reversedArray())
        putInt(1231006505)
        putInt(0x1d00ffff)
        putInt(2083236893)
    }.array()

    @Test
    fun genesisHeaderHash() {
        assertEquals(genesisHash, Bitcoin.displayHash(Bitcoin.dsha256(genesisHeader())))
    }

    @Test
    fun optimizedHasherMatchesMessageDigest() {
        val random = Random(42)
        repeat(50) {
            val prefix = random.nextBytes(76)
            val hasher = HeaderHasher(prefix)
            repeat(20) {
                val nonce = random.nextInt()
                val top = hasher.hash(nonce)
                val expected = Bitcoin.dsha256(Work.headerWithNonce(prefix, nonce))
                assertArrayEquals(expected, hasher.digest())
                // Los 32 bits altos del número little-endian son los últimos 4 bytes invertidos.
                assertEquals(Bitcoin.digestValue(expected).shiftRight(224).toLong(), top)
            }
        }
    }

    @Test
    fun optimizedHasherFindsGenesisNonce() {
        val header = genesisHeader()
        val hasher = HeaderHasher(header.copyOf(76))
        val top = hasher.hash(2083236893)
        assertEquals(genesisHash, Bitcoin.displayHash(hasher.digest()))
        assertEquals(0L, top)
    }

    @Test
    fun genesisCoinbaseTxid() {
        assertEquals(genesisMerkle, Bitcoin.displayHash(Bitcoin.dsha256(Hex.decode(GENESIS_COINBASE))))
    }

    @Test
    fun stratumJobRebuildsGenesis() {
        val split = 120
        val job = StratumJob(
            poolJobId = "1",
            prevhash = Hex.encode(Hex.swapWords(ByteArray(32))),
            coinb1 = GENESIS_COINBASE.substring(0, split),
            coinb2 = GENESIS_COINBASE.substring(split + 16),
            merkleBranch = emptyList(),
            version = "00000001",
            nbits = "1d00ffff",
            ntime = "495fab29",
            clean = true,
            extranonce1 = GENESIS_COINBASE.substring(split, split + 8),
            extranonce2Size = 4,
            difficulty = 1.0,
            session = 1,
            poolName = "prueba",
        )
        job.validate()
        val en2 = Hex.decode(GENESIS_COINBASE.substring(split + 8, split + 16))
        val prefix = Work.buildHeaderPrefix(job, en2)
        val header = Work.headerWithNonce(prefix, 2083236893)
        assertEquals(80, header.size)
        assertEquals(genesisHash, Bitcoin.displayHash(Bitcoin.dsha256(header)))
        val hasher = HeaderHasher(prefix)
        hasher.hash(2083236893)
        assertEquals(genesisHash, Bitcoin.displayHash(hasher.digest()))
    }

    @Test
    fun stratumPrevhashWordOrder() {
        val internal = ByteArray(32) { it.toByte() }
        val job = StratumJob("1", Hex.encode(Hex.swapWords(internal)), "", "", emptyList(), "20000000", "1d00ffff",
            "00000000", false, "", 0, 1.0, 1, "p")
        val prefix = Work.buildHeaderPrefix(job, ByteArray(0))
        assertArrayEquals(internal, prefix.copyOfRange(4, 36))
        assertArrayEquals(Hex.decode("00000020"), prefix.copyOfRange(0, 4))
    }

    @Test
    fun merkleBranchMatchesFullTree() {
        fun nextLevel(level: List<ByteArray>): List<ByteArray> {
            val padded = if (level.size % 2 == 1) level + listOf(level.last()) else level
            return padded.chunked(2).map { Bitcoin.dsha256(it[0] + it[1]) }
        }
        val coinbase = "coinbase".toByteArray()
        for (count in listOf(1, 2, 5, 8)) {
            val txids = listOf(Bitcoin.dsha256(coinbase)) + (1 until count).map { Bitcoin.dsha256(byteArrayOf(it.toByte())) }
            var level = txids
            while (level.size > 1) level = nextLevel(level)
            val expected = level[0]
            val branch = ArrayList<String>()
            level = txids
            while (level.size > 1) {
                val padded = if (level.size % 2 == 1) level + listOf(level.last()) else level
                branch += Hex.encode(padded[1])
                level = nextLevel(level)
            }
            assertArrayEquals("transacciones=$count", expected, Bitcoin.merkleRootFromBranch(coinbase, branch))
        }
    }

    @Test
    fun nbitsAndDifficulty() {
        assertEquals(Bitcoin.DIFF1_TARGET, Bitcoin.nbitsToTarget(0x1d00ffff))
        assertEquals(BigInteger.valueOf(0x0404cb).shiftLeft(8 * (0x1b - 3)), Bitcoin.nbitsToTarget(0x1b0404cb))
        assertEquals(BigInteger.valueOf(0x123456), Bitcoin.nbitsToTarget(0x03123456))
        assertEquals(BigInteger.ZERO, Bitcoin.nbitsToTarget(0x01003456))
        assertEquals(BigInteger.ZERO, Bitcoin.nbitsToTarget(0x04923456)) // bit de signo
        assertEquals(Bitcoin.DIFF1_TARGET, Bitcoin.difficultyToTarget(1.0))
        assertEquals(0.001, Bitcoin.targetToDifficulty(Bitcoin.difficultyToTarget(0.001)), 1e-12)
        assertEquals(65536.0, Bitcoin.targetToDifficulty(Bitcoin.difficultyToTarget(65536.0)), 1e-6)
        assertEquals(16307.420938523983, Bitcoin.networkDifficultyFromNbits("1b0404cb"), 1e-6)
        assertThrows(IllegalArgumentException::class.java) { Bitcoin.difficultyToTarget(0.0) }
        val diff1Digest = Bitcoin.DIFF1_TARGET.toByteArray().let { raw ->
            ByteArray(32).also { out -> raw.reversedArray().copyInto(out, 0, 0, minOf(32, raw.size)) }
        }
        assertEquals(1.0, Bitcoin.hashToDifficulty(diff1Digest), 1e-12)
        // La aproximación rápida de 64 bits coincide con la exacta.
        assertEquals(1.0, MiningEngine.DIFF1_TOP64 / 0x00000000FFFF0000L.toDouble(), 1e-12)
        assertEquals(1.8446744073709552E19, MiningEngine.unsignedToDouble(-1L), 1e4)
    }

    @Test
    fun subsidy() {
        assertEquals(50.0, Bitcoin.blockSubsidyBtc(0), 0.0)
        assertEquals(3.125, Bitcoin.blockSubsidyBtc(840_000), 0.0)
        assertEquals(1.5625, Bitcoin.blockSubsidyBtc(1_050_000), 0.0)
        assertEquals(0.0, Bitcoin.blockSubsidyBtc(64 * 210_000), 0.0)
    }

    @Test
    fun extranonceNonceAndHeight() {
        assertArrayEquals(byteArrayOf(0, 0, 0, 1), Work.extranonce2Bytes(1, 4))
        assertArrayEquals(byteArrayOf(0), Work.extranonce2Bytes(256, 1))
        assertEquals("00001a2b", Work.nonceToHex(0x1a2b))
        assertEquals("ffffffff", Work.nonceToHex(-1))
        val coinb1 = "01000000" + "01" + "00".repeat(32) + "ffffffff" + "2f" + "0340d10c" + "aabb"
        assertEquals(840_000, Work.coinbaseHeight(coinb1))
        assertNull(Work.coinbaseHeight("00"))
        assertNull(Work.coinbaseHeight(GENESIS_COINBASE.substring(0, 120)))
    }

    @Test
    fun hexHelpers() {
        assertEquals("00ff10", Hex.encode(byteArrayOf(0, -1, 16)))
        assertArrayEquals(byteArrayOf(0, -1, 16), Hex.decode("00FF10"))
        assertThrows(IllegalArgumentException::class.java) { Hex.decode("abc") }
        assertThrows(IllegalArgumentException::class.java) { Hex.decode("zz") }
        assertArrayEquals(Hex.decode("04030201"), Hex.swapWords(Hex.decode("01020304")))
    }
}
