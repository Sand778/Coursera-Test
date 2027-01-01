package com.rutamall.nucleo.pantallas.comercio

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.datos.nuevoId
import com.rutamall.nucleo.pantallas.local.aCentavos
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.LocalReloj
import java.time.LocalDate
import kotlin.math.min
import kotlinx.coroutines.flow.take

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FormularioPromo(c: Comercio, u: String, cerrar: () -> Unit, listo: (Promo) -> Unit) {
    val reloj = LocalReloj.current
    var tipo by rememberSaveable { mutableStateOf("PORCENTAJE") }
    var valor by rememberSaveable { mutableStateOf("") }
    var titulo by rememberSaveable { mutableStateOf("") }
    var det by rememberSaveable { mutableStateOf("") }
    var min by rememberSaveable { mutableStateOf("") }
    var dias by rememberSaveable { mutableIntStateOf(7) }
    val v =
        when (tipo) {
            "PORCENTAJE" -> valor.toLongOrNull()?.takeIf { it in 1..90 }
            "MONTO" -> aCentavos(valor)
            else -> 0L
        }
    val ancho = Modifier.fillMaxWidth()
    Surface(
        Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(txt(R.string.comercio_nueva_oferta), style = MaterialTheme.typography.titleLarge)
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
                listOf(
                        1 to txt(R.string.comercio_hoy),
                        7 to txt(R.string.comercio_1_semana),
                        14 to txt(R.string.comercio_2_semanas),
                        30 to txt(R.string.comercio_1_mes),
                    )
                    .forEach { (k, t) ->
                        FilterChip(dias == k, { dias = k }, { Text(t) })
                    }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(cerrar, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(txt(R.string.comun_cancelar)) }
                BotonSol(
                    txt(R.string.comun_publicar),
                    Icons.Rounded.Check,
                    Modifier.weight(1.4f).testTag("promo-publicar"),
                    v != null && titulo.isNotBlank(),
                ) {
                    val hoy = LocalDate.now(reloj)
                    listo(
                        Promo(
                            nuevoId(),
                            c.localId,
                            c.mallId,
                            titulo.trim(),
                            det.trim(),
                            tipo,
                            v!!,
                            aCentavos(min) ?: 0,
                            reloj.millis(),
                            hoy.plusDays(dias.toLong()).atStartOfDay(ZONA_PANAMA).toInstant().toEpochMilli() - 1000,
                            true,
                            u,
                        )
                    )
                }
            }
        }
    }
}
