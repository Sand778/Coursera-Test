package com.rutamall.nucleo.pantallas.cuenta

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Factura
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.MallAbierto
import com.rutamall.nucleo.pantallas.local.aCentavos
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.puntos.miles
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.FilaLocal
import com.rutamall.nucleo.ui.comun.contando
import com.rutamall.nucleo.ui.comun.mola
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.tema.Tono
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch

@Composable
fun PantallaFactura(z: Piezas, nav: NavHostController, localId: String?) {
    val m = modelo { FacturaModelo(z, localId) }
    val ab by m.abierto.collectAsStateWithLifecycle()
    val a = ab ?: return
    val ctx = LocalContext.current
    val local = m.local(a.mall)
    val camara =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            if (ok) m.leer(ctx, destinoFoto(ctx), a)
        }
    val galeria =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
            if (u != null) m.leer(ctx, u, a)
        }
    val tomar: () -> Unit = {
        try {
            camara.launch(destinoFoto(ctx))
        } catch (e: ActivityNotFoundException) {
            Log.i("Factura", "Sin cámara", e)
            m.error = txt(R.string.cuenta_no_encontramos_la_camara_elige)
        }
    }
    val elegir: () -> Unit = {
        galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    m.lista?.let { f ->
        Celebracion(f, { nav.popBackStack() }) {
            nav.popBackStack()
            nav.navigate("local/${f.localId}")
        }
        return
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        Encabezado(txt(R.string.cuenta_registrar_factura), { nav.popBackStack() })
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TarjetaFoto(m, tomar, elegir)
            Campos(m, a, local)
            m.error?.let {
                Text(
                    it,
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        BotonSol(
            if (m.enviando) txt(R.string.cuenta_guardando) else txt(R.string.cuenta_sumar_mis_puntos),
            Icons.Rounded.Stars,
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                .navigationBarsPadding()
                .fillMaxWidth()
                .testTag("sumar"),
            m.foto != null && local != null && aCentavos(m.total) != null && !m.leyendo && !m.enviando,
        ) {
            if (local != null) m.registrar(local, a.mall.id)
        }
    }
}

private fun destinoFoto(ctx: Context): Uri {
    val f = File(ctx.cacheDir, "fotos").apply { mkdirs() }.resolve("recibo.jpg")
    return FileProvider.getUriForFile(ctx, "${ctx.packageName}.fotos", f)
}

@Composable
private fun TarjetaFoto(m: FacturaModelo, tomar: () -> Unit, galeria: () -> Unit) {
    val f = m.foto
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = Tono.Tinta,
        contentColor = Color.White,
    ) {
        if (f != null)
            Column {
                Image(
                    f.bmp.asImageBitmap(),
                    txt(R.string.cuenta_foto_de_tu_factura),
                    Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    contentScale = ContentScale.Crop,
                )
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when {
                            m.leyendo -> txt(R.string.cuenta_leyendo_tu_factura)
                            m.leido?.totalCentavos != null -> txt(R.string.cuenta_leimos_el_total_revisa_que)
                            else -> txt(R.string.cuenta_no_pudimos_leer_el_total)
                        },
                        Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(tomar, colors = ButtonDefaults.textButtonColors(contentColor = Tono.Sol)) {
                        Text(txt(R.string.cuenta_repetir))
                    }
                }
            }
        else
            Column(Modifier.mola(grosor = 6.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    txt(R.string.cuenta_tomale_una_foto_a_tu),
                    Modifier.padding(end = 90.dp),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    txt(R.string.cuenta_que_se_vean_el_total),
                    Modifier.padding(end = 60.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD5DEFA),
                )
                BotonSol(
                    txt(R.string.cuenta_tomar_foto),
                    Icons.Rounded.PhotoCamera,
                    Modifier.fillMaxWidth(),
                    alTocar = tomar,
                )
                TextButton(
                    galeria,
                    Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                ) {
                    Text(txt(R.string.cuenta_elegir_de_la_galeria))
                }
            }
    }
    if (m.leyendo) LinearProgressIndicator(Modifier.fillMaxWidth())
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun Campos(m: FacturaModelo, a: MallAbierto, local: Local?) {
    var elige by rememberSaveable { mutableStateOf(false) }
    var calendario by rememberSaveable { mutableStateOf(false) }
    Surface(
        { elige = true },
        Modifier.fillMaxWidth().testTag("elegir-local"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (local != null)
            FilaLocal(local, a.mall, alTocar = { elige = true }) {
                Icon(Icons.Rounded.Edit, txt(R.string.cuenta_cambiar_local))
            }
        else
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Storefront, null)
                Text(
                    txt(R.string.cuenta_en_que_local_compraste),
                    Modifier.padding(start = 12.dp).weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                )
                Icon(Icons.Rounded.ExpandMore, null)
            }
    }
    OutlinedTextField(
        m.total,
        { m.total = it.take(10) },
        Modifier.fillMaxWidth().testTag("total"),
        label = { Text(txt(R.string.cuenta_total_de_la_factura)) },
        prefix = { Text("$") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        supportingText = { aCentavos(m.total)?.let { Text(txt(R.string.cuenta_ganas_puntos, miles(m.puntos(it)))) } },
    )
    val otros = m.leido?.candidatos.orEmpty()
    if (otros.size > 1)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            otros.forEach { c -> SuggestionChip({ m.total = enDolares(c) }, { Text(dolares(c)) }) }
        }
    OutlinedTextField(
        m.numero,
        { m.numero = it.take(70) },
        Modifier.fillMaxWidth(),
        label = { Text(txt(R.string.cuenta_numero_de_factura_opcional)) },
        singleLine = true,
    )
    BotonBorde(
        txt(R.string.cuenta_fecha, m.fecha.format(FECHA_ANIO)),
        Icons.Rounded.CalendarMonth,
        Modifier.fillMaxWidth(),
    ) {
        calendario = true
    }
    if (elige)
        ModalBottomSheet({ elige = false }, sheetState = rememberModalBottomSheetState(true)) {
            ElegirLocal(a) {
                m.localId = it.id
                elige = false
            }
        }
    if (calendario) Calendario(m.fecha, { calendario = false }) { m.fecha = it }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Calendario(fecha: LocalDate, cerrar: () -> Unit, elegir: (LocalDate) -> Unit) {
    val st = rememberDatePickerState(fecha.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        cerrar,
        {
            TextButton({
                st.selectedDateMillis?.let { elegir(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                cerrar()
            }) {
                Text(txt(R.string.cuenta_aceptar))
            }
        },
        dismissButton = { TextButton(cerrar) { Text(txt(R.string.comun_cancelar)) } },
    ) {
        DatePicker(st)
    }
}

@Composable
fun ElegirLocal(a: MallAbierto, alElegir: (Local) -> Unit) {
    var t by remember { mutableStateOf("") }
    val l = remember(t, a) { a.buscador.buscar(t, limite = 60) }
    Column(Modifier.fillMaxHeight(.86f).imePadding()) {
        Text(
            txt(R.string.cuenta_elige_el_local),
            Modifier.padding(horizontal = 20.dp),
            style = MaterialTheme.typography.headlineMedium,
        )
        OutlinedTextField(
            t,
            { t = it },
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).testTag("buscar-local"),
            placeholder = { Text(txt(R.string.cuenta_buscar_en, a.mall.short)) },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        LazyColumn { items(l, key = { it.id }) { FilaLocal(it, a.mall, alTocar = { alElegir(it) }) } }
    }
}

@Composable
private fun Celebracion(f: Factura, cerrar: () -> Unit, verLocal: () -> Unit) {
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
                Text(
                    txt(R.string.cuenta_puntos_por_tu_compra_en, f.comercio),
                    style = MaterialTheme.typography.headlineMedium,
                )
            } else {
                Text(txt(R.string.cuenta_tu_factura_esta_en_revision), style = MaterialTheme.typography.displaySmall)
                Text(
                    txt(R.string.cuenta_si_esta_todo_bien_los, f.motivo, miles(f.puntos)),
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
                Text(txt(R.string.cuenta_listo))
            }
            TextButton(
                verLocal,
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
            ) {
                Text(txt(R.string.cuenta_ver, f.comercio))
            }
        }
    }
}
