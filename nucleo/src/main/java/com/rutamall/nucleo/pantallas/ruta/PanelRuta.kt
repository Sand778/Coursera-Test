package com.rutamall.nucleo.pantallas.ruta

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Accessible
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.*
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.lugar
import com.rutamall.nucleo.pantallas.ofertas.TarjetaPromo
import com.rutamall.nucleo.rutas.Giro
import com.rutamall.nucleo.rutas.Ruta
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Dato
import com.rutamall.nucleo.ui.comun.Ejemplo
import com.rutamall.nucleo.ui.comun.EtiquetaAnuncio
import com.rutamall.nucleo.ui.comun.VioAnuncio
import com.rutamall.nucleo.ui.comun.alTocarAnuncio
import com.rutamall.nucleo.ui.tema.Tono
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Lo de abajo: cuánto falta, Siguiente y, plegado, todo lo demás. */
@Composable
internal fun PanelRuta(
    z: Piezas,
    m: RutaModelo,
    e: RutaModelo.Lista,
    nav: NavHostController,
    cambiarOrigen: () -> Unit,
) {
    var abierto by rememberSaveable { mutableStateOf(false) }
    val p = m.actual
    val ruta = e.ruta
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 14.dp,
    ) {
        Column(
            Modifier.navigationBarsPadding()
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * .58f).dp)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (ruta == null || p == null) {
                SinCamino(z)
                Desde(e, cambiarOrigen)
                return@Column
            }
            if (p.giro == Giro.LLEGADA) {
                Llegada(m, e, nav)
                return@Column
            }
            CuantoFalta(ruta, m)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (m.paso > 0)
                    BotonBorde(txt(R.string.ruta_anterior), modifier = Modifier.weight(1f)) { m.irA(m.paso - 1) }
                BotonSol(
                    if (p.cambiaPiso) txt(R.string.ruta_ya_estoy_en_el_piso) else txt(R.string.ruta_siguiente),
                    modifier = Modifier.weight(1.4f).testTag("siguiente"),
                ) {
                    m.irA(m.paso + 1)
                }
            }
            Aproximada(e)
            DeCamino(z, m, nav)
            TextButton({ abierto = !abierto }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("mas-ruta")) {
                Text(if (abierto) txt(R.string.ruta_ocultar_pasos) else txt(R.string.ruta_ver_todos_los_pasos))
                Icon(if (abierto) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess, null)
            }
            AnimatedVisibility(abierto) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Desde(e, cambiarOrigen)
                    Opciones(z)
                    TodosLosPasos(m, e)
                }
            }
        }
    }
}

/** Una parada pagada que casi no desvía. Se puede ocultar y no cambia la ruta. */
@Composable
private fun DeCamino(z: Piezas, m: RutaModelo, nav: NavHostController) {
    val parada by m.parada.collectAsStateWithLifecycle()
    val p = parada ?: return
    VioAnuncio(z, p.espacio)
    val tocar = alTocarAnuncio(z, p.espacio, nav)
    TarjetaParada(p.lugar.nombre, p.desvioMetros, p.espacio.demo, { tocar?.invoke() }) { m.ocultar(p) }
}

/** Cómo se ve. El Creador la usa para la vista previa. */
@Composable
fun TarjetaParada(nombre: String, desvio: Int, demo: Boolean, tocar: () -> Unit, ocultar: () -> Unit) =
    Row(
        Modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClick = tocar)
            .padding(start = 14.dp)
            .testTag("parada"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EtiquetaAnuncio()
                if (demo) Ejemplo()
            }
            Text(nombre, style = MaterialTheme.typography.titleMedium)
            Text(
                if (desvio == 0) txt(R.string.ruta_de_camino_sin_desvio) else txt(R.string.ruta_de_camino, desvio),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(ocultar, Modifier.testTag("ocultar-parada")) {
            Icon(Icons.Rounded.Close, txt(R.string.ruta_ocultar_parada))
        }
    }

