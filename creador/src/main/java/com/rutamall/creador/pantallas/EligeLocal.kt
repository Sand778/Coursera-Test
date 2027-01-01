package com.rutamall.creador.pantallas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.datos.Buscador
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.ResumenMall
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.FilaLocal

/** Escoger el mall con un toque. */
@Composable
fun EligeMall(malls: List<ResumenMall>, actual: String, elige: (String) -> Unit) =
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(malls, { it.id }) { FilterChip(actual == it.id, { elige(it.id) }, { Text(it.name) }) }
    }

/** Botón que abre el buscador de locales de un mall. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EligeLocal(titulo: String, mall: Mall, actual: Local?, modifier: Modifier = Modifier, elige: (Local) -> Unit) {
    var abre by remember { mutableStateOf(false) }
    BotonBorde(actual?.let { "$titulo: ${it.name}" } ?: titulo, Icons.Rounded.Storefront, modifier.fillMaxWidth()) {
        abre = true
    }
    if (abre)
        ModalBottomSheet({ abre = false }, sheetState = rememberModalBottomSheetState(true)) {
            var texto by remember { mutableStateOf("") }
            val buscador = remember(mall) { Buscador(mall.locales) }
            val l = remember(texto, buscador) { buscador.buscar(texto, limite = 60) }
            Column(Modifier.fillMaxHeight(.86f).imePadding()) {
                Campo("Buscar en ${mall.short}", texto, Modifier.padding(horizontal = 16.dp)) { texto = it }
                LazyColumn {
                    items(l, { it.id }) { s ->
                        FilaLocal(
                            s,
                            mall,
                            alTocar = {
                                elige(s)
                                abre = false
                            },
                        )
                    }
                }
            }
        }
}
