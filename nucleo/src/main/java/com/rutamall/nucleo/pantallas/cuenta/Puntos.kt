package com.rutamall.nucleo.pantallas.cuenta

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.datos.Cupon
import com.rutamall.nucleo.datos.Factura
import com.rutamall.nucleo.datos.Movimiento
import com.rutamall.nucleo.puntos.Programa
import com.rutamall.nucleo.puntos.Puntos
import com.rutamall.nucleo.puntos.ReglaPuntos
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.puntos.dolaresCortos
import com.rutamall.nucleo.puntos.miles
import com.rutamall.nucleo.ui.comun.Cabecera
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.Redondel
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.comun.contando
import com.rutamall.nucleo.ui.comun.mola
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.tema.Tono
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take

internal val FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("d 'de' MMMM", java.util.Locale("es"))
internal val FECHA_ANIO: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale("es"))

@Composable
fun PantallaPuntos(z: Piezas, nav: NavHostController) {
    val m = modelo { CuentaModelo(z) }
    val puntos by m.puntos.collectAsStateWithLifecycle()
    val movimientos by m.movimientos.collectAsStateWithLifecycle()
    val cupones by m.cupones.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { m.hacer { z.cuentas.id?.let { z.programa.ponerAlDia(it) } } }
    var canjea by rememberSaveable { mutableStateOf(false) }
    var ayuda by rememberSaveable { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item { CabeceraPuntos(puntos, m.regla, { nav.popBackStack() }, { nav.navigate("factura") }) { canjea = true } }
        item { Reinicio(z.programa.hoy()) { ayuda = true } }
        if (cupones.isNotEmpty()) {
            item { Seccion("Tus cupones") }
            items(cupones, key = { it.id }) { c ->
                TarjetaCupon(c) { m.usar(c) { nav.navigate("codigo/${it.id}") } }
            }
        }
        if (movimientos.isNotEmpty()) {
            item { Seccion("Movimientos") }
            items(movimientos.take(60), key = { it.id }) { FilaMovimiento(it) }
        } else
            item {
                Vacio(
                    Icons.Rounded.ReceiptLong,
                    "Gana puntos con tu primera factura",
                    "Tómale una foto al recibo. " + ejemploCompra(m.regla),
                )
            }
    }
    if (canjea)
        DialogoCanje(puntos, m.regla, { canjea = false }) { n ->
            canjea = false
            m.canjear(n) { nav.navigate("codigo/${it.id}") }
        }
    if (ayuda) ComoFunciona(m.regla) { ayuda = false }
}

