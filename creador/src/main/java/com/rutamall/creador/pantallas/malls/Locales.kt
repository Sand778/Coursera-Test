package com.rutamall.creador.pantallas.malls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.datos.Repasado
import com.rutamall.creador.pantallas.Campo
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.normalizado
import com.rutamall.nucleo.ui.comun.FilaLocal

internal enum class Filtro(val nombre: String) {
    TODOS("Todos"),
    APROXIMADOS("Aproximados"),
    SIN_CATEGORIA("Sin categoría"),
    CAMBIADOS("Con cambios"),
    CERRADOS("Cerrados"),
}

/** Los cerrados ya no salen en el mapa, pero aquí se pueden volver a abrir. */
internal fun Repasado.filtra(f: Filtro, texto: String): List<Local> {
    val cerrados = base.locales.filter { cambios[it.id]?.cerrado == true }
    val claves = Categoria.entries.map { it.clave }.toSet()
    val l =
        when (f) {
            Filtro.TODOS -> mall.locales
            Filtro.APROXIMADOS -> mall.locales.filter { it.conf == 1 }
            Filtro.SIN_CATEGORIA -> mall.locales.filter { it.cat !in claves }
            Filtro.CAMBIADOS -> mall.locales.filter { it.id in cambios }
            Filtro.CERRADOS -> cerrados
        }
    val b = texto.normalizado()
    return if (b.isEmpty()) l else l.filter { b in it.name.normalizado() || b == it.unit.normalizado() }
}

@Composable
fun PantallaLocales(t: Taller, nav: NavHostController, mallId: String) {
    val m = modeloDe { MallModelo(t, mallId) }
    val r = m.repasado.collectAsStateWithLifecycle().value ?: return
    var texto by rememberSaveable { mutableStateOf("") }
    var filtro by rememberSaveable { mutableStateOf(Filtro.TODOS) }
    val l = remember(r, filtro, texto) { r.filtra(filtro, texto) }
    Hoja(
        "Locales de ${r.mall.short}",
        { nav.popBackStack() },
        {
            TextButton({ nav.navigate("editor/$mallId?nuevo=si") }) { Text("Abrió uno", color = Color.White) }
        },
    ) {
        item {
            Campo("Buscar por nombre o número", texto, Modifier.padding(horizontal = 16.dp)) { texto = it }
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(Filtro.entries.filter { it == Filtro.TODOS || r.filtra(it, "").isNotEmpty() }) { f ->
                    FilterChip(filtro == f, { filtro = f }, { Text(f.nombre) })
                }
            }
        }
        if (l.isEmpty()) item { Nota("No hay locales así.") }
        items(l, { it.id }) { s ->
            FilaLocal(
                s,
                r.mall,
                extra = estado(r, s),
                alTocar = { nav.navigate("ficha/$mallId/${s.id}") },
            )
        }
    }
}

internal fun estado(r: Repasado, l: Local): String? {
    val c = r.cambios[l.id]
    return when {
        c?.cerrado == true -> "Cerrado"
        c?.nuevo == true -> "Nuevo"
        l.conf == 4 -> "Verificado en sitio"
        l.conf == 1 -> "Posición aproximada"
        else -> null
    }
}
