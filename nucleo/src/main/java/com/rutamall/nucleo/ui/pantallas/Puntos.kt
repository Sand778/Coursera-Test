package com.rutamall.nucleo.ui.pantallas

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*
import java.io.File
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.*
import kotlinx.coroutines.launch

private val FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("d 'de' MMMM", java.util.Locale("es"))
private val FECHA_ANIO: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale("es"))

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
                        "= ${dolares(Puntos.descuentoCentavos(puntos))} de descuento",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    val resto = (puntos % 1000).toInt()
                    LinearProgressIndicator(
                        { resto / 1000f },
                        Modifier.padding(top = 16.dp).fillMaxWidth().height(10.dp).clip(CircleShape),
                        color = Tono.Tinta,
                        trackColor = Color.White.copy(alpha = .6f),
                        drawStopIndicator = {},
                    )
                    Text(
                        "Te faltan ${miles((1000 - resto).toLong())} puntos para tu próximo dólar",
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
                            enabled = puntos >= 1000,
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
                            Text("de descuento", style = MaterialTheme.typography.titleMedium)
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
                    "Tómale una foto al recibo. Cada centavo es un punto: " +
                        "una compra de $10 te da 1,000 puntos, que valen $1.",
                )
            }
    }
    if (canjea) {
        val max = Puntos.canjeables(puntos)
        var n by remember { mutableFloatStateOf(max.toFloat()) }
        val elegidos = (n / 1000).toLong().coerceAtLeast(1) * 1000
        AlertDialog(
            { canjea = false },
            title = { Text("Canjear puntos") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(dolares(Puntos.descuentoCentavos(elegidos)), style = MaterialTheme.typography.displayMedium)
                    Text("${miles(elegidos)} puntos", style = MaterialTheme.typography.bodyLarge)
                    if (max > 1000)
                        Slider(
                            n,
                            { n = it },
                            valueRange = 1000f..max.toFloat(),
                            steps = ((max / 1000).toInt() - 2).coerceIn(0, 60),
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
                            "1 centavo = 1 punto. Una compra de $25.50 suma 2,550 puntos.",
                            "1,000 puntos = $1 de descuento en los locales aliados. 10,000 puntos = $10.",
                            "El 1 de enero los puntos vuelven a cero.",
                            "Lo que no usaste se vuelve cupón: 10,000 puntos = 10 %, 50,000 = 50 %. " +
                                "Cada cupón llega a 50 % como máximo; si te sobró más, recibes varios.",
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

@Composable
fun PantallaCodigo(e: Estado, nav: NavHostController, id: String) {
    val c by remember(id) { e.z.db.q().canje(id) }.collectAsStateWithLifecycle(null)
    var t by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            t = System.currentTimeMillis()
        }
    }
    val k = c
    Column(Modifier.fillMaxSize().background(Tono.Tinta).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(170.dp).mola().statusBarsPadding()) {
            IconButton({ nav.popBackStack() }) { Icon(Icons.Rounded.Close, "Cerrar", tint = Color.White) }
        }
        if (k != null)
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val queda = (k.vence - t) / 1000
                val vale = k.estado == "ACTIVO" && queda > 0
                Text(
                    k.titulo,
                    color = Color.White,
                    style = MaterialTheme.typography.displaySmall,
                    textAlign = TextAlign.Center,
                )
                Surface(shape = RoundedCornerShape(28.dp), color = Color.White) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                remember(k.codigo) { codigoQr(k.codigo) },
                                "Código QR ${k.codigo}",
                                Modifier.size(230.dp).alpha(if (vale) 1f else .12f),
                            )
                            if (!vale)
                                Text(
                                    if (k.estado == "USADO") "Usado" else "Vencido",
                                    color = Tono.CoralOscuro,
                                    style = MaterialTheme.typography.displaySmall,
                                )
                        }
                        Text(
                            k.codigo,
                            color = Tono.Tinta,
                            style = MaterialTheme.typography.headlineLarge,
                            modifier = Modifier.testTag("codigo"),
                        )
                    }
                }
                Text(
                    if (!vale)
                        (if (k.usadoEn.isNotEmpty()) "Se usó en ${k.usadoEn}."
                        else "Los puntos sin usar vuelven a tu saldo.")
                    else
                        "Muéstralo en caja antes de pagar. Vence en " +
                            (if (queda >= 3600) "${queda / 3600} h ${queda % 3600 / 60} min"
                            else "%d:%02d".format(queda / 60, queda % 60)) +
                            ".",
                    color = Color(0xFFD5DEFA),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
    }
}

