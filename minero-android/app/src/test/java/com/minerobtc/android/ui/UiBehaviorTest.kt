package com.minerobtc.android.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Comprueba que los botones hacen lo que dicen, sin teléfono ni emulador. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w400dp-h860dp-xxhdpi")
class UiBehaviorTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun onboardingRequiresAValidAddressThenStarts() {
        val actions = RecordingActions().apply { settings = FakeData.firstRun.settings }
        compose.setContent { MineroTheme { OnboardingScreen(FakeData.firstRun, actions) } }
        compose.onNodeWithText("Entendido, continuar").performClick()
        compose.onNodeWithText("Continuar").assertIsNotEnabled()

        compose.onNodeWithText("Dirección de Bitcoin").performTextInput("1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNb")
        compose.onNodeWithText("suma de verificación", substring = true).assertExists()
        compose.onNodeWithText("Continuar").assertIsNotEnabled()
    }

    @Test
    fun onboardingSavesAddressAndStartsMining() {
        val actions = RecordingActions().apply { settings = FakeData.firstRun.settings }
        compose.setContent { MineroTheme { OnboardingScreen(FakeData.firstRun, actions, initialStep = 1) } }
        compose.onNodeWithText("Dirección de Bitcoin").performTextInput(FakeData.ADDRESS)
        compose.onNodeWithText("Dirección válida", substring = true).assertExists()
        compose.onNodeWithText("Continuar").assertIsEnabled().performClick()
        assertEquals(FakeData.ADDRESS, actions.settings.address)

        compose.onNodeWithText("Empezar a minar").performClick()
        assertTrue(actions.settings.onboardingDone)
        assertTrue("start" in actions.calls)
    }

    @Test
    fun panelButtonsCallTheRightActions() {
        val actions = RecordingActions()
        var state by mutableStateOf(FakeData.stopped)
        compose.setContent { MineroTheme { MineroContent(state, CalculatorState(), null, actions) } }
        compose.onNodeWithText("Empezar a minar").performClick()
        assertEquals(listOf("start"), actions.calls)

        state = FakeData.mining
        compose.onNodeWithText("Pausar").performClick()
        compose.onNodeWithText("Detener").performClick()
        assertEquals(listOf("start", "pause:true", "stop"), actions.calls)
    }

    @Test
    fun calculatorShowsHonestResult() {
        val actions = RecordingActions()
        compose.setContent {
            MineroTheme {
                MineroContent(FakeData.mining, CalculatorState(network = FakeData.network), null, actions, initialTab = Tab.CALCULATOR)
            }
        }
        compose.onNodeWithText("edad del universo", substring = true).assertExists()
        assertTrue("network" in actions.calls)
    }

    @Test
    fun settingsToggleChargingOnly() {
        val actions = RecordingActions()
        compose.setContent {
            MineroTheme { MineroContent(FakeData.mining, CalculatorState(), null, actions, initialTab = Tab.SETTINGS) }
        }
        compose.onNodeWithText("Minar solo mientras carga").performScrollTo().performClick()
        assertEquals(false, actions.settings.onlyWhileCharging)
    }
}
