package com.rutamall.creador.pantallas.malls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.datos.Repasado
import com.rutamall.creador.pantallas.Campo
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.Servicio
import com.rutamall.nucleo.datos.normalizado
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.donde
import com.rutamall.nucleo.ui.comun.iconoServicio

/** Lo que se puede hacer con lo que está elegido en el plano. */
@Composable
internal fun Panel(m: EditorModelo, r: Repasado, nav: NavHostController, salir: () -> Unit) =
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val c = m.colocando
            val l = m.elegido?.let { r.mall.porId[it] }
            val s = m.servicio
            when {
                m.llenando && c == Colocar.NuevoLocal -> LocalNuevo(m, r, nav)
                m.llenando && c is Colocar.NuevoServicio -> ServicioNuevo(m, r.mall, c.tipo)
                c != null -> Colocando(m, r.mall, c, salir)
                m.agregando -> Agregar(m)
                l != null -> DelLocal(m, r.mall, l, nav)
                s != null -> DelServicio(m, r.mall, s)
                else -> Text("Toca un local o un servicio para cambiarlo.", style = MaterialTheme.typography.bodyLarge)
            }
        }
    }

@Composable
private fun Dos(no: String, si: String, activo: Boolean = true, alNo: () -> Unit, alSi: () -> Unit) =
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BotonBorde(no, modifier = Modifier.weight(1f), alTocar = alNo)
        BotonSol(si, modifier = Modifier.weight(1f), activo = activo, alTocar = alSi)
    }

@Composable
private fun Colocando(m: EditorModelo, mall: Mall, c: Colocar, salir: () -> Unit) {
    val que =
        when (c) {
            is Colocar.MueveLocal -> c.nombre
            is Colocar.MueveServicio -> c.s.name
            Colocar.NuevoLocal -> "el local nuevo"
            is Colocar.NuevoServicio -> c.tipo.nombre.lowercase()
        }
    Text(
        if (m.pin == null) "Toca en el plano dónde va $que." else "Arrastra el pin hasta $que, o toca el lugar.",
        style = MaterialTheme.typography.titleMedium,
    )
    Text("${mall.nombrePiso(m.piso)}. Cambia de piso con los botones de la derecha.")
    Dos(
        "Cancelar",
        "Es aquí",
        m.pin != null,
        {
            m.cancela()
            if (c is Colocar.MueveLocal) salir()
        },
    ) {
        m.esAqui(mall, salir)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Agregar(m: EditorModelo) {
    Text("¿Qué falta en el mapa?", style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(
            { m.empieza(Colocar.NuevoLocal) },
            { Text("Un local") },
            leadingIcon = { Icon(Icons.Rounded.Storefront, null) },
        )
        TipoServicio.entries.forEach { s ->
            AssistChip(
                { m.empieza(Colocar.NuevoServicio(s)) },
                { Text(s.nombre) },
                leadingIcon = { Icon(iconoServicio(s.clave), null) },
            )
        }
    }
}

@Composable
private fun DelLocal(m: EditorModelo, mall: Mall, l: Local, nav: NavHostController) {
    Text(l.name, style = MaterialTheme.typography.titleLarge)
    Text(l.donde(mall), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Dos("Ver la ficha", "Mover", alNo = { nav.navigate("ficha/${mall.id}/${l.id}") }) {
        m.empieza(Colocar.MueveLocal(l.id, l.name), Punto(l.x, l.y))
    }
}

@Composable
private fun DelServicio(m: EditorModelo, mall: Mall, s: Servicio) {
    Text(s.name, style = MaterialTheme.typography.titleLarge)
    Text(
        mall.nombrePiso(s.piso) + if (s.conf == 4) " · verificado en sitio" else " · falta comprobarlo",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Dos("Quitar", "Mover", alNo = { m.quita(s) }) { m.empieza(Colocar.MueveServicio(s), Punto(s.x, s.y)) }
}

@Composable
private fun LocalNuevo(m: EditorModelo, r: Repasado, nav: NavHostController) {
    var nombre by rememberSaveable { mutableStateOf("") }
    var cat by rememberSaveable { mutableStateOf("") }
    val repetido = r.mall.locales.any { it.piso == m.piso && it.name.normalizado() == nombre.normalizado() }
    Campo("Nombre del local", nombre, ayuda = if (repetido) "Ya hay uno con ese nombre en este piso." else null) {
        nombre = it.take(60)
    }
    EligeCategoria(cat) { cat = it }
    Dos("Cancelar", "Agregar", nombre.isNotBlank() && cat.isNotEmpty() && !repetido, m::cancela) {
        m.crea(r, nombre.trim(), cat) { m.elegido?.let { nav.navigate("ficha/${r.mall.id}/$it") } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServicioNuevo(m: EditorModelo, mall: Mall, tipo: TipoServicio) {
    var nombre by rememberSaveable { mutableStateOf(tipo.nombre) }
    var pisos by rememberSaveable { mutableStateOf(listOf(m.piso)) }
    Campo("Nombre", nombre) { nombre = it.take(60) }
    if (tipo.variosPisos) {
        Text("¿En qué pisos para?", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            mall.pisos.forEach { p ->
                FilterChip(
                    p.id in pisos,
                    { pisos = if (p.id in pisos) pisos - p.id else (pisos + p.id).sorted() },
                    { Text(p.name) },
                )
            }
        }
    }
    Dos("Cancelar", "Agregar", pisos.size > (if (tipo.variosPisos) 1 else 0), m::cancela) {
        m.crea(tipo, nombre, pisos)
    }
}