@Composable
private fun CuantoFalta(ruta: Ruta, m: RutaModelo) {
    val faltan = (ruta.largo - m.avance).roundToInt()
    val minutos = ceil(ruta.segundos / 60.0 * faltan / ruta.largo.coerceAtLeast(1.0)).toInt().coerceAtLeast(1)
    val avance = if (ruta.largo <= 0) 1f else (m.avance / ruta.largo).toFloat()
    LinearProgressIndicator(
        { avance },
        Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).clearAndSetSemantics {},
        color = Tono.Turquesa,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        drawStopIndicator = {},
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(txt(R.string.ruta_min, minutos), style = MaterialTheme.typography.headlineSmall)
        Text(
            txt(R.string.ruta_m_a_pie_paso_de, faltan, m.paso + 1, ruta.pasos.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Desde(e: RutaModelo.Lista, cambiar: () -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                txt(R.string.ruta_sales_de),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(e.origen?.nombre.orEmpty(), style = MaterialTheme.typography.titleMedium)
        }
        TextButton(cambiar, Modifier.testTag("origen")) { Text(txt(R.string.ruta_cambiar)) }
    }

@Composable
private fun Opciones(z: Piezas) {
    val prefs by z.ajustes.valor.collectAsStateWithLifecycle()
    var permiso by remember { mutableStateOf(z.ubicacion.permisoPasos()) }
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permiso = it }
    FilterChip(
        prefs.accesible,
        { z.ajustes.cambia { it.copy(accesible = !it.accesible) } },
        { Text(txt(R.string.comun_evitar_escaleras)) },
        Modifier.heightIn(min = 48.dp),
        leadingIcon = { Icon(Icons.Rounded.Accessible, null, Modifier.size(18.dp)) },
    )
    if (z.ubicacion.cuentaPasos && !permiso && Build.VERSION.SDK_INT >= 29)
        BotonBorde(
            txt(R.string.ruta_avanzar_solo_al_caminar),
            Icons.AutoMirrored.Rounded.DirectionsWalk,
            Modifier.fillMaxWidth(),
        ) {
            pedir.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        }
}

@Composable
private fun TodosLosPasos(m: RutaModelo, e: RutaModelo.Lista) = Column {
    e.ruta?.pasos?.forEachIndexed { i, p ->
        val aqui = i == m.paso
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (aqui) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                .clickable { m.irA(i) }
                .semantics { selected = aqui }
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(p.giro.icono(), null, tint = MaterialTheme.colorScheme.primary)
            Column {
                Text(e.textos?.completa(p).orEmpty(), style = MaterialTheme.typography.titleSmall)
                val d = e.textos?.detalle(p).orEmpty()
                if (d.isNotEmpty() && !p.cambiaPiso)
                    Text(
                        d,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
            }
        }
    }
}

@Composable
private fun Aproximada(e: RutaModelo.Lista) {
    if (e.mall.porId[e.destino.localId]?.conf == 1)
        Dato(txt(R.string.ruta_ubicacion_aproximada_en_este_piso), Icons.Rounded.Info)
}

@Composable
private fun SinCamino(z: Piezas) {
    val prefs by z.ajustes.valor.collectAsStateWithLifecycle()
    if (prefs.accesible)
        BotonSol(txt(R.string.ruta_permitir_escaleras), modifier = Modifier.fillMaxWidth()) {
            z.ajustes.cambia { it.copy(accesible = false) }
        }
    else Text(txt(R.string.ruta_prueba_saliendo_desde_otro_lugar), style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun Llegada(m: RutaModelo, e: RutaModelo.Lista, nav: NavHostController) {
    val oferta by m.oferta.collectAsStateWithLifecycle()
    val l = e.mall.porId[e.destino.localId]
    Aproximada(e)
    oferta?.let { o ->
        if (l != null) TarjetaPromo(o, l, null, Modifier.fillMaxWidth()) { nav.navigate("local/${l.id}") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (l != null)
            BotonBorde(txt(R.string.comun_ver_local), modifier = Modifier.weight(1f)) {
                m.terminar()
                nav.navigate("local/${l.id}") { popUpTo("ruta/{id}") { inclusive = true } }
            }
        BotonSol(txt(R.string.comun_terminar), modifier = Modifier.weight(1.3f).testTag("terminar")) {
            m.terminar()
            nav.popBackStack()
        }
    }
}
