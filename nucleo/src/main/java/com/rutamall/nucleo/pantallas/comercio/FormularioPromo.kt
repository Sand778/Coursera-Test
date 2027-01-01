package com.rutamall.nucleo.pantallas.comercio

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.datos.nuevoId
import com.rutamall.nucleo.pantallas.local.aCentavos
import com.rutamall.nucleo.pantallas.ofertas.TarjetaPromo
import com.rutamall.nucleo.pantallas.ofertas.termina
import com.rutamall.nucleo.puntos.enDolares
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.LocalReloj
import java.time.LocalDate
import kotlin.math.min
import kotlinx.coroutines.flow.take

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FormularioPromo(
    c: Comercio,
    l: Local,
    b: MisOfertasModelo.Borrador,
    cerrar: () -> Unit,
    listo: (Promo) -> Unit,
) {
    val base = b.base
    val reloj = LocalReloj.current
    var tipo by rememberSaveable { mutableStateOf(base?.tipo ?: "PORCENTAJE") }
    var valor by rememberSaveable { mutableStateOf(base?.escrito().orEmpty()) }
    var titulo by rememberSaveable { mutableStateOf(base?.titulo.orEmpty()) }
    var det by rememberSaveable { mutableStateOf(base?.detalle.orEmpty()) }
    var min by rememberSaveable { mutableStateOf(base?.minimo?.takeIf { it > 0 }?.let(::enDolares).orEmpty()) }
    var dias by rememberSaveable { mutableIntStateOf(if (b.cambia) SIN_CAMBIO else 7) }
    val v =
        when (tipo) {
            "PORCENTAJE" -> valor.toLongOrNull()?.takeIf { it in 1..90 }
            "MONTO" -> aCentavos(valor)
            else -> 0L
        }
    val hasta =
        if (dias == SIN_CAMBIO && base != null) base.hasta
        else LocalDate.now(reloj).plusDays(dias.toLong()).atStartOfDay(ZONA_PANAMA).toInstant().toEpochMilli() - 1000
    val nueva =
        Promo(
            base?.id?.takeIf { b.cambia } ?: remember { nuevoId() },
            c.localId,
            c.mallId,
            titulo.trim(),
            det.trim(),
            tipo,
            v ?: 0,
            aCentavos(min) ?: 0,
            base?.desde?.takeIf { b.cambia } ?: reloj.millis(),
            hasta,
            true,
            c.usuarioId,
        )
    val ancho = Modifier.fillMaxWidth()
    Surface(
        Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                txt(if (b.cambia) R.string.comercio_editar_oferta else R.string.comercio_nueva_oferta),
                style = MaterialTheme.typography.titleLarge,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                        "PORCENTAJE" to txt(R.string.comercio_porcentaje_menos),
                        "MONTO" to txt(R.string.comercio_dolares_menos),
                        "DOS_POR_UNO" to "2x1",
                        "REGALO" to txt(R.string.comercio_regalo),
                    )
                    .forEach { (k, t) -> FilterChip(tipo == k, { tipo = k }, { Text(t) }) }
            }
            if (tipo == "PORCENTAJE" || tipo == "MONTO")
                OutlinedTextField(
                    valor,
                    { valor = it.take(7) },
                    ancho.testTag("promo-valor"),
                    label = {
                        Text(
                            if (tipo == "MONTO") txt(R.string.comercio_descuento_en_dolares)
                            else txt(R.string.comercio_porcentaje_1_a_90)
                        )
                    },
                    singleLine = true,
                    isError = valor.isNotEmpty() && v == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            OutlinedTextField(
                titulo,
                { titulo = it.take(60) },
                ancho.testTag("promo-titulo"),
                label = { Text(txt(R.string.comercio_titulo)) },
                placeholder = { Text(txt(R.string.comercio_15_en_todos_los_tacos)) },
                singleLine = true,
            )
            OutlinedTextField(
                det,
                { det = it.take(240) },
                ancho,
                label = { Text(txt(R.string.comercio_condiciones_opcional)) },
                minLines = 2,
            )
            OutlinedTextField(
                min,
                { min = it.take(8) },
                ancho,
                label = { Text(txt(R.string.comercio_compra_minima_opcional)) },
                prefix = { Text("$") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            Text(txt(R.string.comercio_duracion), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOfNotNull(
                        base?.takeIf { b.cambia }?.let { SIN_CAMBIO to termina(it.hasta, LocalDate.now(reloj)) },
                        1 to txt(R.string.comercio_hoy),
                        7 to txt(R.string.comercio_1_semana),
                        14 to txt(R.string.comercio_2_semanas),
                        30 to txt(R.string.comercio_1_mes),
                    )
                    .forEach { (k, t) -> FilterChip(dias == k, { dias = k }, { Text(t) }) }
            }
            val lista = v != null && titulo.isNotBlank()
            if (lista) {
                Text(txt(R.string.comercio_asi_se_vera), style = MaterialTheme.typography.titleSmall)
                TarjetaPromo(nueva, l, null, ancho.testTag("vista-previa"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(cerrar, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(txt(R.string.comun_cancelar)) }
                BotonSol(
                    txt(if (b.cambia) R.string.comun_guardar else R.string.comun_publicar),
                    Icons.Rounded.Check,
                    Modifier.weight(1.4f).testTag("promo-publicar"),
                    lista,
                ) {
                    listo(nueva)
                }
            }
        }
    }
}

/** El descuento como se escribió. */
private fun Promo.escrito() =
    when (tipo) {
        "PORCENTAJE" -> "$valor"
        "MONTO" -> enDolares(valor)
        else -> ""
    }

/** Al editar, la oferta termina el mismo día salvo que se elija otra duración. */
private const val SIN_CAMBIO = -1
