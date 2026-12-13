package com.minerobtc.android.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class SettingsProtectionTest {
    @Test
    fun safeDefaults() {
        val s = Settings()
        assertTrue(s.onlyWhileCharging)
        assertEquals(40, s.maxBatteryTemp)
        assertEquals(50, s.intensity)
        assertFalse(s.startOnBoot)
        assertEquals(2, s.pools.size)
        assertTrue(s.threads in 1..Settings.CORES)
    }

    @Test
    fun jsonRoundTripAndClamping() {
        val original = Settings(address = TEST_ADDRESS, workerName = "mi-tel", threads = 1, intensity = 70,
            maxBatteryTemp = 42, startOnBoot = true, currency = "EUR", miningEnabled = true)
        assertEquals(original, Settings.fromJson(original.toJson()))

        val raw = JSONObject().put("intensidad", 5).put("temperatura_maxima", 90).put("hilos", 10_000)
            .put("nombre_equipo", "mi teléfono!").put("moneda", "JPY").put("bateria_minima", -3)
        val s = Settings.fromJson(raw)
        assertEquals(10, s.intensity)
        assertEquals(Settings.MAX_TEMP, s.maxBatteryTemp)
        assertEquals(Settings.CORES, s.threads)
        assertEquals("mitelfono", s.workerName)
        assertEquals("USD", s.currency)
        assertEquals(10, s.minBatteryLevel)
    }

    @Test
    fun strictValidation() {
        val bad = Settings(address = "1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNb").toJson()
        assertThrows(SettingsException::class.java) { Settings.fromJson(bad, strict = true) }
        assertEquals("", Settings.fromJson(bad).address)
        val badPool = Settings(pools = listOf(PoolSettings("x", "http://ejemplo.com:80"))).toJson()
        assertThrows(SettingsException::class.java) { Settings.fromJson(badPool, strict = true) }
        assertEquals(TEST_ADDRESS, Settings.fromJson(Settings(address = TEST_ADDRESS.uppercase()).toJson(), strict = true).address)
    }

    @Test
    fun storePersistsAndRecoversFromCorruption() {
        val dir = Files.createTempDirectory("minero").toFile()
        val file = dir.resolve("config.json")
        val store = SettingsStore(file)
        store.update { it.copy(address = TEST_ADDRESS, intensity = 80) }
        assertEquals(80, SettingsStore(file).current.intensity)
        assertThrows(SettingsException::class.java) { store.update { it.copy(address = "nada") } }
        assertEquals(TEST_ADDRESS, store.current.address)

        file.writeText("{ esto no es json")
        val recovered = SettingsStore(file)
        assertEquals(Settings(), recovered.current)
        assertTrue(dir.listFiles()!!.any { it.name.startsWith("config.corrupto-") })
        dir.deleteRecursively()
    }

    @Test
    fun statsPersistTotals() {
        val dir = Files.createTempDirectory("minero").toFile()
        val file = dir.resolve("stats.json")
        val stats = Stats(file)
        stats.startSession()
        stats.addHashes(1_000, 2.0)
        stats.recordShare(true, 0.01)
        stats.recordShare(false, 0.01, "Duplicate share")
        assertTrue(stats.recordBest(0.5))
        assertFalse(stats.recordBest(0.1))
        stats.save()
        val reloaded = Stats(file).snapshot().totals
        assertEquals(1_000.0, reloaded.hashes, 0.0)
        assertEquals(1L, reloaded.accepted)
        assertEquals(1L, reloaded.rejected)
        assertEquals(0.5, reloaded.bestDifficulty, 0.0)
        assertEquals("Duplicate share", stats.snapshot().session.lastRejectReason)
        dir.deleteRecursively()
    }

    @Test
    fun protectionRules() {
        val p = Protection()
        val s = Settings()
        val ok = DeviceStatus(charging = true, batteryLevel = 80, batteryTempC = 30.0, thermalStatus = 0)
        assertNull(p.evaluate(s, ok))
        assertEquals("Esperando a que conectes el cargador", p.evaluate(s, ok.copy(charging = false)))
        assertNull(p.evaluate(s.copy(onlyWhileCharging = false), ok.copy(charging = false)))
        assertTrue(p.evaluate(s, ok.copy(powerSave = true))!!.contains("ahorro"))
        assertNull(p.evaluate(s.copy(pauseOnPowerSave = false), ok.copy(powerSave = true)))
        assertTrue(p.evaluate(s, ok.copy(thermalStatus = 2))!!.contains("calentando"))
        assertNull(p.evaluate(s.copy(pauseOnThermal = false), ok.copy(thermalStatus = 2)))
        // Un aviso grave del sistema pausa siempre, aunque el usuario haya desactivado la opción.
        assertTrue(p.evaluate(s.copy(pauseOnThermal = false), ok.copy(thermalStatus = 3))!!.contains("muy caliente"))
    }

    @Test
    fun temperatureHysteresis() {
        val p = Protection()
        val s = Settings(maxBatteryTemp = 40)
        fun at(temp: Double) = p.evaluate(s, DeviceStatus(charging = true, batteryLevel = 90, batteryTempC = temp))
        assertNull(at(39.9))
        assertTrue(at(40.0)!!.contains("Batería caliente"))
        assertTrue(at(38.0)!!.contains("Batería caliente")) // todavía no bajó 3 °C
        assertNull(at(36.9))
        assertNull(at(39.0))
    }

    @Test
    fun batteryHysteresis() {
        val p = Protection()
        val s = Settings(onlyWhileCharging = false, minBatteryLevel = 50)
        fun at(level: Int, charging: Boolean = false) =
            p.evaluate(s, DeviceStatus(charging = charging, batteryLevel = level, batteryTempC = 30.0))
        assertNull(at(60))
        assertTrue(at(49)!!.contains("Batería baja"))
        assertTrue(at(52)!!.contains("Batería baja"))
        assertNull(at(55))
        assertNull(at(20, charging = true)) // cargando: el nivel no importa
    }
}
