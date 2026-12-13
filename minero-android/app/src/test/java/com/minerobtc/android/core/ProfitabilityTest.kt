package com.minerobtc.android.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfitabilityTest {
    private val original = Profitability.fetcher

    @After
    fun restore() {
        Profitability.fetcher = original
    }

    private val network = NetworkData(
        difficulty = 1.0e14, networkHashrate = 7.0e20, height = 900_000, feesPerBlockBtc = 0.025,
        priceUsd = 100_000.0, priceEur = 90_000.0, source = "prueba", approximate = false,
    )

    @Test
    fun calculationIsHonest() {
        // 200 kH/s: lo que puede dar un teléfono a media intensidad.
        val r = Profitability.calculate(2.0e5, 5.0, 0.15, network)
        assertEquals(3.15, r.blockRewardBtc, 1e-12)
        val expectedBlocks = 2.0e5 * 86_400 / (1.0e14 * 4294967296.0)
        assertEquals(expectedBlocks, r.blocksPerDay, expectedBlocks * 1e-9)
        assertEquals(1 / (expectedBlocks * 365), r.yearsToBlock, r.yearsToBlock * 1e-9)
        assertTrue(r.yearsToBlock > Profitability.UNIVERSE_AGE_YEARS)
        assertTrue(r.summary.contains("edad del universo"))
        assertEquals(0.12 * 0.15 * 30, r.costPerMonth, 1e-9)
        assertTrue(r.balancePerMonth < 0)
        assertEquals(315_000.0, r.prizeIfBlock, 1e-6)
        assertEquals(1e9, r.asicTimesFaster!!, 1.0)
        assertEquals(r.prizeIfBlock * 0.9, Profitability.calculate(2.0e5, 5.0, 0.15, network, "EUR").prizeIfBlock, 1e-6)
    }

    @Test
    fun zeroHashrate() {
        val r = Profitability.calculate(0.0, 5.0, 0.15, network)
        assertEquals(0.0, r.probabilityYear, 0.0)
        assertTrue(r.yearsToBlock.isInfinite())
        assertEquals("nunca", Format.years(r.yearsToBlock))
    }

    @Test
    fun readsMempoolData() {
        Profitability.fetcher = { url ->
            when {
                url.endsWith("/v1/mining/hashrate/3d") -> """{"currentDifficulty": 1.2e14, "currentHashrate": 8e20}"""
                url.endsWith("/blocks/tip/height") -> "901234"
                url.endsWith("/v1/prices") -> """{"USD": 95000, "EUR": 88000}"""
                url.endsWith("/v1/mining/reward-stats/144") -> """{"startBlock": 1, "endBlock": 144, "totalFee": "288000000"}"""
                else -> error("URL inesperada $url")
            }
        }
        val data = Profitability.networkData(force = true)
        assertEquals("mempool.space", data.source)
        assertEquals(1.2e14, data.difficulty, 0.0)
        assertEquals(901_234, data.height)
        assertEquals(0.02, data.feesPerBlockBtc, 1e-12)
        assertEquals(88_000.0, data.priceEur, 0.0)
        assertFalse(data.approximate)
    }

    @Test
    fun fallsBackWithoutInternet() {
        Profitability.fetcher = { throw java.io.IOException("sin red") }
        val data = Profitability.networkData(force = true)
        assertTrue(data.approximate)
        assertEquals(NetworkData.FALLBACK.difficulty, data.difficulty, 0.0)
    }

    @Test
    fun spanishFormatting() {
        assertEquals("1,50\u00A0MH/s", Format.hashrate(1.5e6))
        assertEquals("950,00\u00A0H/s", Format.hashrate(950.0))
        assertEquals("0 H/s", Format.hashrate(0.0))
        assertEquals("1,3\u00A0mil\u00A0M", Format.compact(1.312e9))
        assertEquals("1.234.567", Format.integer(1_234_567.0))
        assertEquals("2,5 millones de años", Format.years(2.5e6))
        assertEquals("12,3 mil millones de años", Format.years(12.3e9))
        assertEquals("$1.234,50", Format.money(1234.5, "USD"))
        assertEquals("1.234,50\u00A0€", Format.money(1234.5, "EUR"))
        assertEquals("-$0,54", Format.money(-0.54, "USD"))
        assertEquals("menos de 1 centavo", Format.money(6.1e-7, "USD"))
        assertEquals("1 entre 1.000", Format.oneIn(0.001))
        assertEquals("2 h 5 min", Format.duration(7_500.0))
        assertEquals("0,0050", Format.difficulty(0.005))
        assertEquals("5,00e-4", Format.difficulty(0.0005))
    }
}
