package com.rutamall.nucleo.pantallas.comercio

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Factura
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.textos.txt

@Composable
internal fun FacturaDudosa(f: Factura, ver: () -> Unit, decidir: (Boolean) -> Unit) =
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(
            listOfNotNull(dolares(f.centavos), f.fecha, f.numero?.let { "Nº $it" }).joinToString(" · "),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            f.motivo,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row {
            TextButton(ver) { Text(txt(R.string.comercio_ver_foto)) }
            TextButton({ decidir(true) }) { Text(txt(R.string.comercio_aprobar)) }
            TextButton(
                { decidir(false) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text(txt(R.string.comercio_rechazar))
            }
        }
    }

@Composable
internal fun DialogoFactura(m: ComercioModelo, f: Factura, cerrar: () -> Unit) {
    val img by produceState<ImageBitmap?>(null, f.id) { value = m.foto(f) }
    AlertDialog(
        cerrar,
        { TextButton(cerrar) { Text(txt(R.string.comun_cerrar)) } },
        title = { Text(dolares(f.centavos)) },
        text = {
            val i = img
            if (i != null)
                Image(i, txt(R.string.comercio_foto_de_la_factura), Modifier.fillMaxWidth().heightIn(max = 480.dp))
            else Text(txt(R.string.comercio_cargando_la_foto))
        },
    )
}
