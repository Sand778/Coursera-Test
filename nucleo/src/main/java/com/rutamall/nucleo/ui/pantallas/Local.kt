package com.rutamall.nucleo.ui.pantallas

import android.content.Intent
import android.net.Uri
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
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*

fun aCentavos(t: String): Long? =
    t.trim()
        .removePrefix("$")
        .replace(',', '.')
        .toBigDecimalOrNull()
        ?.takeIf { it.signum() > 0 && it < java.math.BigDecimal(100_000) }
        ?.movePointRight(2)
        ?.setScale(0, java.math.RoundingMode.HALF_UP)
        ?.toLong()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaLocal(e: Estado, nav: NavHostController, id: String) {
    val ab by e.abierto.collectAsStateWithLifecycle()
    val a = ab ?: return
    val l =
        a.mall.porId[id]
            ?: return Column {
                Encabezado("Local", { nav.popBackStack() })
                Vacio(
                    Icons.Rounded.SearchOff,
                    "Este local ya no aparece",
                    "Cambió en la última actualización del directorio.",
                )
            }
    LaunchedEffect(id) { e.z.ajustes.visito(id) }
    val q = e.z.db.q()
    val u by e.usuario.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val resenas by remember(id) { q.resenas(id) }.collectAsStateWithLifecycle(emptyList())
    val comentarios by remember(id) { q.comentarios(id) }.collectAsStateWithLifecycle(emptyList())
    val precios by remember(id) { q.precios(id) }.collectAsStateWithLifecycle(emptyList())
    val promos by remember(id) { q.promosDe(id) }.collectAsStateWithLifecycle(emptyList())
    val gasto by remember(id) { q.gasto(id) }.collectAsStateWithLifecycle(null)
    val favs by e.favoritos.collectAsStateWithLifecycle()
    var opina by remember { mutableStateOf(false) }
    var precio by remember { mutableStateOf(false) }
    var pregunta by remember { mutableStateOf("") }
    var responde by remember { mutableStateOf<Comentario?>(null) }
    val fav = favs.any { it.localId == id }
    val prom = resenas.map { it.estrellas }.average()
    val c = l.categoria
    val sobre = c.tinte.encima()
    val ahora = System.currentTimeMillis()
    fun abrir(uri: String, accion: String = Intent.ACTION_VIEW) = runCatching {
        ctx.startActivity(Intent(accion, Uri.parse(uri)))
    }
        .onFailure { e.avisa("No hay una app para abrir esto.") }
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                    .background(c.tinte)
                    .mola(listOf(Color.White), 7.dp, .28f)
                    .statusBarsPadding()
                    .padding(bottom = 20.dp)
            ) {
                CompositionLocalProvider(LocalContentColor provides sobre) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
                        IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") }
                        Spacer(Modifier.weight(1f))
                        IconButton({ e.favorito(l) }) {
                            Icon(
                                if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                if (fav) "Quitar de favoritos" else "Guardar en favoritos",
                            )
                        }
                        IconButton({
                            runCatching {
                                ctx.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND)
                                            .setType("text/plain")
                                            .putExtra(
                                                Intent.EXTRA_TEXT,
                                                "${l.name} en ${a.mall.name}: ${l.donde(a.mall)}\n" +
                                                    "https://www.google.com/maps/search/?api=1&query=${l.lat},${l.lon}",
                                            ),
                                        "Compartir",
                                    )
                                )
                            }
                        }) {
                            Icon(Icons.Rounded.Share, "Compartir")
                        }
                    }
                    Column(
                        Modifier.padding(horizontal = 20.dp).padding(top = 26.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(c.icono, null, Modifier.size(19.dp))
                            Text(c.titulo, style = MaterialTheme.typography.labelLarge)
                        }
                        Text(
                            l.name,
                            style = MaterialTheme.typography.displaySmall,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(l.donde(a.mall), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        item {
            Column(
                Modifier.padding(horizontal = 20.dp).padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotonSol("Cómo llegar", Icons.Rounded.Directions, Modifier.weight(1f).testTag("como-llegar")) {
                        nav.navigate("ruta/$id")
                    }
                    OutlinedButton(
                        {
                            e.localPedido = id
                            nav.pestana("mapa")
                        },
                        Modifier.heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Rounded.Map, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Mapa")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    AssistChip(
                        { nav.navigate("factura/$id") },
                        { Text("Registrar compra") },
                        leadingIcon = { Icon(Icons.Rounded.PhotoCamera, null, Modifier.size(18.dp)) },
                    )
                    if (l.phone.isNotEmpty())
                        AssistChip(
                            { abrir("tel:${l.phone.filter { it.isDigit() || it == '+' }}", Intent.ACTION_DIAL) },
                            { Text("Llamar") },
                            leadingIcon = { Icon(Icons.Rounded.Call, null, Modifier.size(18.dp)) },
                        )
                    if (l.url.isNotEmpty())
                        AssistChip(
                            { abrir(l.url) },
                            { Text("Página web") },
                            leadingIcon = { Icon(Icons.Rounded.Language, null, Modifier.size(18.dp)) },
                        )
                }
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val h = l.hours ?: a.mall.hours
                        apertura(h)?.let {
                            Dato(
                                it.texto,
                                Icons.Rounded.Schedule,
                                if (it.abierto) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.secondary,
                            )
                        }
                        horarioTexto(h).forEach { (d, t) ->
                            Row(Modifier.padding(start = 26.dp)) {
                                Text(d, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text(t, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        if (l.hours == null)
                            Text(
                                "Horario general del mall.",
                                Modifier.padding(start = 26.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        HorizontalDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Dato(
                                    when (l.conf) {
                                        4 -> "Posición corregida en sitio"
                                        3 -> "Posición GPS de OpenStreetMap"
                                        2 -> "Ubicado por su número o por el plano"
                                        else -> "Posición aproximada en su piso"
                                    },
                                    Icons.Rounded.Place,
                                )
                                Text(
                                    "%.6f, %.6f".format(java.util.Locale.US, l.lat, l.lon),
                                    Modifier.padding(start = 26.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton({ nav.navigate("corregir/$id") }) { Text("Corregir") }
                        }
                    }
                }
            }
        }
        val vivas = promos.filter { it.activa && it.hasta > ahora && it.desde <= ahora }
        if (vivas.isNotEmpty()) {
            item { Seccion("Promociones") }
            items(vivas, key = { it.id }) { p ->
                Column(Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                    TarjetaPromo(p, l, null, Modifier.fillMaxWidth()) {}
                    if (p.detalle.isNotEmpty())
                        Text(
                            p.detalle,
                            Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    Button(
                        {
                            e.hacer {
                                val k = e.z.programa.usarPromo(u!!.id, p)
                                nav.navigate("codigo/${k.id}")
                            }
                        },
                        Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Usar esta promoción")
                    }
                }
            }
        }

        item { Seccion("Precios", accion = "Agregar") { precio = true } }
        item {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (precios.isEmpty() && gasto == null)
                    Text(
                        "Nadie ha reportado precios aquí. Agrega uno y ayuda a saber cuánto cuesta.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                else
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (precios.isNotEmpty())
                            Cifra(
                                dolares(precios.map { it.centavos }.average().toLong()),
                                "costo promedio · ${precios.size} " +
                                    if (precios.size == 1) "producto" else "productos",
                                Tono.Turquesa,
                                Modifier.weight(1f),
                            )
                        gasto?.let {
                            Cifra(
                                dolares(it.promedio.toLong()),
                                "gasto por visita · ${it.cuantos} ${if (it.cuantos == 1) "factura" else "facturas"}",
                                Tono.Sol,
                                Modifier.weight(1f),
                            )
                        }
                    }
            }
        }
        items(precios, key = { it.id }) { p ->
            Row(Modifier.padding(horizontal = 20.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(p.producto, Modifier.weight(1f, false), style = MaterialTheme.typography.titleSmall)
                        if (p.oficial) Insignia("DE LA TIENDA", Tono.Turquesa)
                        if (p.demo) Ejemplo()
                    }
                    Text(
                        "${p.nombre} · ${hace(p.fecha)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(dolares(p.centavos), style = MaterialTheme.typography.titleMedium)
                if (p.usuarioId == u?.id)
                    IconButton({ e.borrarPrecio(p) }) {
                        Icon(Icons.Rounded.DeleteOutline, "Borrar ${p.producto}", Modifier.size(20.dp))
                    }
            }
        }

        item {
            Seccion("Reseñas", accion = if (resenas.any { it.usuarioId == u?.id }) "Editar la mía" else "Escribir") {
                opina = true
            }
        }
        item {
            if (resenas.isEmpty())
                Text(
                    "Sé la primera persona en opinar sobre ${l.name}.",
                    Modifier.padding(horizontal = 20.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            else
                Row(
                    Modifier.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("%.1f".format(prom), style = MaterialTheme.typography.displayMedium)
                        Estrellas(prom)
                        Text(
                            if (resenas.size == 1) "1 reseña" else "${resenas.size} reseñas",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (n in 5 downTo 1) Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("$n", Modifier.width(16.dp), style = MaterialTheme.typography.labelSmall)
                            LinearProgressIndicator(
                                { resenas.count { it.estrellas == n } / resenas.size.toFloat() },
                                Modifier.weight(1f).height(8.dp).clip(CircleShape),
                                color = Color(0xFFF0A400),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                drawStopIndicator = {},
                            )
                        }
                    }
                }
        }
        items(resenas, key = { it.id }) { r ->
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Avatar(r.nombre)
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Text(
                            r.nombre,
                            Modifier.weight(1f, false),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (r.demo) Ejemplo()
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Estrellas(r.estrellas.toDouble(), 14.dp)
                        Text(
                            hace(r.fecha),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (r.texto.isNotEmpty())
                        Text(r.texto, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
                }
                if (r.usuarioId == u?.id)
                    IconButton({ e.borrarOpinion(r) }) {
                        Icon(Icons.Rounded.DeleteOutline, "Borrar mi reseña", Modifier.size(20.dp))
                    }
            }
        }

        item { Seccion("Comentarios y preguntas") }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                responde?.let {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Respondes a ${it.nombre}",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        TextButton({ responde = null }) { Text("Cancelar") }
                    }
                }
                OutlinedTextField(
                    pregunta,
                    { pregunta = it.take(400) },
                    Modifier.fillMaxWidth(),
                    placeholder = { Text(if (responde == null) "Pregunta o comenta algo" else "Tu respuesta") },
                    shape = RoundedCornerShape(16.dp),
                    trailingIcon = {
                        IconButton(
                            {
                                e.comentar(l, pregunta, responde?.id)
                                pregunta = ""
                                responde = null
                            },
                            enabled = pregunta.isNotBlank(),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, "Enviar")
                        }
                    },
                )
            }
        }
        val hilos = comentarios.filter { it.respuestaA == null }
        items(hilos, key = { it.id }) { k ->
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                FilaComentario(k, u?.id, { responde = k }) { e.borrarComentario(k) }
                comentarios
                    .filter { it.respuestaA == k.id }
                    .sortedBy { it.fecha }
                    .forEach { r ->
                        Box(Modifier.padding(start = 42.dp, top = 8.dp)) {
                            FilaComentario(r, u?.id, null) { e.borrarComentario(r) }
                        }
                    }
            }
        }
    }
    if (opina) {
        val mia = resenas.firstOrNull { it.usuarioId == u?.id }
        var n by remember { mutableIntStateOf(mia?.estrellas ?: 0) }
        var t by remember { mutableStateOf(mia?.texto.orEmpty()) }
        AlertDialog(
            { opina = false },
            title = { Text("Tu reseña de ${l.name}") },
            text = {
                Column {
                    Row(Modifier.selectableGroup()) {
                        for (i in 1..5) IconButton({ n = i }, Modifier.size(46.dp).testTag("estrella-$i")) {
                            Icon(
                                if (i <= n) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                "$i ${if (i == 1) "estrella" else "estrellas"}",
                                Modifier.size(34.dp),
                                tint = Color(0xFFF0A400),
                            )
                        }
                    }
                    OutlinedTextField(
                        t,
                        { t = it.take(600) },
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        label = { Text("Cuenta tu experiencia (opcional)") },
                        minLines = 3,
                    )
                }
            },
            confirmButton = {
                TextButton({ e.opinar(l, n, t) { opina = false } }, enabled = n > 0) { Text("Publicar") }
            },
            dismissButton = { TextButton({ opina = false }) { Text("Cancelar") } },
        )
    }
    if (precio)
        DialogoPrecio({ precio = false }) { p, k ->
            e.agregarPrecio(l, p, k)
            precio = false
        }
}

@Composable
fun DialogoPrecio(cerrar: () -> Unit, listo: (String, Long) -> Unit) {
    var p by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }
    val v = aCentavos(c)
    AlertDialog(
        cerrar,
        title = { Text("Agregar un precio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    p,
                    { p = it.take(60) },
                    label = { Text("Producto") },
                    placeholder = { Text("Combo de tacos") },
                    singleLine = true,
                )
                OutlinedTextField(
                    c,
                    { c = it.take(9) },
                    label = { Text("Precio") },
                    prefix = { Text("$") },
                    singleLine = true,
                    isError = c.isNotEmpty() && v == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = { TextButton({ listo(p, v!!) }, enabled = p.isNotBlank() && v != null) { Text("Agregar") } },
        dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
    )
}

@Composable
private fun Cifra(n: String, t: String, c: Color, modifier: Modifier) =
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = c, contentColor = Tono.Tinta) {
        Column(Modifier.padding(14.dp)) {
            Text(n, style = MaterialTheme.typography.headlineMedium)
            Text(t, style = MaterialTheme.typography.bodySmall)
        }
    }

@Composable
private fun FilaComentario(k: Comentario, yo: String?, responder: (() -> Unit)?, borrar: () -> Unit) =
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Avatar(k.nombre, 30.dp)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    k.nombre,
                    Modifier.weight(1f, false),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    hace(k.fecha),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (k.demo) Ejemplo()
            }
            Text(k.texto, style = MaterialTheme.typography.bodyMedium)
            if (responder != null) TextButton(responder, contentPadding = PaddingValues(0.dp)) { Text("Responder") }
        }
        if (k.usuarioId == yo) IconButton(borrar) { Icon(Icons.Rounded.DeleteOutline, "Borrar", Modifier.size(20.dp)) }
    }