@Composable
private fun CabeceraPuntos(
    puntos: Long,
    regla: ReglaPuntos,
    volver: () -> Unit,
    registrar: () -> Unit,
    canjear: () -> Unit,
) {
    val bloque = regla.puntosPorDolarDescuento.toLong()
    val resto = puntos % bloque
    Cabecera(Tono.Sol, listOf(Tono.Coral, Tono.Tinta, Tono.Turquesa)) {
        IconButton(volver, Modifier.padding(start = 4.dp, top = 6.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver")
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
            Text("Mis puntos", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            Text(miles(contando(puntos)), Modifier.testTag("saldo"), style = MaterialTheme.typography.displayLarge)
            Text(
                "Valen ${dolares(Puntos.descuentoCentavos(puntos, regla))} de descuento",
                style = MaterialTheme.typography.titleLarge,
            )
            LinearProgressIndicator(
                { resto / bloque.toFloat() },
                Modifier.padding(top = 16.dp).fillMaxWidth().height(10.dp).clip(CircleShape).clearAndSetSemantics {},
                color = Tono.Tinta,
                trackColor = Color.White.copy(alpha = .6f),
                drawStopIndicator = {},
            )
            Text(
                "Te faltan ${miles(bloque - resto)} puntos para tu próximo dólar",
                Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                registrar,
                Modifier.padding(top = 16.dp).fillMaxWidth().heightIn(min = 52.dp).testTag("registrar"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(Tono.Tinta, Color.White),
            ) {
                Icon(Icons.Rounded.PhotoCamera, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Registrar factura")
            }
            if (puntos >= bloque)
                Button(
                    canjear,
                    Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(Color.White, Tono.Tinta),
                ) {
                    Icon(Icons.Rounded.Redeem, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Canjear puntos")
                }
        }
    }
}

@Composable
private fun Reinicio(hoy: LocalDate, ayuda: () -> Unit) =
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val dias = ChronoUnit.DAYS.between(hoy, LocalDate.of(hoy.year + 1, 1, 1))
        Text(
            if (dias == 1L) "Se reinician mañana, 1 de enero. Lo que sobre se vuelve cupón."
            else "Se reinician en $dias días, el 1 de enero. Lo que sobre se vuelve cupón.",
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(ayuda) { Text("Cómo funciona") }
    }

@Composable
private fun TarjetaCupon(c: Cupon, usar: () -> Unit) =
    Surface(
        usar,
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
                    c.topeCentavos?.let { "de descuento, hasta ${dolaresCortos(it)}" } ?: "de descuento",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "Por tus puntos de ${c.anio}. Vence el ${LocalDate.parse(c.vence).format(FECHA)}.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

@Composable
private fun FilaMovimiento(m: Movimiento) =
    Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        val compra = m.tipo == "COMPRA"
        val fecha = LocalDateTime.parse(m.fecha).format(FECHA_ANIO)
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
                if (compra) fecha else "$fecha · ${m.detalle}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            (if (m.puntos > 0) "+" else "") + miles(m.puntos),
            style = MaterialTheme.typography.titleMedium,
            color =
                if (m.puntos > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

@Composable
private fun DialogoCanje(puntos: Long, regla: ReglaPuntos, cerrar: () -> Unit, crear: (Long) -> Unit) {
    val bloque = regla.puntosPorDolarDescuento.toLong()
    val max = Puntos.canjeables(puntos, regla)
    var n by rememberSaveable { mutableFloatStateOf(max.toFloat()) }
    val elegidos = (n / bloque).toLong().coerceAtLeast(1) * bloque
    AlertDialog(
        cerrar,
        title = { Text("Canjear puntos") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    dolares(Puntos.descuentoCentavos(elegidos, regla)),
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
        confirmButton = { TextButton({ crear(elegidos) }) { Text("Crear código") } },
        dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
    )
}

@Composable
private fun ComoFunciona(r: ReglaPuntos, cerrar: () -> Unit) {
    val reglas =
        listOfNotNull(
            "Compra y registra la foto de tu factura. Tienes 30 días.",
            if (r.soloAliados) "Suman las compras en locales aliados." else null,
            ejemploCompra(r),
            "${miles(r.puntosPorDolarDescuento.toLong())} puntos = $1 de descuento en los locales aliados.",
            "El 1 de enero los puntos vuelven a cero.",
            ejemploCupon(r),
            "Los cupones se usan hasta el 30 de abril.",
        )
    AlertDialog(
        cerrar,
        title = { Text("Cómo funcionan los puntos") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                reglas.forEachIndexed { i, t ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Insignia("${i + 1}", Tono.Sol)
                        Text(t, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(cerrar) { Text("Entendido") } },
    )
}

@Composable
fun PantallaFacturas(z: Piezas, nav: NavHostController) {
    val m = modelo { CuentaModelo(z) }
    val l by m.facturas.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Encabezado("Mis facturas", { nav.popBackStack() })
        LazyColumn(contentPadding = PaddingValues(vertical = 12.dp)) {
            if (l.isEmpty())
                item {
                    Vacio(
                        Icons.Rounded.ReceiptLong,
                        "Todavía no registras facturas",
                        "Hazlo desde Mis puntos o desde la ficha del local donde compraste.",
                    )
                }
            items(l, key = { it.id }) { FilaFactura(it) }
        }
    }
}

@Composable
private fun FilaFactura(f: Factura) =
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
        val fecha = LocalDate.parse(f.fecha).format(FECHA_ANIO)
        Column(Modifier.weight(1f)) {
            Text(f.comercio, style = MaterialTheme.typography.titleSmall)
            Text(
                when (f.estado) {
                    "REVISION" -> "$fecha · en revisión. ${f.motivo}"
                    "RECHAZADA" -> "$fecha · rechazada. ${f.motivo}"
                    else -> fecha
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(dolares(f.centavos), style = MaterialTheme.typography.titleSmall)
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
