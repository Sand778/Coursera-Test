package com.rutamall.nucleo.pantallas.inicio

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.ResumenMall
import com.rutamall.nucleo.textos.txt

/** Cambiar de mall, o pedirle a otra app de mapas el camino en auto. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HojaMalls(z: Piezas, cerrar: () -> Unit) {
    val man by z.mapas.manifiesto.collectAsStateWithLifecycle()
    val prefs by z.ajustes.valor.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    ModalBottomSheet(cerrar, sheetState = rememberModalBottomSheetState(true)) {
        LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
            item {
                Text(
                    txt(R.string.inicio_elige_el_mall),
                    Modifier.padding(start = 24.dp, bottom = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            items(man.malls, key = { it.id }) { m ->
                TarjetaMall(
                    m,
                    m.id == prefs.mallId,
                    fin = {
                        IconButton({
                            if (!llegarEnAuto(ctx, m)) z.puente.avisa(txt(R.string.inicio_no_hay_una_app_de))
                        }) {
                            Icon(Icons.Rounded.DirectionsCar, txt(R.string.inicio_llegar_en_auto_a, m.name))
                        }
                    },
                ) {
                    z.malls.abrir(m.id)
                    cerrar()
                }
            }
        }
    }
}

/** Devuelve falso si el teléfono no tiene con qué abrir el camino. */
internal fun llegarEnAuto(ctx: Context, m: ResumenMall): Boolean {
    val punto = "${m.lat},${m.lon}"
    val opciones =
        listOf(
            "geo:$punto?q=$punto(${Uri.encode(m.name)})",
            "https://www.google.com/maps/dir/?api=1&destination=$punto",
        )
    return opciones.any { u ->
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, u.toUri()))
            true
        } catch (e: ActivityNotFoundException) {
            Log.i("Inicio", "Sin app para $u", e)
            false
        }
    }
}