private class Foto(val bmp: Bitmap, val archivo: File)

private suspend fun leerFoto(ctx: android.content.Context, u: Uri): Foto =
    withContext(Dispatchers.IO) {
        val bytes = ctx.contentResolver.openInputStream(u)!!.use { it.readBytes() }
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        if (o.outWidth <= 0) throw java.io.IOException("imagen")
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / s > 2600) s *= 2
        var b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })
        val g = runCatching { ExifInterface(bytes.inputStream()).rotationDegrees }.getOrDefault(0)
        if (g != 0)
            b =
                Bitmap.createBitmap(
                    b,
                    0,
                    0,
                    b.width,
                    b.height,
                    android.graphics.Matrix().apply { postRotate(g.toFloat()) },
                    true,
                )
        val f = File(ctx.filesDir, "facturas").apply { mkdirs() }.resolve("${nuevoId()}.jpg")
        f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 78, it) }
        Foto(b, f)
    }

private suspend fun ocr(b: Bitmap): String = suspendCancellableCoroutine { c ->
    val r = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    r.process(InputImage.fromBitmap(b, 0))
        .addOnSuccessListener { t -> // junta por renglones: el lector separa las columnas del recibo
            val l =
                t.textBlocks
                    .flatMap { it.lines }
                    .filter { it.boundingBox != null }
                    .sortedBy { it.boundingBox!!.centerY() }
            val filas = ArrayList<MutableList<com.google.mlkit.vision.text.Text.Line>>()
            l.forEach { x ->
                val f = filas.lastOrNull()
                if (
                    f != null &&
                        kotlin.math.abs(f.last().boundingBox!!.centerY() - x.boundingBox!!.centerY()) <
                            x.boundingBox!!.height() * .6
                )
                    f.add(x)
                else filas.add(mutableListOf(x))
            }
            c.resume(
                filas.joinToString("\n") { f -> f.sortedBy { it.boundingBox!!.left }.joinToString("  ") { it.text } }
            )
        }
        .addOnFailureListener { c.resume("") }
    c.invokeOnCancellation { r.close() }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PantallaFactura(e: Estado, nav: NavHostController, localId: String?) {
    val ab by e.abierto.collectAsStateWithLifecycle()
    val a = ab ?: return
    val u by e.usuario.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    var foto by remember { mutableStateOf<Foto?>(null) }
    var leyendo by remember { mutableStateOf(false) }
    var leido by remember { mutableStateOf<LectorFactura.Datos?>(null) }
    var local by remember { mutableStateOf(localId?.let { a.mall.porId[it] }) }
    var total by rememberSaveable { mutableStateOf("") }
    var numero by rememberSaveable { mutableStateOf("") }
    var fecha by remember { mutableStateOf(e.z.programa.hoy()) }
    var elige by remember { mutableStateOf(false) }
    var calendario by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var lista by remember { mutableStateOf<Factura?>(null) }
    var enviando by remember { mutableStateOf(false) }
    var destino by rememberSaveable { mutableStateOf<String?>(null) }
    fun procesar(uri: Uri) {
        leyendo = true
        error = null
        alcance.launch {
            try {
                val f = leerFoto(ctx, uri)
                foto?.archivo?.delete()
                foto = f
                val d = LectorFactura.leer(ocr(f.bmp))
                leido = d
                d.totalCentavos?.let { total = "%d.%02d".format(it / 100, it % 100) }
                d.fecha?.let { fecha = it }
                d.numero?.let { numero = it }
                if (local == null)
                    d.comercio?.let { n ->
                        local =
                            a.buscador
                                .buscar(n.normalizado().split(" ").take(2).joinToString(" "), limite = 1)
                                .firstOrNull()
                                ?: n.normalizado()
                                    .split(" ")
                                    .filter { it.length > 3 }
                                    .firstNotNullOfOrNull { a.buscador.buscar(it, limite = 1).firstOrNull() }
                    }
            } catch (x: java.io.IOException) {
                error = "No pudimos abrir esa foto. Intenta con otra."
            } finally {
                leyendo = false
            }
        }
    }
    val camara =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            if (ok) destino?.let { procesar(Uri.parse(it)) }
        }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(::procesar) }
    fun tomar() {
        val f = File(ctx.cacheDir, "fotos").apply { mkdirs() }.resolve("recibo.jpg")
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fotos", f)
        destino = uri.toString()
        runCatching { camara.launch(uri) }
            .onFailure { error = "No encontramos la cámara. Elige una foto de tu galería." }
    }
    lista?.let { f ->
        Celebracion(f, { nav.navigate("local/${f.localId}") { popUpTo("factura") { inclusive = true } } }) {
            nav.popBackStack()
        }
        return
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        Encabezado("Registrar factura", { nav.popBackStack() })
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = Tono.Tinta,
                contentColor = Color.White,
            ) {
                Box(Modifier.mola(grosor = 6.dp, alfa = if (foto == null) 1f else 0f)) {
                    val f = foto
                    if (f != null)
                        Column {
                            Image(
                                f.bmp.asImageBitmap(),
                                "Foto de tu factura",
                                Modifier.fillMaxWidth().heightIn(max = 260.dp),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            )
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (leyendo) "Leyendo tu factura…"
                                    else if (leido?.totalCentavos != null) "Leímos el total. Revisa que esté bien."
                                    else "No pudimos leer el total. Escríbelo abajo.",
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                TextButton(
                                    { tomar() },
                                    colors = ButtonDefaults.textButtonColors(contentColor = Tono.Sol),
                                ) {
                                    Text("Repetir")
                                }
                            }
                        }
                    else
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Tómale una foto\na tu factura", style = MaterialTheme.typography.headlineMedium)
                            Text(
                                "Que se vean el total, la fecha y el número. Se lee dentro de tu teléfono.",
                                Modifier.widthIn(max = 222.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFD5DEFA),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                BotonSol("Tomar foto", Icons.Rounded.PhotoCamera) { tomar() }
                                TextButton(
                                    {
                                        galeria.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    Modifier.heightIn(min = 52.dp),
                                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                                ) {
                                    Text("Galería")
                                }
                            }
                        }
                }
            }
            if (leyendo) LinearProgressIndicator(Modifier.fillMaxWidth())
            Surface(
                { elige = true },
                Modifier.fillMaxWidth().testTag("elegir-local"),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                val s = local
                if (s != null)
                    FilaLocal(s, a.mall, alTocar = { elige = true }) { Icon(Icons.Rounded.Edit, "Cambiar local") }
                else
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Storefront, null)
                        Text(
                            "¿En qué local compraste?",
                            Modifier.padding(start = 12.dp).weight(1f),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            "Elegir",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
            }
            OutlinedTextField(
                total,
                { total = it.take(10) },
                Modifier.fillMaxWidth().testTag("total"),
                label = { Text("Total de la factura") },
                prefix = { Text("$") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                supportingText = { aCentavos(total)?.let { Text("Ganas ${miles(Puntos.porCompra(it))} puntos") } },
            )
            leido
                ?.candidatos
                ?.takeIf { it.size > 1 }
                ?.let { cs ->
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        cs.forEach { c ->
                            SuggestionChip({ total = "%d.%02d".format(c / 100, c % 100) }, { Text(dolares(c)) })
                        }
                    }
                }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    { calendario = true },
                    Modifier.weight(1f).padding(top = 8.dp).heightIn(min = 56.dp),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(fecha.format(FECHA_ANIO))
                }
                OutlinedTextField(
                    numero,
                    { numero = it.take(70) },
                    Modifier.weight(1f),
                    label = { Text("Nº de factura") },
                    singleLine = true,
                )
            }
            error?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        BotonSol(
            if (enviando) "Guardando…" else "Sumar mis puntos",
            Icons.Rounded.Stars,
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                .navigationBarsPadding()
                .fillMaxWidth()
                .testTag("sumar"),
            foto != null && local != null && aCentavos(total) != null && !leyendo && !enviando,
        ) {
            enviando = true
            error = null
            val f = foto!!
            e.hacer({ error = it }) {
                try {
                    val jpg =
                        if (e.z.servidor.conSesion) withContext(Dispatchers.IO) { f.archivo.readBytes() } else null
                    lista =
                        e.z.programa.registrarFactura(
                            u!!.id,
                            local!!,
                            a.mall.id,
                            aCentavos(total)!!,
                            fecha,
                            numero.trim().ifEmpty { null },
                            leido,
                            f.archivo.path,
                            jpg,
                        )
                } finally {
                    enviando = false
                }
            }
        }
    }
    if (elige)
        ModalBottomSheet({ elige = false }, sheetState = rememberModalBottomSheetState(true)) {
            ElegirLocal(a) {
                local = it
                elige = false
            }
        }
    if (calendario) {
        val st = rememberDatePickerState(fecha.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            { calendario = false },
            {
                TextButton({
                    st.selectedDateMillis?.let { fecha = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    calendario = false
                }) {
                    Text("Aceptar")
                }
            },
        ) {
            DatePicker(st)
        }
    }
}

