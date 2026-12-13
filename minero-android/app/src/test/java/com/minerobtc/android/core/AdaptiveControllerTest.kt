package com.minerobtc.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del controlador adaptativo con un teléfono simulado.
 *
 * El teléfono simulado sigue un modelo térmico de primer orden: la temperatura de
 * equilibrio es `ambiente + k × intensidad`, y la temperatura real se acerca a ella poco
 * a poco (inercia térmica). Es el mismo tipo de comportamiento que un teléfono real.
 */
class AdaptiveControllerTest {

    /** Teléfono simulado: calienta en proporción a la intensidad, con inercia. */
    private class FakePhone(val ambient: Double, val kPerPercent: Double, val lag: Double = 0.25) {
        var temp = ambient
        fun step(intensityPercent: Int) {
            val steady = ambient + kPerPercent * intensityPercent
            temp += lag * (steady - temp)
        }
    }

    private fun run(
        phone: FakePhone,
        ceiling: Int = 100,
        maxTemp: Int = 40,
        steps: Int = 200,
        thermal: Int = 0,
    ): Pair<AdaptiveController, Int> {
        val c = AdaptiveController()
        var intensity = ceiling.coerceAtMost(40)
        repeat(steps) {
            intensity = c.recommend(ceiling, maxTemp, phone.temp, thermal)
            assertTrue("la intensidad nunca supera el techo", intensity <= ceiling)
            assertTrue("la intensidad nunca baja del suelo", intensity >= 10)
            phone.step(intensity)
        }
        return c to intensity
    }

    @Test fun convergeAlObjetivoCuandoEsAlcanzable() {
        // Equilibrio: (37 - 25) / 0,25 = 48 % de intensidad.
        val phone = FakePhone(ambient = 25.0, kPerPercent = 0.25)
        val (_, intensity) = run(phone)
        assertTrue("la temperatura se estabiliza cerca del objetivo (37 °C), fue ${phone.temp}",
            phone.temp in 35.0..38.5)
        assertTrue("la intensidad se acerca al equilibrio (~48 %), fue $intensity", intensity in 38..60)
    }

    @Test fun subeAlTechoSiElTelefonoSeMantieneFrio() {
        // k minúsculo: ni al 100 % llegaría al objetivo, así que debe usar todo lo que pueda.
        val phone = FakePhone(ambient = 22.0, kPerPercent = 0.05)
        val (_, intensity) = run(phone, ceiling = 80)
        assertTrue("debe acercarse al techo (80 %), fue $intensity", intensity >= 74)
        assertTrue("la temperatura queda por debajo del objetivo", phone.temp < 37.0)
    }

    @Test fun bajaAlMinimoSiElAmbienteEsDemasiadoCaliente() {
        // Ambiente alto: incluso al 10 % el equilibrio supera el objetivo. Debe minimizar.
        val phone = FakePhone(ambient = 38.0, kPerPercent = 0.25)
        val (_, intensity) = run(phone)
        assertEquals("debe caer al suelo (10 %)", 10, intensity)
    }

    @Test fun respetaSiempreElTechoDelUsuario() {
        val phone = FakePhone(ambient = 20.0, kPerPercent = 0.05)
        repeat(100) {
            val i = // techo bajo, teléfono frío: nunca debe pasarse
                AdaptiveController().let { c ->
                    var last = 0
                    repeat(50) { last = c.recommend(30, 40, phone.temp, 0); phone.step(last) }
                    last
                }
            assertTrue("nunca supera el techo de 30 %", i <= 30)
        }
    }

    @Test fun elAvisoTermicoBajaLaIntensidad() {
        val c = AdaptiveController()
        // Lleva la intensidad arriba con el teléfono frío.
        repeat(20) { c.recommend(100, 40, 28.0, 0) }
        val before = c.currentPercent()
        val after = c.recommend(100, 40, 28.0, Protection.THERMAL_MODERATE)
        assertTrue("un aviso térmico del sistema baja la intensidad ($before → $after)", after < before)
    }

    @Test fun sinTermometroSubeDespacioHaciaElTecho() {
        val c = AdaptiveController()
        val first = c.recommend(70, 40, null, 0)
        var last = first
        repeat(60) { last = c.recommend(70, 40, null, 0) }
        assertTrue("sin temperatura sube con el tiempo ($first → $last)", last > first)
        assertTrue("sin temperatura no supera el techo", last <= 70)
    }

    @Test fun aprendeLaSensibilidadDelTelefono() {
        // Teléfono que calienta bastante (k = 0,30). Debe aprender un valor mayor que el inicial.
        val phone = FakePhone(ambient = 24.0, kPerPercent = 0.30, lag = 0.35)
        val (controller, _) = run(phone, steps = 300)
        val learned = controller.learnedSensitivity()
        assertTrue("parte de ${AdaptiveController.SENSITIVITY_INIT} y aprende al alza, fue $learned",
            learned > 0.16)
    }

    @Test fun seMantieneEstableEnEquilibrioSinOscilarEnExceso() {
        val phone = FakePhone(ambient = 26.0, kPerPercent = 0.22)
        val c = AdaptiveController()
        var intensity = 40
        // Estabiliza.
        repeat(150) { intensity = c.recommend(100, 40, phone.temp, 0); phone.step(intensity) }
        // Observa la variación en las últimas 40 iteraciones.
        var min = 100; var max = 0
        repeat(40) {
            intensity = c.recommend(100, 40, phone.temp, 0); phone.step(intensity)
            if (intensity < min) min = intensity
            if (intensity > max) max = intensity
        }
        assertTrue("en equilibrio la intensidad apenas oscila (rango ${max - min})", max - min <= 10)
    }
}
