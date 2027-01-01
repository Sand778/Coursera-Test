package com.rutamall.nucleo.pantallas.ruta

import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.pantallas.comercio.*
import com.rutamall.nucleo.pantallas.cuenta.*
import com.rutamall.nucleo.pantallas.inicio.*
import com.rutamall.nucleo.pantallas.local.*
import com.rutamall.nucleo.pantallas.mapa.*
import com.rutamall.nucleo.pantallas.ofertas.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*
import java.util.Locale

@Composable
fun rememberVoz(activa: Boolean): (String) -> Unit {
    val ctx = LocalContext.current
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var t: TextToSpeech? = null
        t =
            runCatching {
                TextToSpeech(ctx.applicationContext) { s ->
                    if (s == TextToSpeech.SUCCESS) {
                        val idioma =
                            txt(R.string.ruta_voz_idiomas).split(",").map(Locale::forLanguageTag).firstOrNull { l ->
                                (t?.isLanguageAvailable(l) ?: -1) >= 0
                            }
                        if (idioma != null) {
                            t?.language = idioma
                            tts = t
                        }
                    }
                }
            }
                .onFailure { Log.i("Voz", "Este teléfono no puede leer en voz alta", it) }
                .getOrNull()
        onDispose {
            t?.stop()
            t?.shutdown()
        }
    }
    LaunchedEffect(activa) { if (!activa) tts?.stop() }
    val on by rememberUpdatedState(activa)
    return { s ->
        if (on)
            tts?.speak(
                s.replace(Regex("(\\d+) m\\b"), "$1 " + txt(R.string.ruta_voz_metros)),
                TextToSpeech.QUEUE_FLUSH,
                null,
                "paso",
            )
    }
}
