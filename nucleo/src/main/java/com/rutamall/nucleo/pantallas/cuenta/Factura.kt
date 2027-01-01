package com.rutamall.nucleo.pantallas.cuenta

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
import java.io.File
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.launch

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
                supportingText = {
                    aCentavos(total)?.let { Text("Ganas ${miles(Puntos.porCompra(it, e.regla))} puntos") }
                },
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
                    "+${miles(contando(f.puntos))}",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 68.sp, lineHeight = 70.sp),
                )
                Text("puntos por tu compra en ${f.comercio}", style = MaterialTheme.typography.headlineMedium)
            } else {
                Text("Tu factura está en revisión", style = MaterialTheme.typography.displaySmall)
                Text(
                    "${f.motivo} El local la revisará " +
                        "y los ${miles(f.puntos)} puntos llegarán a tu saldo si está todo bien.",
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
