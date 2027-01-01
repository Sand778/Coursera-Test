package com.rutamall.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rutamall.nucleo.datos.Tema
import com.rutamall.nucleo.ui.Principal
import com.rutamall.nucleo.ui.tema.TemaRutaMall

class MainActivity : ComponentActivity() {
    private val piezas
        get() = (application as App).piezas

    private val retorno = mutableStateOf<Uri?>(null)

    override fun onCreate(b: Bundle?) {
        installSplashScreen()
        super.onCreate(b)
        enableEdgeToEdge(
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        if (b == null) recibir(intent)
        setContent {
            val p by piezas.ajustes.valor.collectAsStateWithLifecycle()
            TemaRutaMall(
                when (p.tema) {
                    Tema.CLARO -> false
                    Tema.OSCURO -> true
                    else -> isSystemInDarkTheme()
                }
            ) {
                Principal(piezas, retorno.value) { retorno.value = null }
            }
        }
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        recibir(i)
    }

    private fun recibir(i: Intent?) {
        i?.data?.takeIf { it.scheme == "rutamall" }?.let { retorno.value = it }
    }
}
