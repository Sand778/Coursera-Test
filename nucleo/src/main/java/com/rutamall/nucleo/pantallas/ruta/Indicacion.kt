package com.rutamall.nucleo.pantallas.ruta

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Elevator
import androidx.compose.material.icons.rounded.Escalator
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.rutas.Giro
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.Redondel
import com.rutamall.nucleo.ui.tema.Tono
import kotlin.math.roundToInt

fun Giro.icono(): ImageVector =
    when (this) {
        Giro.SALIDA -> Icons.Rounded.Navigation
        Giro.RECTO -> Icons.Rounded.ArrowUpward
        Giro.IZQUIERDA -> Icons.Rounded.TurnLeft
        Giro.DERECHA -> Icons.Rounded.TurnRight
        Giro.LEVE_IZQUIERDA -> Icons.Rounded.TurnSlightLeft
        Giro.LEVE_DERECHA -> Icons.Rounded.TurnSlightRight
        Giro.VUELTA -> Icons.Rounded.UTurnLeft
        Giro.ESCALERA_SUBE,
        Giro.ESCALERA_BAJA -> Icons.Rounded.Escalator
        Giro.ELEVADOR -> Icons.Rounded.Elevator
        Giro.LLEGADA -> Icons.Rounded.Flag
    }

/** La única indicación que hay que leer ahora: flecha, distancia y qué hacer. */
@Composable
internal fun Indicacion(z: Piezas, m: RutaModelo, e: RutaModelo.Lista, volver: () -> Unit) {
    val p = m.actual
    val llego = p?.giro == Giro.LLEGADA
    val prefs by z.ajustes.valor.collectAsStateWithLifecycle()
    Surface(
        Modifier.fillMaxWidth(),
        color = if (llego) Tono.Turquesa else Tono.Tinta,
        contentColor = if (llego) Tono.Tinta else Color.White,
        shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp),
        shadowElevation = 8.dp,
    ) {
        Column(Modifier.statusBarsPadding().padding(bottom = 16.dp)) {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(volver) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, txt(R.string.ruta_salir_de_la_ruta)) }
                Text(
                    txt(R.string.comun_a_distancia, e.destino.nombre),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton({ z.ajustes.cambia { it.copy(voz = !it.voz) } }) {
                    Icon(
                        if (prefs.voz) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        if (prefs.voz) txt(R.string.ruta_silenciar_voz) else txt(R.string.ruta_activar_voz),
                    )
                }
            }
            val t = e.textos
            if (p == null || t == null)
                Text(
                    if (prefs.accesible) txt(R.string.ruta_no_hay_un_camino_sin)
                    else txt(R.string.ruta_no_encontramos_un_camino),
                    Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleLarge,
                )
            else
                Row(
                    Modifier.padding(horizontal = 18.dp).semantics(true) { liveRegion = LiveRegionMode.Assertive },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Redondel(p.giro.icono(), if (llego) Tono.Tinta else Tono.Sol, 62.dp)
                    Column(Modifier.weight(1f)) {
                        val falta = (p.hasta - m.avance).roundToInt()
                        if (falta > 0 && !p.cambiaPiso)
                            Text("$falta m", style = MaterialTheme.typography.headlineLarge, color = Tono.Sol)
                        Text(t.corta(p), Modifier.testTag("indicacion"), style = MaterialTheme.typography.titleLarge)
                        val d = t.detalle(p)
                        if (d.isNotEmpty()) Text(d, style = MaterialTheme.typography.bodyMedium)
                    }
                }
        }
    }
}
