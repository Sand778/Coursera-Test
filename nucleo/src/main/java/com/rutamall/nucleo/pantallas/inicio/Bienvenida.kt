package com.rutamall.nucleo.pantallas.inicio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.ResumenMall
import com.rutamall.nucleo.datos.apertura
import com.rutamall.nucleo.pantallas.local.abrir
import com.rutamall.nucleo.rutas.Gps
import com.rutamall.nucleo.rutas.PERMISOS_GPS
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.Cabecera
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.comun.LocalReloj
import com.rutamall.nucleo.ui.comun.Redondel
import com.rutamall.nucleo.ui.comun.colorHex
import com.rutamall.nucleo.ui.tema.Tono
import java.time.ZonedDateTime
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.launch

/** Lo primero que se ve: elegir el mall y entrar, sin cuenta. */
@Composable
fun PantallaBienvenida(z: Piezas) {
    val man by z.mapas.manifiesto.collectAsStateWithLifecycle()
    val alcance = rememberCoroutineScope()
    var nota by remember { mutableStateOf<String?>(null) }
    var cerca by remember { mutableStateOf<String?>(null) }
    fun buscar() {
        nota = txt(R.string.inicio_buscando_tu_ubicacion)
        alcance.launch {
            val g = z.ubicacion.mejor(6_000)
            val m = g?.let { mallCercano(man.malls, it) }
            cerca = m?.id
            nota =
                when {
                    g == null -> txt(R.string.inicio_no_encontramos_tu_ubicacion_elige)
                    m == null -> txt(R.string.inicio_no_estas_cerca_de_estos)
                    else -> txt(R.string.inicio_el_mas_cercano_es, m.name)
                }
        }
    }
    val pedir =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (z.ubicacion.permisoGps()) buscar() else nota = txt(R.string.inicio_sin_permiso_de_ubicacion_elige)
        }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            Cabecera {
                Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 96.dp, bottom = 28.dp)) {
                    Text(txt(R.string.inicio_rutamall), style = MaterialTheme.typography.titleLarge, color = Tono.Sol)
                    Text(
                        txt(R.string.inicio_en_que_mall_estas),
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.displayMedium,
                    )
                    Text(
                        txt(R.string.inicio_te_llevamos_a_cualquier_tienda),
                        Modifier.padding(top = 8.dp).widthIn(max = 420.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFFD5DEFA),
                    )
                }
            }
        }
        item {
            FilaMenu(
                Icons.Rounded.MyLocation,
                Tono.Cobalto,
                txt(R.string.comun_usar_mi_ubicacion),
                nota ?: txt(R.string.inicio_encuentra_el_mall_mas_cercano),
                Modifier.padding(top = 10.dp),
                fin = null,
            ) {
                if (z.ubicacion.permisoGps()) buscar() else pedir.launch(PERMISOS_GPS)
            }
        }
        val orden = man.malls.sortedByDescending { it.id == cerca }
        items(orden, key = { it.id }) { m ->
            TarjetaMall(m, m.id == cerca, Modifier.animateItem()) { z.malls.abrir(m.id) }
        }
        item { Spacer(Modifier.navigationBarsPadding()) }
    }
}

/** El mall a menos de 3 km. Más lejos no se sugiere ninguno. */
internal fun mallCercano(l: List<ResumenMall>, g: Gps): ResumenMall? =
    l.minByOrNull { kmEntre(it, g) }?.takeIf { kmEntre(it, g) < 3 }

internal fun kmEntre(m: ResumenMall, g: Gps) =
    hypot((m.lat - g.lat) * 110.6, (m.lon - g.lon) * 111.3 * kotlin.math.cos(Math.toRadians(m.lat)))

@Composable
internal fun TarjetaMall(
    m: ResumenMall,
    resaltado: Boolean,
    modifier: Modifier = Modifier,
    fin: @Composable (() -> Unit)? = null,
    alTocar: () -> Unit,
) {
    val fondo = if (resaltado) Tono.Sol else MaterialTheme.colorScheme.surface
    Surface(
        alTocar,
        modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().testTag("mall-${m.id}"),
        shape = MaterialTheme.shapes.large,
        color = fondo,
        contentColor = if (resaltado) Tono.Tinta else MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp).heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Redondel(Icons.Rounded.Store, colorHex(m.color))
            Column(Modifier.weight(1f)) {
                Text(m.name, style = MaterialTheme.typography.titleLarge)
                val a = apertura(m.hours, ZonedDateTime.now(LocalReloj.current))
                Text(
                    listOfNotNull(txt(R.string.inicio_locales, m.stores), a?.texto).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            fin?.invoke()
        }
    }
}
