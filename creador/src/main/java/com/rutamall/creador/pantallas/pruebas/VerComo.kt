package com.rutamall.creador.pantallas.pruebas

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.laboratorio.Papel
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Selva
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.textos.Textos
import com.rutamall.nucleo.ui.Principal
import com.rutamall.nucleo.ui.comun.letraGrande
import com.rutamall.nucleo.ui.tema.TemaRutaMall

class VerComoModelo(t: Taller, private val papel: Papel) : ModeloTaller(t) {
    var listo by mutableStateOf(false)
        private set

    init {
        hacer {
            val m = t.mapas.manifiesto.value.malls.first().id
            t.lab.prepara(papel, t.lab.piezas.ajustes.valor.value.mallId ?: m, null)
            listo = true
        }
    }
}

/** La app pública tal cual, con una barra arriba para no olvidar que es una prueba. */
@Composable
fun PantallaVerComo(t: Taller, nav: NavHostController, papel: Papel) {
    val m = modeloDe { VerComoModelo(t, papel) }
    val grande by t.lab.letraGrande.collectAsStateWithLifecycle()
    // los textos que cambia la configuración son solo de la app pública
    DisposableEffect(Unit) { onDispose { Textos.cambios = emptyMap() } }
    Column(Modifier.fillMaxSize()) {
        Surface(color = Selva, contentColor = Color.White) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Prueba · ${papel.nombre}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton({ nav.popBackStack() }) { Text("Salir", color = Color.White) }
            }
        }
        if (!m.listo) return@Column
        val den = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(den.density, if (grande) 2f else den.fontScale)) {
            Box(Modifier.consumeWindowInsets(WindowInsets.statusBars)) {
                TemaRutaMall(isSystemInDarkTheme()) { Principal(t.lab.piezas) }
            }
        }
    }
}
