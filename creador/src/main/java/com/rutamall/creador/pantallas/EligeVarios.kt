package com.rutamall.creador.pantallas

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import com.rutamall.creador.pantallas.comercial.titulo
import com.rutamall.nucleo.datos.Buscador
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.ui.comun.BotonBorde

/** Escoger varios locales. Se guardan separados por comas; ninguno significa todo el mall. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EligeVarios(titulo: String, mall: Mall, locales: String, cambia: (String) -> Unit) {
    var abre by remember { mutableStateOf(false) }
    val puestos = locales.split(',').filter { it.isNotEmpty() }
    val cuantos =
        when (puestos.size) {
            0 -> "todo ${mall.short}"
            1 -> mall.porId[puestos.first()]?.name ?: "1 local"
            else -> "${puestos.size} locales"
        }
    BotonBorde(
        "$titulo ${cuantos.replaceFirstChar { it.uppercase() }}",
        Icons.Rounded.Storefront,
        Modifier.fillMaxWidth(),
    ) {
        abre = true
    }
    if (!abre) return
    ModalBottomSheet({ abre = false }, sheetState = rememberModalBottomSheetState(true)) {
        var texto by remember { mutableStateOf("") }
        val buscador = remember(mall) { Buscador(mall.locales) }
        val l =
            remember(texto, buscador) {
                if (texto.isBlank()) mall.locales.sortedByDescending { it.id in puestos }
                else buscador.buscar(texto, limite = 60)
            }
        Column(Modifier.fillMaxHeight(.86f).imePadding()) {
            Campo("Buscar en ${mall.short}", texto, Modifier.padding(horizontal = 16.dp)) { texto = it }
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Aplica en: $cuantos", Modifier.weight(1f))
                TextButton({ cambia("") }, enabled = puestos.isNotEmpty()) { Text("Todo el mall") }
                TextButton({ abre = false }) { Text("Listo") }
            }
            LazyColumn {
                items(l, { it.id }) { s ->
                    val esta = s.id in puestos
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(esta, role = Role.Checkbox) {
                                cambia((if (esta) puestos - s.id else puestos + s.id).joinToString(","))
                            }
                            .padding(horizontal = 16.dp)
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(esta, null)
                        Text(s.name, Modifier.padding(start = 12.dp))
                    }
                }
            }
        }
    }
}
