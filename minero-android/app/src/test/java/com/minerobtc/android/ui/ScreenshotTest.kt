package com.minerobtc.android.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Genera capturas de cada pantalla (claro y oscuro) en app/build/capturas para
 * revisarlas a ojo. Usa el renderizado nativo de Robolectric, sin emulador.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w400dp-h860dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun capture(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            MineroTheme(dark = dark) {
                Box(Modifier.fillMaxSize()) { content() }
            }
        }
        compose.waitForIdle()
        // Se dibuja la vista directamente (PixelCopy no está disponible en Robolectric).
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("build/capturas").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val calc = CalculatorState(network = FakeData.network)

    @Test fun panelMining() = capture("01-panel-minando") { MineroContent(FakeData.mining, calc, null, RecordingActions()) }
    @Test fun panelMiningDark() = capture("02-panel-minando-oscuro", dark = true) {
        MineroContent(FakeData.mining, calc, null, RecordingActions())
    }
    @Test fun panelPaused() = capture("03-panel-pausa") { MineroContent(FakeData.paused, calc, null, RecordingActions()) }
    @Test fun panelStopped() = capture("04-panel-detenido") { MineroContent(FakeData.stopped, calc, null, RecordingActions()) }
    @Test fun calculator() = capture("05-calculadora") {
        MineroContent(FakeData.mining, calc, null, RecordingActions(), initialTab = Tab.CALCULATOR)
    }
    @Test fun calculatorDark() = capture("06-calculadora-oscuro", dark = true) {
        MineroContent(FakeData.mining, calc, null, RecordingActions(), initialTab = Tab.CALCULATOR)
    }
    @Test fun settings() = capture("07-ajustes") {
        MineroContent(FakeData.mining, calc, null, RecordingActions(), initialTab = Tab.SETTINGS)
    }
    @Test fun help() = capture("08-ayuda") {
        MineroContent(FakeData.mining, calc, null, RecordingActions(), initialTab = Tab.HELP)
    }
    @Test fun onboardingWelcome() = capture("09-bienvenida-1") { OnboardingScreen(FakeData.firstRun, RecordingActions()) }
    @Test fun onboardingAddress() = capture("10-bienvenida-2") { OnboardingScreen(FakeData.firstRun, RecordingActions(), initialStep = 1) }
    @Test fun onboardingProtections() = capture("11-bienvenida-3", dark = true) {
        OnboardingScreen(FakeData.firstRun, RecordingActions(), initialStep = 2)
    }

    @Config(qualifiers = "w400dp-h2400dp-xxhdpi")
    @Test fun panelFull() = capture("12-panel-completo") { MineroContent(FakeData.mining, calc, null, RecordingActions()) }

    @Config(qualifiers = "w400dp-h2600dp-xxhdpi")
    @Test fun settingsFull() = capture("13-ajustes-completo") {
        MineroContent(FakeData.mining, calc, null, RecordingActions(), initialTab = Tab.SETTINGS)
    }

    @Config(qualifiers = "w400dp-h1800dp-xxhdpi")
    @Test fun calculatorFull() = capture("14-calculadora-completa") {
        MineroContent(FakeData.mining, calc, null, RecordingActions(), initialTab = Tab.CALCULATOR)
    }
}
