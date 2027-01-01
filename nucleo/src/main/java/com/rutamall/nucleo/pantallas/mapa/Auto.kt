package com.rutamall.nucleo.pantallas.mapa

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material3.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Estacionado
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.Servicio
import com.rutamall.nucleo.datos.hora
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.LocalReloj
import com.rutamall.nucleo.ui.comun.Presentado
import com.rutamall.nucleo.ui.comun.hace
import kotlin.math.min
import kotlinx.coroutines.flow.take

/** Dónde quedó el auto y cómo volver a él. */
@Composable
fun PantallaAuto(z: Piezas, nav: NavHostController) {
    val prefs by z.ajustes.valor.collectAsStateWithLifecycle()
    val ab by z.malls.abierto.collectAsStateWithLifecycle()
    val man by z.mapas.manifiesto.collectAsStateWithLifecycle()
    var cambiar by rememberSaveable { mutableStateOf(false) }
    val m = ab?.mall ?: return
    val e = prefs.estacionado
    val cerrar: () -> Unit = { nav.popBackStack() }
    Column(Modifier.fillMaxSize().imePadding()) {
        Encabezado(txt(R.string.comun_mi_auto), cerrar)
        val vitrina by z.vitrina.collectAsStateWithLifecycle()
        Presentado(z, vitrina.presentaServicio("auto"), Modifier.padding(top = 10.dp))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (e != null && !cambiar)
                AutoGuardado(
                    e,
                    m,
                    man.malls.firstOrNull { it.id == e.mallId }?.name.orEmpty(),
                    ir = {
                        cerrar()
                        if (e.mallId == m.id) nav.navigate("ruta/auto") else z.malls.abrir(e.mallId)
                    },
                    cambiar = { cambiar = true },
                    olvidar = {
                        z.malls.olvidarAuto()
                        cerrar()
                    },
                )
            else
                GuardarAuto(m, e?.nota.orEmpty()) { s, nota ->
                    z.malls.estacionar(Punto(s.x, s.y), s.piso, nota)
                    z.puente.avisa(txt(R.string.mapa_guardamos_donde_dejaste_el_auto))
                    cerrar()
                }
        }
    }
}

@Composable
private fun AutoGuardado(
    e: Estacionado,
    m: Mall,
    nombreMall: String,
    ir: () -> Unit,
    cambiar: () -> Unit,
    olvidar: () -> Unit,
) {
    val aqui = e.mallId == m.id
    val puerta =
        m.servicios
            .filter { aqui && it.kind == "exit" && it.piso == e.piso }
            .minByOrNull { Punto(it.x, it.y).distancia(Punto(e.x, e.y)) }
    Text(
        if (aqui) puerta?.name ?: m.nombrePiso(e.piso) else txt(R.string.mapa_esta_en, nombreMall),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineMedium,
    )
    if (e.nota.isNotEmpty()) Text(e.nota, style = MaterialTheme.typography.titleLarge)
    Text(
        txt(R.string.mapa_lo_guardaste, hace(e.hora, LocalReloj.current.millis())),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    BotonSol(
        if (aqui) txt(R.string.mapa_llevame_al_auto) else txt(R.string.mapa_abrir, nombreMall),
        Icons.Rounded.DirectionsCar,
        Modifier.fillMaxWidth(),
        alTocar = ir,
    )
    BotonBorde(txt(R.string.mapa_lo_movi), modifier = Modifier.fillMaxWidth(), alTocar = cambiar)
    TextButton(olvidar, Modifier.heightIn(min = 48.dp)) { Text(txt(R.string.mapa_olvidar_donde_esta)) }
}

@Composable
private fun GuardarAuto(m: Mall, antes: String, guardar: (Servicio, String) -> Unit) {
    val puertas = remember(m) { m.servicios.filter { it.kind == "exit" } }
    var i by rememberSaveable { mutableIntStateOf(0) }
    var nota by rememberSaveable { mutableStateOf(antes) }
    Text(
        txt(R.string.mapa_donde_dejaste_el_auto),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineMedium,
    )
    Text(txt(R.string.mapa_elige_la_entrada_mas_cercana), style = MaterialTheme.typography.bodyMedium)
    Column(Modifier.selectableGroup()) {
        puertas.forEachIndexed { k, s ->
            Row(
                Modifier.fillMaxWidth().selectable(i == k, role = Role.RadioButton) { i = k }.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(i == k, null)
                Spacer(Modifier.width(10.dp))
                Text(s.name, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    OutlinedTextField(
        nota,
        { nota = it.take(60) },
        Modifier.fillMaxWidth(),
        label = { Text(txt(R.string.mapa_nota_opcional)) },
        placeholder = { Text(txt(R.string.mapa_nivel_2_columna_c14)) },
        singleLine = true,
    )
    BotonSol(
        txt(R.string.comun_guardar),
        Icons.Rounded.Check,
        Modifier.fillMaxWidth().testTag("guardar-auto"),
        puertas.isNotEmpty(),
    ) {
        puertas.getOrNull(i)?.let { guardar(it, nota) }
    }
}
