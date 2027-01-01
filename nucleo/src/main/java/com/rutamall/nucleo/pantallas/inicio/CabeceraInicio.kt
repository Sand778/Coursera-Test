package com.rutamall.nucleo.pantallas.inicio

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.apertura
import com.rutamall.nucleo.rutas.Aqui
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.abrirAqui
import com.rutamall.nucleo.ui.comun.Cabecera
import com.rutamall.nucleo.ui.comun.CajaBuscar
import com.rutamall.nucleo.ui.comun.LecturaQr
import com.rutamall.nucleo.ui.comun.rememberLectorQr
import com.rutamall.nucleo.ui.tema.Tono
import java.time.ZonedDateTime
import kotlin.math.min
import kotlinx.coroutines.launch

@Composable
internal fun CabeceraInicio(
    z: Piezas,
    nav: NavHostController,
    mall: Mall?,
    origen: String?,
    conBuscador: Boolean,
    conQr: Boolean,
    elegir: () -> Unit,
) =
    Cabecera(anillos = 4) { // con más, los anillos pasarían por detrás del título
        Surface(
            elegir,
            Modifier.padding(start = 20.dp, end = 72.dp, top = 14.dp).testTag("elegir-mall"),
            shape = RoundedCornerShape(16.dp),
            color = Tono.Sol,
            contentColor = Tono.Tinta,
        ) {
            Row(
                Modifier.padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp).heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f, false)) {
                    Text(
                        mall?.name ?: txt(R.string.inicio_abriendo_el_mapa),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    apertura(mall?.hours.orEmpty(), ZonedDateTime.now(z.reloj))?.let {
                        Text(it.texto, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Icon(Icons.Rounded.ExpandMore, txt(R.string.inicio_cambiar_de_mall), Modifier.padding(start = 6.dp))
            }
        }
        Text(
            txt(R.string.inicio_a_donde_quieres_ir),
            Modifier.padding(horizontal = 20.dp).padding(top = 20.dp).semantics { heading() },
            style = MaterialTheme.typography.displayMedium,
        )
        origen?.let {
            Text(
                txt(R.string.inicio_estas_en, it),
                Modifier.padding(horizontal = 20.dp).padding(top = 8.dp).testTag("estas-en"),
                color = Tono.Sol,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        if (conBuscador)
            Row(
                Modifier.padding(horizontal = 20.dp).padding(top = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CajaBuscar(
                    txt(R.string.inicio_busca_una_tienda_o_un),
                    Color.White,
                    Tono.Tinta,
                    Modifier.weight(1f).testTag("buscar"),
                ) {
                    nav.navigate("buscar")
                }
                if (conQr) BotonQr(z, nav)
            }
        Spacer(Modifier.height(24.dp))
    }

/** Lee un letrero «Usted está aquí». Muchas cámaras no abren los códigos de la app: por eso también se leen aquí. */
@Composable
private fun BotonQr(z: Piezas, nav: NavHostController) {
    val alcance = rememberCoroutineScope()
    val leer = rememberLectorQr { r ->
        when (r) {
            LecturaQr.SinCamara -> z.puente.avisa(txt(R.string.inicio_no_encontramos_la_camara))
            LecturaQr.SinCodigo -> z.puente.avisa(txt(R.string.ruta_no_vimos_un_codigo_en))
            is LecturaQr.Leido ->
                when (val aqui = Aqui.de(r.texto)) {
                    null -> z.puente.avisa(txt(R.string.ruta_ese_codigo_no_es_de))
                    else -> alcance.launch { abrirAqui(z, nav, aqui) }
                }
        }
    }
    Surface(
        leer,
        Modifier.size(54.dp),
        shape = RoundedCornerShape(18.dp),
        color = Tono.Tinta2,
        contentColor = Tono.Sol,
    ) {
        Icon(Icons.Rounded.QrCodeScanner, txt(R.string.ruta_escanear_un_codigo_qr), Modifier.padding(13.dp))
    }
}
