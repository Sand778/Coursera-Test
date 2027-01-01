package com.rutamall.nucleo

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.rutamall.nucleo.textos.Textos
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Base de las pruebas que leen textos de la app. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es")
abstract class ConTextos {
    @Before
    fun usarTextos() {
        Textos.usar(ApplicationProvider.getApplicationContext<Context>())
        Textos.cambios = emptyMap()
    }
}
