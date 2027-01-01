package com.rutamall.nucleo.pantallas.local

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OutlinedFlag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.R
import com.rutamall.nucleo.textos.txt

/** Lo que la persona quiere reportar. */
data class Reportado(val tipo: String, val ref: String)

@Composable
internal fun BotonReportar(alTocar: () -> Unit) =
    IconButton(alTocar) {
        Icon(
            Icons.Rounded.OutlinedFlag,
            txt(R.string.local_reportar),
            Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

/** Solo avisa al equipo: nada se borra hasta que alguien lo revise. */
@Composable
internal fun DialogoReportar(cerrar: () -> Unit, enviar: (String) -> Unit) =
    AlertDialog(
        cerrar,
        title = { Text(txt(R.string.local_reportar_titulo)) },
        text = {
            Column {
                listOf(
                        R.string.local_reporte_ofensivo,
                        R.string.local_reporte_falso,
                        R.string.local_reporte_publicidad,
                        R.string.local_reporte_otro,
                    )
                    .forEach { r ->
                        TextButton({ enviar(txt(r)) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(txt(r), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
                        }
                    }
            }
        },
        confirmButton = { TextButton(cerrar) { Text(txt(R.string.comun_cancelar)) } },
    )
