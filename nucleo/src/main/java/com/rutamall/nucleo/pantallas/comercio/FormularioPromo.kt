package com.rutamall.nucleo.pantallas.comercio

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.pantallas.cuenta.*
import com.rutamall.nucleo.pantallas.inicio.*
import com.rutamall.nucleo.pantallas.local.*
import com.rutamall.nucleo.pantallas.mapa.*
import com.rutamall.nucleo.pantallas.ofertas.*
import com.rutamall.nucleo.pantallas.ruta.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*
import java.time.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FormularioPromo(c: Comercio, u: String, cerrar: () -> Unit, listo: (Promo) -> Unit) {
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
            Text("Nueva promoción", style = MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("PORCENTAJE" to "% menos", "MONTO" to "$ menos", "DOS_POR_UNO" to "2x1", "REGALO" to "Regalo")
                    .forEach { (k, t) -> FilterChip(tipo == k, { tipo = k }, { Text(t) }) }
            }
            if (tipo == "PORCENTAJE" || tipo == "MONTO")
                OutlinedTextField(
                    valor,
                    { valor = it.take(7) },
                    ancho.testTag("promo-valor"),
                    label = { Text(if (tipo == "MONTO") "Descuento en dólares" else "Porcentaje (1 a 90)") },
                    singleLine = true,
                    isError = valor.isNotEmpty() && v == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            OutlinedTextField(
                titulo,
                { titulo = it.take(60) },
                ancho.testTag("promo-titulo"),
                label = { Text("Título") },
                placeholder = { Text("15 % en todos los tacos") },
                singleLine = true,
            )
            OutlinedTextField(
                det,
                { det = it.take(240) },
                ancho,
                label = { Text("Condiciones (opcional)") },
                minLines = 2,
            )
            OutlinedTextField(
                min,
                { min = it.take(8) },
                ancho,
                label = { Text("Compra mínima (opcional)") },
                prefix = { Text("$") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            Text("Duración", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1 to "Hoy", 7 to "1 semana", 14 to "2 semanas", 30 to "1 mes").forEach { (k, t) ->
                    FilterChip(dias == k, { dias = k }, { Text(t) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(cerrar, Modifier.weight(1f).heightIn(min = 52.dp)) { Text("Cancelar") }
                BotonSol(
                    "Publicar",
                    Icons.Rounded.Check,
                    Modifier.weight(1.4f).testTag("promo-publicar"),
                    v != null && titulo.isNotBlank(),
                ) {
                    val hoy = LocalDate.now(ZONA_PANAMA)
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
                            System.currentTimeMillis(),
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
