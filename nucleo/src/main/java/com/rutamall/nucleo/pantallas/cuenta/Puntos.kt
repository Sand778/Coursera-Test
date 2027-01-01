package com.rutamall.nucleo.pantallas.cuenta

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
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.pantallas.comercio.*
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
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.*

internal val FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("d 'de' MMMM", java.util.Locale("es"))
internal val FECHA_ANIO: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale("es"))

@Composable
fun PantallaPuntos(e: Estado, nav: NavHostController) {
    val puntos by e.puntos.collectAsStateWithLifecycle()
    val mov by e.movimientos.collectAsStateWithLifecycle()
    val cupones by e.cupones.collectAsStateWithLifecycle()
    val canjes by e.canjes.collectAsStateWithLifecycle()
    val facturas by e.facturas.collectAsStateWithLifecycle()
    val u by e.usuario.collectAsStateWithLifecycle()
    LaunchedEffect(u?.id) { u?.let { runCatching { e.z.programa.ponerAlDia(it.id) } } }
    var canjea by remember { mutableStateOf(false) }
    var ayuda by remember { mutableStateOf(false) }
    val hoy = e.z.programa.hoy()
    val ahora = System.currentTimeMillis()
    val bloque = e.regla.puntosPorDolarDescuento.toLong()
    val dias = ChronoUnit.DAYS.between(hoy, LocalDate.of(hoy.year + 1, 1, 1))
    val claros = canjes.filter { it.estado == "ACTIVO" && it.vence > ahora }
    val vivos = cupones.filter { it.usado == null && LocalDate.parse(it.vence) >= hoy }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                    .background(Tono.Sol)
                    .mola(listOf(Tono.Coral, Tono.Tinta, Tono.Turquesa), 8.dp)
                    .statusBarsPadding()
                    .padding(20.dp)
            ) {
                CompositionLocalProvider(LocalContentColor provides Tono.Tinta) {
                    Text("Tus puntos", style = MaterialTheme.typography.titleMedium)
                    Text(
                        miles(contando(puntos)),
                        style = MaterialTheme.typography.displayLarge,
                        modifier = Modifier.testTag("saldo"),
                    )
                    Text(
                        "= ${dolares(Puntos.descuentoCentavos(puntos, e.regla))} de descuento",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    val resto = puntos % bloque
                    LinearProgressIndicator(
                        { resto / bloque.toFloat() },
                        Modifier.padding(top = 16.dp).fillMaxWidth().height(10.dp).clip(CircleShape),
                        color = Tono.Tinta,
                        trackColor = Color.White.copy(alpha = .6f),
                        drawStopIndicator = {},
                    )
                    Text(
                        "Te faltan ${miles(bloque - resto)} puntos para tu próximo dólar",
                        Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            { nav.navigate("factura") },
                            Modifier.weight(1f).heightIn(min = 52.dp).testTag("registrar"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(Tono.Tinta, Color.White),
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Factura")
                        }
                        Button(
                            { canjea = true },
                            Modifier.weight(1f).heightIn(min = 52.dp),
                            enabled = puntos >= bloque,
                            shape = RoundedCornerShape(16.dp),
                            colors =
                                ButtonDefaults.buttonColors(
                                    Color.White,
                                    Tono.Tinta,
                                    Color.White.copy(alpha = .55f),
                                    Tono.Tinta.copy(alpha = .6f),
                                ),
                        ) {
                            Icon(Icons.Rounded.Redeem, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Canjear")
                        }
                    }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (dias == 1L) "Se reinician mañana, 1 de enero. Lo que sobre se vuelve cupón."
                    else "Se reinician en $dias días, el 1 de enero. Lo que sobre se vuelve cupón.",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton({ ayuda = true }) { Text("Cómo funciona") }
            }
        }
        if (claros.isNotEmpty()) {
            item { Seccion("Códigos listos para usar") }
            items(claros, key = { it.id }) { c ->
                Surface(
                    { nav.navigate("codigo/${c.id}") },
                    Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = Tono.Turquesa,
                    contentColor = Tono.Tinta,
                ) {
                    Row(
                        Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.QrCode2, null, Modifier.size(34.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.titulo, style = MaterialTheme.typography.titleMedium)
                            Text(c.codigo, style = MaterialTheme.typography.bodyMedium)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                    }
                }
            }
        }
        if (vivos.isNotEmpty()) {
            item { Seccion("Tus cupones") }
            items(vivos, key = { it.id }) { c ->
                Surface(
                    {
                        e.hacer {
                            val k = e.z.programa.usarCupon(u!!.id, c.id)
                            nav.navigate("codigo/${k.id}")
                        }
                    },
                    Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = Tono.Coral,
                    contentColor = Tono.Tinta,
                ) {
                    Row(
                        Modifier.mola(listOf(Color.White), 4.dp, .35f).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${c.porcentaje} %", style = MaterialTheme.typography.displaySmall)
                        Column(Modifier.padding(start = 16.dp).weight(1f)) {
                            Text(
                                "de descuento" + c.topeCentavos?.let { ", hasta ${dolaresCortos(it)}" }.orEmpty(),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "Por tus puntos de ${c.anio}. Vence el ${LocalDate.parse(c.vence).format(FECHA)}.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
        if (facturas.isNotEmpty()) {
            item { Seccion("Facturas") }
            items(facturas.take(20), key = { it.id }) { f ->
                Row(
                    Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Redondel(
                        Icons.Rounded.Receipt,
                        when (f.estado) {
                            "APROBADA" -> Tono.Turquesa
                            "REVISION" -> Tono.Sol
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            f.comercio,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            LocalDate.parse(f.fecha).format(FECHA_ANIO) +
                                when (f.estado) {
                                    "REVISION" -> " · en revisión. ${f.motivo}"
                                    "RECHAZADA" -> " · rechazada. ${f.motivo}"
                                    else -> ""
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(dolares(f.centavos), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        if (mov.isNotEmpty()) {
            item { Seccion("Movimientos") }
            items(mov.take(60), key = { it.id }) { m ->
                Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            when (m.tipo) {
                                "COMPRA" -> "Compra en ${m.detalle}"
                                "DEVOLUCION" -> "Puntos devueltos"
                                "CANJE" -> "Canje"
                                "CIERRE" -> "Cierre de año"
                                else -> m.tipo
                            },
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            LocalDateTime.parse(m.fecha).format(FECHA_ANIO) +
                                if (m.tipo == "COMPRA") "" else " · ${m.detalle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        (if (m.puntos > 0) "+" else "") + miles(m.puntos),
                        style = MaterialTheme.typography.titleMedium,
                        color =
                            if (m.puntos > 0) MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else
            item {
                Vacio(
                    Icons.Rounded.ReceiptLong,
                    "Gana puntos con tu primera factura",
                    "Tómale una foto al recibo. " + ejemploCompra(e.regla),
                )
            }
    }
    if (canjea) {
        val max = Puntos.canjeables(puntos, e.regla)
        var n by remember { mutableFloatStateOf(max.toFloat()) }
        val elegidos = (n / bloque).toLong().coerceAtLeast(1) * bloque
        AlertDialog(
            { canjea = false },
            title = { Text("Canjear puntos") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        dolares(Puntos.descuentoCentavos(elegidos, e.regla)),
                        style = MaterialTheme.typography.displayMedium,
                    )
                    Text("${miles(elegidos)} puntos", style = MaterialTheme.typography.bodyLarge)
                    if (max > bloque)
                        Slider(
                            n,
                            { n = it },
                            valueRange = bloque.toFloat()..max.toFloat(),
                            steps = ((max / bloque).toInt() - 2).coerceIn(0, 60),
                        )
                    Text(
                        "Te damos un código para mostrar en caja en un local aliado. " +
                            "Dura 24 horas; si no lo usas, recuperas los puntos.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                TextButton({
                    canjea = false
                    e.hacer {
                        val k = e.z.programa.canjearPuntos(u!!.id, elegidos)
                        nav.navigate("codigo/${k.id}")
                    }
                }) {
                    Text("Crear código")
                }
            },
            dismissButton = { TextButton({ canjea = false }) { Text("Cancelar") } },
        )
    }
    if (ayuda)
        AlertDialog(
            { ayuda = false },
            title = { Text("Cómo funcionan los puntos") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(
                            "Compra y registra la foto de tu factura. Tienes 30 días.",
                            ejemploCompra(e.regla),
                            "${miles(bloque)} puntos = $1 de descuento en los locales aliados.",
                            "El 1 de enero los puntos vuelven a cero.",
                            ejemploCupon(e.regla),
                            "Los cupones se usan hasta el 30 de abril.",
                        )
                        .forEachIndexed { i, t ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Insignia("${i + 1}", Tono.Sol)
                                Text(t, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                }
            },
            confirmButton = { TextButton({ ayuda = false }) { Text("Entendido") } },
        )
}

private fun ejemploCompra(r: ReglaPuntos): String {
    val compra = 10_000L
    val p = Puntos.porCompra(compra, r)
    return "Cada dólar suma ${r.puntosPorDolar} puntos. Una compra de ${dolaresCortos(compra)} " +
        "te da ${miles(p)}, que valen ${dolaresCortos(Puntos.descuentoCentavos(p, r))}."
}

private fun ejemploCupon(r: ReglaPuntos): String {
    val sobran = 5L * r.puntosPorDolarDescuento
    val c = Puntos.cupones(sobran, r).first()
    return "Lo que no usaste se vuelve cupón: ${miles(sobran)} puntos dan uno de " +
        Programa.tituloCupon(c.porcentaje, c.topeCentavos) +
        "."
}
