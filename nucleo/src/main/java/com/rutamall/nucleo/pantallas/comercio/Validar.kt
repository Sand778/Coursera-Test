package com.rutamall.nucleo.pantallas.comercio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.R
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.LecturaQr
import com.rutamall.nucleo.ui.comun.mola
import com.rutamall.nucleo.ui.comun.rememberLectorQr
import com.rutamall.nucleo.ui.tema.Tono

/** Lo primero que ve el comercio: escribir o escanear el código del cliente. */
@Composable
internal fun ValidarCodigo(m: ComercioModelo, listo: Boolean, validar: () -> Unit) {
    val leer = rememberLectorQr { r ->
        when (r) {
            is LecturaQr.Leido -> m.escribe(r.texto)
            LecturaQr.SinCodigo -> m.error = txt(R.string.comercio_no_vimos_un_codigo_en)
            LecturaQr.SinCamara -> m.error = txt(R.string.comercio_no_encontramos_la_camara_escribe)
        }
    }
    val colores = coloresSobreTinta()
    Surface(
        Modifier.padding(20.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = Tono.Tinta,
        contentColor = Color.White,
    ) {
        Column(Modifier.mola(grosor = 5.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                txt(R.string.comercio_validar_codigo),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
            OutlinedTextField(
                m.codigo,
                m::escribe,
                Modifier.fillMaxWidth().testTag("campo-codigo"),
                placeholder = { Text("RM-XXXX-XXXX") },
                singleLine = true,
                colors = colores,
                shape = RoundedCornerShape(14.dp),
                trailingIcon = {
                    IconButton(leer) { Icon(Icons.Rounded.QrCodeScanner, txt(R.string.comercio_leer_codigo_qr)) }
                },
            )
            OutlinedTextField(
                m.compra,
                { m.compra = it.take(9) },
                Modifier.fillMaxWidth(),
                placeholder = { Text(txt(R.string.comercio_total_de_la_compra_opcional)) },
                prefix = { Text("$") },
                singleLine = true,
                colors = colores,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            BotonSol(
                txt(R.string.comercio_aplicar_descuento),
                Icons.Rounded.Check,
                Modifier.fillMaxWidth().testTag("validar"),
                m.codigo.length >= 8 && listo,
                validar,
            )
            m.resultado?.let {
                Text(
                    it,
                    Modifier.testTag("resultado").semantics { liveRegion = LiveRegionMode.Assertive },
                    color = Tono.Turquesa,
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            m.error?.let {
                Text(
                    it,
                    Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    color = Color(0xFFFFB3AC),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun coloresSobreTinta() =
    OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.White,
        unfocusedContainerColor = Color.White,
        focusedTextColor = Tono.Tinta,
        unfocusedTextColor = Tono.Tinta,
        focusedBorderColor = Tono.Sol,
        unfocusedBorderColor = Color.White,
        focusedPlaceholderColor = Color(0xFF4A5878),
        unfocusedPlaceholderColor = Color(0xFF4A5878),
        focusedTrailingIconColor = Tono.Tinta,
        unfocusedTrailingIconColor = Tono.Tinta,
        focusedPrefixColor = Tono.Tinta,
        unfocusedPrefixColor = Tono.Tinta,
    )
