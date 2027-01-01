package com.rutamall.nucleo.ui.pantallas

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*
import java.time.*
import kotlinx.coroutines.launch

@Composable
fun PantallaCuenta(e: Estado, nav: NavHostController) {
    val u by e.usuario.collectAsStateWithLifecycle()
    val p by e.prefs.collectAsStateWithLifecycle()
    val man by e.manifiesto.collectAsStateWithLifecycle()
    val fac by e.facturas.collectAsStateWithLifecycle()
    var borra by remember { mutableStateOf(false) }
    var nombre by remember { mutableStateOf(false) }
    var revisa by remember { mutableStateOf(false) }
    var res by remember { mutableStateOf<String?>(null) }
    var fuentes by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                    .background(Tono.Tinta)
                    .mola(grosor = 7.dp)
                    .statusBarsPadding()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Avatar(u?.usuario ?: "?", 66.dp, u?.color ?: 0)
                Column(Modifier.weight(1f).padding(end = 60.dp)) {
                    Text(
                        u?.usuario.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        u?.correo.orEmpty(),
                        color = Color(0xFFD5DEFA),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Cambiar nombre",
                        Modifier.clickable { nombre = true }.padding(vertical = 6.dp),
                        color = Tono.Sol,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        item {
            Surface(
                { nav.navigate("comercio") },
                Modifier.padding(20.dp).fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = Tono.Turquesa,
                contentColor = Tono.Tinta,
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(Icons.Rounded.Storefront, null, Modifier.size(32.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Mi comercio", style = MaterialTheme.typography.titleLarge)
                        Text("Publica promociones y cobra con códigos", style = MaterialTheme.typography.bodyMedium)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                }
            }
        }
        item { Seccion("Navegación") }
        item {
            Interruptor("Indicaciones por voz", "Lee cada paso en voz alta", p.voz) { v ->
                e.z.ajustes.cambia { it.copy(voz = v) }
            }
        }
        item {
            Interruptor("Evitar escaleras", "Usa solo elevadores: coches de bebé y silla de ruedas", p.accesible) { v ->
                e.z.ajustes.cambia { it.copy(accesible = v) }
            }
        }
        item { Seccion("Mapas") }
        item {
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Datos del ${fechaLarga(man.generated)}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        res
                            ?: "${man.malls.sumOf { it.stores }} locales en ${man.malls.size} malls. " +
                                "Se revisan solos cada semana.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    {
                        revisa = true
                        res = "Buscando…"
                        e.actualizarMapas {
                            res = it
                            revisa = false
                        }
                    },
                    enabled = !revisa,
                ) {
                    Text("Actualizar")
                }
            }
        }
        item {
            TextButton({ fuentes = true }, Modifier.padding(horizontal = 8.dp)) { Text("De dónde salen los datos") }
        }
        item { Seccion("Apariencia") }
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                listOf(Tema.SISTEMA to "Automática", Tema.CLARO to "Clara", Tema.OSCURO to "Oscura").forEachIndexed {
                    i,
                    (t, n) ->
                    SegmentedButton(
                        p.tema == t,
                        { e.z.ajustes.cambia { it.copy(tema = t) } },
                        SegmentedButtonDefaults.itemShape(i, 3),
                        icon = {},
                    ) {
                        Text(n, maxLines = 1)
                    }
                }
            }
        }
        item {
            Interruptor(
                "Mostrar ejemplos",
                "Reseñas, precios y promos de muestra, siempre marcados como EJEMPLO",
                p.demo,
            ) {
                e.demo(it)
            }
        }
        item { Seccion("Tu cuenta") }
        item {
            Column(Modifier.padding(horizontal = 8.dp)) {
                Text(
                    if (e.z.servidor.activo) "Tus datos se guardan en tu teléfono y en el servidor de RutaMall."
                    else "Tus datos se guardan solo en este teléfono. Si desinstalas la app, se pierden.",
                    Modifier.padding(horizontal = 12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton({ e.z.cuentas.salir() }) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Cerrar sesión")
                }
                TextButton(
                    { borra = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(Icons.Rounded.DeleteForever, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Borrar mi cuenta")
                }
            }
        }
    }
    if (borra)
        AlertDialog(
            { borra = false },
            title = { Text("¿Borrar tu cuenta?") },
            text = { Text("Se borran tus puntos, cupones, facturas, reseñas y promociones. No se puede deshacer.") },
            confirmButton = {
                TextButton(
                    {
                        borra = false
                        e.hacer {
                            fac.forEach { f -> f.foto?.let { java.io.File(it).delete() } }
                            e.z.cuentas.borrar()
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Borrar")
                }
            },
            dismissButton = { TextButton({ borra = false }) { Text("Conservar") } },
        )
    if (nombre) {
        var n by remember { mutableStateOf(u?.usuario.orEmpty()) }
        var er by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            { nombre = false },
            title = { Text("Nombre de usuario") },
            text = {
                OutlinedTextField(
                    n,
                    {
                        n = it.take(20)
                        er = null
                    },
                    singleLine = true,
                    isError = er != null,
                    supportingText = { er?.let { Text(it) } },
                )
            },
            confirmButton = {
                TextButton({
                    e.hacer({ er = it }) {
                        e.z.cuentas.cambiarNombre(n)
                        nombre = false
                    }
                }) {
                    Text("Guardar")
                }
            },
            dismissButton = { TextButton({ nombre = false }) { Text("Cancelar") } },
        )
    }
    if (fuentes)
        AlertDialog(
            { fuentes = false },
            title = { Text("De dónde salen los datos") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Locales y horarios: directorios públicos de cada mall.")
                    Text("Forma de los edificios y posiciones GPS: © colaboradores de OpenStreetMap, licencia ODbL.")
                    man.malls.forEach {
                        Text(
                            "${it.short}: " +
                                if (it.precision >= 2) "ubicado por número de local, plano oficial o zona."
                                else "piso correcto; el punto exacto es aproximado."
                        )
                    }
                    Text("RutaMall es independiente: no pertenece a los malls ni a las marcas que aparecen aquí.")
                }
            },
            confirmButton = { TextButton({ fuentes = false }) { Text("Entendido") } },
        )
}

private fun fechaLarga(s: String) = runCatching {
    LocalDate.parse(s)
        .format(java.time.format.DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", java.util.Locale("es")))
}
    .getOrDefault(s)

@Composable
private fun Interruptor(t: String, d: String, on: Boolean, f: (Boolean) -> Unit) =
    Row(
        Modifier.fillMaxWidth()
            .toggleable(on, role = Role.Switch, onValueChange = f)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(t, style = MaterialTheme.typography.titleMedium)
            Text(d, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(on, null)
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaComercios(e: Estado, nav: NavHostController) {
    val l by e.comercios.collectAsStateWithLifecycle()
    val ab by e.abierto.collectAsStateWithLifecycle()
    val man by e.manifiesto.collectAsStateWithLifecycle()
    val a = ab ?: return
    var elige by remember { mutableStateOf(false) }
    var nuevo by remember { mutableStateOf<Local?>(null) }
    var contacto by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        Encabezado("Mi comercio", { nav.popBackStack() })
        LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
            if (l.isEmpty())
                item {
                    Vacio(
                        Icons.Rounded.Storefront,
                        "Suma tu local a RutaMall",
                        "Publica promociones, muestra tus precios y valida los descuentos de tus clientes en caja.",
                    )
                }
            items(l, key = { it.id }) { c ->
                Surface(
                    { nav.navigate("comercio/${c.id}") },
                    Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.nombre, style = MaterialTheme.typography.titleMedium)
                            Text(
                                man.malls.firstOrNull { it.id == c.mallId }?.name.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        EstadoComercio(c.estado)
                    }
                }
            }
            item {
                BotonSol(
                    "Agregar un local de ${a.mall.short}",
                    Icons.Rounded.Add,
                    Modifier.padding(20.dp).fillMaxWidth().testTag("agregar-comercio"),
                ) {
                    elige = true
                }
            }
            item {
                Text(
                    if (e.z.servidor.activo) "Revisamos cada solicitud antes de activarla."
                    else
                        "Sin servidor conectado, este modo es de prueba: lo que publiques se ve solo en este teléfono.",
                    Modifier.padding(horizontal = 20.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (elige)
        ModalBottomSheet({ elige = false }, sheetState = rememberModalBottomSheetState(true)) {
            ElegirLocal(a) {
                nuevo = it
                elige = false
            }
        }
    nuevo?.let { n ->
        AlertDialog(
            { nuevo = null },
            title = { Text("Administrar ${n.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Deja un teléfono o correo del local para comprobar que lo representas.")
                    OutlinedTextField(
                        contacto,
                        { contacto = it.take(80) },
                        label = { Text("Contacto del local") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    {
                        e.solicitarComercio(n, contacto)
                        nuevo = null
                    },
                    enabled = contacto.trim().length >= 5,
                ) {
                    Text("Solicitar")
                }
            },
            dismissButton = { TextButton({ nuevo = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun EstadoComercio(s: String) =
    when (s) {
        "APROBADO" -> Insignia("ACTIVO", Tono.Turquesa)
        "PENDIENTE" -> Insignia("EN REVISIÓN", Tono.Sol)
        "PRUEBA" -> Insignia("PRUEBA", Tono.Sol)
        else -> Insignia("NO APROBADO", Tono.Coral)
    }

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
                                ok = e.z.programa.validar(cod, s!!, aCentavos(compra) ?: 0).mensaje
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormularioPromo(c: Comercio, u: String, cerrar: () -> Unit, listo: (Promo) -> Unit) {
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
