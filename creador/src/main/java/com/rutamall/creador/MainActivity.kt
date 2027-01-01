package com.rutamall.creador

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.rutamall.creador.acceso.Acceso
import com.rutamall.creador.acceso.PantallaBloqueo
import com.rutamall.creador.acceso.PantallaComprobando
import com.rutamall.creador.acceso.PantallaEntrar
import com.rutamall.creador.acceso.PantallaSinAcceso
import com.rutamall.creador.acceso.pideHuella
import com.rutamall.creador.acceso.tieneBloqueo
import com.rutamall.creador.pantallas.Creador
import com.rutamall.nucleo.ui.tema.TemaRutaMall
import kotlinx.coroutines.delay

class MainActivity : FragmentActivity() {
    private val taller
        get() = (application as App).taller

    override fun onCreate(b: Bundle?) {
        installSplashScreen()
        super.onCreate(b)
        enableEdgeToEdge(
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        val cerrojo = taller.cerrojo
        setContent {
            TemaRutaMall(isSystemInDarkTheme()) {
                Puerta(taller) {
                    PantallaBloqueo(
                        taller.modoLocal,
                        if (tieneBloqueo()) { error -> pideHuella(cerrojo::abre, error) } else null,
                        cerrojo::abre,
                    )
                }
            }
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        taller.cerrojo.toca()
    }
}

/** Lo que se estaba haciendo sigue detrás del bloqueo, pero no se ve, no se toca y no se lee en voz alta. */
@Composable
fun Puerta(t: Taller, bloqueo: @Composable () -> Unit) {
    val abierto = t.cerrojo.abierto
    var entro by remember { mutableStateOf(false) }
    if (abierto) entro = true
    val vida = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(vida) {
        vida.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                t.cerrojo.revisa()
                delay(10_000)
            }
        }
    }
    Box {
        if (entro) Box(if (abierto) Modifier else Modifier.clearAndSetSemantics {}) { Dentro(t) }
        if (!abierto) bloqueo()
    }
}

@Composable
private fun Dentro(t: Taller) {
    val acceso by t.sesion.valor.collectAsStateWithLifecycle()
    LaunchedEffect(t) { t.sesion.comprueba() }
    when (val a = acceso) {
        Acceso.Comprobando -> PantallaComprobando()
        Acceso.SinCuenta -> PantallaEntrar(t.sesion)
        Acceso.Negado -> PantallaSinAcceso(t.sesion::sale)
        is Acceso.Permitido -> Creador(t, a.rol)
    }
}