@Composable
fun ElegirLocal(a: MallAbierto, alElegir: (Local) -> Unit) {
    var t by remember { mutableStateOf("") }
    val l = remember(t, a) { a.buscador.buscar(t, limite = 60) }
    Column(Modifier.fillMaxHeight(.86f).imePadding()) {
        Text("Elige el local", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            t,
            { t = it },
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).testTag("buscar-local"),
            placeholder = { Text("Buscar en ${a.mall.short}") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        LazyColumn { items(l, key = { it.id }) { FilaLocal(it, a.mall, alTocar = { alElegir(it) }) } }
    }
}

@Composable
private fun Celebracion(f: Factura, opinar: () -> Unit, cerrar: () -> Unit) {
    val ok = f.estado == "APROBADA"
    Column(
        Modifier.fillMaxSize()
            .background(if (ok) Tono.Sol else Tono.Tinta)
            .mola(
                if (ok) listOf(Tono.Coral, Tono.Tinta, Tono.Turquesa) else listOf(Tono.Coral, Tono.Sol, Tono.Turquesa),
                12.dp,
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
    ) {
        CompositionLocalProvider(LocalContentColor provides if (ok) Tono.Tinta else Color.White) {
            if (ok) {
                Text(
                    "+${miles(contando(f.centavos))}",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 68.sp, lineHeight = 70.sp),
                )
                Text("puntos por tu compra en ${f.comercio}", style = MaterialTheme.typography.headlineMedium)
            } else {
                Text("Tu factura está en revisión", style = MaterialTheme.typography.displaySmall)
                Text(
                    "${f.motivo} El local la revisará " +
                        "y los ${miles(f.centavos)} puntos llegarán a tu saldo si está todo bien.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(
                cerrar,
                Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("listo"),
                shape = RoundedCornerShape(16.dp),
                colors =
                    if (ok) ButtonDefaults.buttonColors(Tono.Tinta, Color.White)
                    else ButtonDefaults.buttonColors(Tono.Sol, Tono.Tinta),
            ) {
                Text("Listo")
            }
            TextButton(
                opinar,
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
            ) {
                Text("Opinar sobre ${f.comercio}", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
