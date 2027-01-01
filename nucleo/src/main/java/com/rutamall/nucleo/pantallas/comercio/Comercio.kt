package com.rutamall.nucleo.pantallas.comercio

import androidx.activity.compose.rememberLauncherForActivityResult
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
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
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
import kotlinx.coroutines.launch

@Composable
fun PantallaComercio(e: Estado, nav: NavHostController, id: String) {
    val l by e.comercios.collectAsStateWithLifecycle()
    val c = l.firstOrNull { it.id == id } ?: return Encabezado("Mi comercio", { nav.popBackStack() })
    val activo = c.estado == "APROBADO" || c.estado == "PRUEBA"
    val local by produceState<Local?>(null, c.localId) { value = e.z.mapas.mall(c.mallId).porId[c.localId] }
    val s = local
    val promos by remember(c.localId) { e.z.db.q().promosDe(c.localId) }.collectAsStateWithLifecycle(emptyList())
    val rev by remember(c.localId) { e.z.db.q().porRevisar(c.localId) }.collectAsStateWithLifecycle(emptyList())
    val precios by remember(c.localId) { e.z.db.q().precios(c.localId) }.collectAsStateWithLifecycle(emptyList())
    var nueva by remember { mutableStateOf(false) }
    var precio by remember { mutableStateOf(false) }
    var cod by remember { mutableStateOf("") }
    var compra by remember { mutableStateOf("") }
    var ok by remember { mutableStateOf<String?>(null) }
    var mal by remember { mutableStateOf<String?>(null) }
    var ver by remember { mutableStateOf<Factura?>(null) }
    LaunchedEffect(c.localId, activo) { if (activo) e.z.sincronizador.traerDudosas(c.localId) }
    val camara =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { b ->
            if (b != null) {
                val px = IntArray(b.width * b.height)
                b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
                val t = runCatching {
                    MultiFormatReader()
                        .decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(b.width, b.height, px))))
                        .text
                }
                    .getOrNull()
                if (t != null) {
                    cod = t
                    mal = null
                } else mal = "No vimos un código en la foto. Acércate más o escríbelo."
            }
        }
    Column(Modifier.fillMaxSize().imePadding()) {
        Encabezado(c.nombre, { nav.popBackStack() }) {
            EstadoComercio(c.estado)
            Spacer(Modifier.width(14.dp))
        }
        if (!activo) {
            Vacio(
                Icons.Rounded.HourglassTop,
                if (c.estado == "PENDIENTE") "Estamos revisando tu solicitud" else "Solicitud no aprobada",
                if (c.estado == "PENDIENTE") "Te contactaremos en ${c.contacto}."
                else "Escríbenos para revisarla de nuevo.",
                boton = "Retirar solicitud",
            ) {
                e.dejarComercio(c)
                nav.popBackStack()
            }
            return
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
            item {
                Surface(
                    Modifier.padding(20.dp).fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = Tono.Tinta,
                    contentColor = Color.White,
                ) {
                    Column(
                        Modifier.mola(grosor = 5.dp).padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Validar código", style = MaterialTheme.typography.headlineSmall)
                        val col =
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
                        OutlinedTextField(
                            cod,
                            {
                                cod = it.uppercase().take(14)
                                ok = null
                                mal = null
                            },
                            Modifier.fillMaxWidth().testTag("campo-codigo"),
                            placeholder = { Text("RM-XXXX-XXXX") },
                            singleLine = true,
                            colors = col,
                            shape = RoundedCornerShape(14.dp),
                            trailingIcon = {
                                IconButton({
                                    runCatching { camara.launch(null) }.onFailure { mal = "No encontramos la cámara." }
                                }) {
                                    Icon(Icons.Rounded.QrCodeScanner, "Leer código QR")
                                }
                            },
                        )
                        OutlinedTextField(
                            compra,
                            { compra = it.take(9) },
                            Modifier.fillMaxWidth(),
                            placeholder = { Text("Total de la compra (opcional)") },
                            prefix = { Text("$") },
                            singleLine = true,
                            colors = col,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        BotonSol(
                            "Aplicar descuento",
                            Icons.Rounded.Check,
                            Modifier.fillMaxWidth().testTag("validar"),
                            cod.length >= 8 && s != null,
                        ) {
                            e.hacer({
                                mal = it
                                ok = null
                            }) {
                                ok = e.z.programa.validar(cod, s!!, c.mallId, aCentavos(compra) ?: 0).mensaje
                                mal = null
                                cod = ""
                                compra = ""
                            }
                        }
                        ok?.let {
                            Text(
                                it,
                                color = Tono.Turquesa,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.testTag("resultado"),
                            )
                        }
                        mal?.let { Text(it, color = Color(0xFFFFB3AC), style = MaterialTheme.typography.titleMedium) }
                    }
                }
            }
            item { Seccion("Promociones", accion = if (nueva) null else "Crear") { nueva = true } }
            if (nueva)
                item {
                    FormularioPromo(c, c.usuarioId, { nueva = false }) {
                        e.publicar(it)
                        nueva = false
                    }
                }
            val ahora = System.currentTimeMillis()
            val mias = promos.filter { !it.demo }
            if (mias.isEmpty() && !nueva)
                item {
                    Text(
                        "Aún no publicas promociones.",
                        Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            items(mias, key = { it.id }) { p ->
                val viva = p.activa && p.hasta > ahora
                Row(
                    Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Insignia(p.resumen(), if (viva) Tono.Coral else MaterialTheme.colorScheme.surfaceVariant)
                    Column(Modifier.weight(1f)) {
                        Text(p.titulo, style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (viva)
                                "Hasta el " +
                                    fechaLarga(
                                        Instant.ofEpochMilli(p.hasta).atZone(ZONA_PANAMA).toLocalDate().toString()
                                    )
                            else "Terminada",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (viva) TextButton({ e.terminar(p) }) { Text("Terminar") }
                }
            }
            item { Seccion("Lista de precios", accion = "Agregar") { precio = true } }
            items(precios.filter { it.oficial }, key = { it.id }) { p ->
                Row(
                    Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(p.producto, Modifier.weight(1f))
                    Text(dolares(p.centavos), style = MaterialTheme.typography.titleSmall)
                    IconButton({ e.borrarPrecio(p) }) { Icon(Icons.Rounded.DeleteOutline, "Borrar ${p.producto}") }
                }
            }
            if (rev.isNotEmpty()) {
                item { Seccion("Facturas por revisar") }
                items(rev, key = { it.id }) { f ->
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        Text(
                            "${dolares(f.centavos)} · ${f.fecha}${f.numero?.let { " · Nº $it" } ?: ""}",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            f.motivo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row {
                            TextButton({ ver = f }) { Text("Ver foto") }
                            TextButton({ e.hacer { e.z.programa.revisar(f, true) } }) { Text("Aprobar") }
                            TextButton(
                                { e.hacer { e.z.programa.revisar(f, false) } },
                                colors =
                                    ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) {
                                Text("Rechazar")
                            }
                        }
                    }
                }
            }
            item {
                TextButton(
                    {
                        e.dejarComercio(c)
                        nav.popBackStack()
                    },
                    Modifier.padding(12.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Dejar de administrar este local")
                }
            }
        }
    }
    ver?.let { f ->
        val img by
            produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, f.id) {
                value =
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        e.z.sincronizador.foto(f)?.let { b ->
                            android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()
                        }
                    }
            }
        AlertDialog(
            { ver = null },
            { TextButton({ ver = null }) { Text("Cerrar") } },
            title = { Text(dolares(f.centavos)) },
            text = {
                val i = img
                if (i != null) Image(i, "Foto de la factura", Modifier.fillMaxWidth().heightIn(max = 480.dp))
                else Text("Cargando la foto…")
            },
        )
    }
    if (precio && s != null)
        DialogoPrecio({ precio = false }) { p, k ->
            e.hacer {
                val u = e.usuario.value!!
                e.z.db
                    .q()
                    .guarda(Precio(nuevoId(), s.id, c.mallId, p, k, u.id, c.nombre, System.currentTimeMillis(), true))
                e.z.sincronizador.enviar()
            }
            precio = false
        }
}
