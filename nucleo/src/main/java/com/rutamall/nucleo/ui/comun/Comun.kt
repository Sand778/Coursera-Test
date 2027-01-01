package com.rutamall.nucleo.ui.comun

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.StarHalf
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.ui.tema.Tono
import java.time.Instant
import java.time.temporal.ChronoUnit

fun colorHex(s: String, o: Color = Tono.Cobalto) = runCatching {
    Color(android.graphics.Color.parseColor(s))
}
    .getOrDefault(o)

val Categoria.tinte
    get() = Color(color)

/** Sobre este color, ¿se lee mejor blanco o tinta? */
fun Color.encima() = if (luminance() > .42f) Tono.Tinta else Color.White

val Categoria.icono: ImageVector
    get() =
        when (this) {
            Categoria.COMIDA -> Icons.Rounded.Restaurant
            Categoria.CAFE -> Icons.Rounded.LocalCafe
            Categoria.MODA -> Icons.Rounded.Checkroom
            Categoria.CALZADO -> Icons.AutoMirrored.Rounded.DirectionsWalk
            Categoria.DEPORTES -> Icons.Rounded.SportsSoccer
            Categoria.TECNOLOGIA -> Icons.Rounded.PhoneIphone
            Categoria.BELLEZA -> Icons.Rounded.Spa
            Categoria.JOYERIA -> Icons.Rounded.Diamond
            Categoria.ACCESORIOS -> Icons.Rounded.Visibility
            Categoria.DEPARTAMENTOS -> Icons.Rounded.Store
            Categoria.HOGAR -> Icons.Rounded.Handyman
            Categoria.SUPERMERCADO -> Icons.Rounded.ShoppingCart
            Categoria.NINOS -> Icons.Rounded.Toys
            Categoria.ENTRETENIMIENTO -> Icons.Rounded.TheaterComedy
            Categoria.SALUD -> Icons.Rounded.MedicalServices
            Categoria.BANCOS -> Icons.Rounded.AccountBalance
            Categoria.SERVICIOS -> Icons.Rounded.RoomService
            Categoria.REGALOS -> Icons.Rounded.CardGiftcard
            Categoria.AUTOMOTRIZ -> Icons.Rounded.DirectionsCar
            Categoria.MASCOTAS -> Icons.Rounded.Pets
        }

fun iconoServicio(k: String): ImageVector =
    when (k) {
        "wc" -> Icons.Rounded.Wc
        "atm" -> Icons.Rounded.LocalAtm
        "elevator" -> Icons.Rounded.Elevator
        "escalator" -> Icons.Rounded.Escalator
        "stairs" -> Icons.Rounded.Stairs
        "exit" -> Icons.Rounded.MeetingRoom
        "info" -> Icons.Rounded.Info
        "chapel" -> Icons.Rounded.Church
        else -> Icons.Rounded.Place
    }

fun colorServicio(k: String): Color =
    when (k) {
        "wc" -> Color(0xFF2563EB)
        "atm" -> Color(0xFF14804A)
        "elevator" -> Color(0xFF6D28D9)
        "escalator" -> Color(0xFFB4460A)
        "exit" -> Color(0xFF0F766E)
        "info" -> Color(0xFF1D4ED8)
        else -> Color(0xFF7A4B12)
    }

/** Los pasillos de Albrook se llaman como animales; el dibujo ayuda a reconocer el rótulo real. */
fun animal(zona: String) =
    when (zona) {
        "Dino" -> "🦕"
        "Cebra" -> "🦓"
        "León" -> "🦁"
        "Hipopótamo" -> "🦛"
        "Rinoceronte" -> "🦏"
        "Elefante" -> "🐘"
        "Tigre" -> "🐯"
        "Oso Panda" -> "🐼"
        "Canguro" -> "🦘"
        "Pingüino" -> "🐧"
        "Delfín" -> "🐬"
        "Koala" -> "🐨"
        "Orca" -> "🐋"
        else -> ""
    }

/** Dónde queda, en una línea: "Segundo Nivel · Local B-134". */
fun Local.donde(m: Mall?) =
    listOfNotNull(
            m?.nombrePiso(piso),
            zone.takeIf { it.isNotEmpty() }?.let { z -> if (animal(z).isEmpty()) z else "Pasillo $z ${animal(z)}" },
            unit.takeIf { it.isNotEmpty() }?.let { if (it.startsWith("Kiosco")) it else "Local $it" },
        )
        .joinToString(" · ")

/** Motivo de líneas concéntricas que se asoma por la esquina de las cabeceras. */
fun Modifier.mola(
    colores: List<Color> = listOf(Tono.Coral, Tono.Sol, Tono.Turquesa),
    grosor: Dp = 7.dp,
    alfa: Float = 1f,
    izquierda: Boolean = false,
    anillos: Int = 6,
) = drawBehind {
    val g = grosor.toPx()
    val paso = g * 2.1f
    val base = Size(size.height * .16f, size.height * .16f)
    val cx = if (izquierda) size.height * .1f else size.width - size.height * .18f
    val cy = size.height * .22f
    for (i in 0 until anillos) {
        val w = base.width + i * paso * 2
        val h = base.height + i * paso * 2
        drawRoundRect(
            colores[i % colores.size].copy(alpha = alfa * (1f - i * .11f)),
            Offset(cx - w / 2, cy - h / 2),
            Size(w, h),
            CornerRadius(w * .32f),
            style = Stroke(g),
        )
    }
}

@Composable
fun Encabezado(
    titulo: String,
    atras: (() -> Unit)? = null,
    color: Color = Tono.Tinta,
    acciones: @Composable RowScope.() -> Unit = {},
) =
    Surface(color = color, contentColor = color.encima()) {
        Row(
            Modifier.fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = if (atras != null) 4.dp else 20.dp, vertical = 8.dp)
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (atras != null) IconButton(atras) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") }
            Text(
                titulo,
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            acciones()
        }
    }

@Composable
fun Seccion(titulo: String, modifier: Modifier = Modifier, accion: String? = null, alTocar: () -> Unit = {}) =
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 22.dp, bottom = 8.dp).heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(titulo, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        if (accion != null) TextButton(alTocar) { Text(accion) }
    }

@Composable
fun Insignia(texto: String, fondo: Color, modifier: Modifier = Modifier, frente: Color = fondo.encima()) =
    Text(
        texto,
        modifier.clip(RoundedCornerShape(7.dp)).background(fondo).padding(horizontal = 7.dp, vertical = 2.dp),
        color = frente,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
    )

@Composable
fun Ejemplo() =
    Insignia(
        "EJEMPLO",
        MaterialTheme.colorScheme.surfaceContainerHighest,
        frente = MaterialTheme.colorScheme.onSurfaceVariant,
    )

@Composable
fun Redondel(icono: ImageVector, color: Color, tam: Dp = 44.dp, modifier: Modifier = Modifier) =
    Box(
        modifier.size(tam).clip(RoundedCornerShape(tam * .32f)).background(color),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icono, null, Modifier.size(tam * .54f), tint = color.encima())
    }

@Composable
fun Estrellas(n: Double, tam: Dp = 16.dp, modifier: Modifier = Modifier) =
    Row(modifier.semantics { contentDescription = "%.1f de 5 estrellas".format(n) }) {
        for (i in 1..5) Icon(
            when {
                n >= i - .25 -> Icons.Rounded.Star
                n >= i - .75 -> Icons.AutoMirrored.Rounded.StarHalf
                else -> Icons.Rounded.StarBorder
            },
            null,
            Modifier.size(tam),
            tint = Color(0xFFF0A400),
        )
    }

@Composable
fun FilaLocal(
    l: Local,
    mall: Mall?,
    extra: String? = null,
    resumen: Resumen? = null,
    promo: Boolean = false,
    alTocar: () -> Unit,
    modifier: Modifier = Modifier,
    fin: @Composable (() -> Unit)? = null,
) =
    Row(
        modifier.fillMaxWidth().clickable(onClick = alTocar).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Redondel(l.categoria.icono, l.categoria.tinte)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    l.name,
                    Modifier.weight(1f, false),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (promo) Insignia("PROMO", Tono.Coral, frente = Tono.Tinta)
            }
            Text(
                l.donde(mall),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (resumen != null || extra != null)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    resumen?.let {
                        Estrellas(it.promedio, 13.dp)
                        Text(
                            "${"%.1f".format(it.promedio)} (${it.cuantas})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    extra?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
        }
        fin?.invoke()
    }

@Composable
fun Vacio(
    icono: ImageVector,
    titulo: String,
    texto: String,
    modifier: Modifier = Modifier,
    boton: String? = null,
    alTocar: () -> Unit = {},
) =
    Column(
        modifier.fillMaxWidth().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(84.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icono, null, Modifier.size(38.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text(titulo, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            texto,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (boton != null) Button(alTocar, Modifier.padding(top = 6.dp)) { Text(boton) }
    }

@Composable
fun BotonSol(
    texto: String,
    icono: ImageVector? = null,
    modifier: Modifier = Modifier,
    activo: Boolean = true,
    alTocar: () -> Unit,
) =
    Button(
        alTocar,
        modifier.heightIn(min = 52.dp),
        enabled = activo,
        shape = RoundedCornerShape(16.dp),
        colors =
            ButtonDefaults.buttonColors(
                Tono.Sol,
                Tono.Tinta,
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        contentPadding = PaddingValues(horizontal = 20.dp),
    ) {
        if (icono != null) {
            Icon(icono, null, Modifier.size(21.dp))
            Spacer(Modifier.width(9.dp))
        }
        Text(texto, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

@Composable
fun Dato(texto: String, icono: ImageVector, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icono, null, Modifier.size(18.dp), tint = color)
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = color)
    }

@Composable
fun Avatar(nombre: String, tam: Dp = 38.dp, color: Int = nombre.sumOf { it.code }) {
    val cs = listOf(Tono.Coral, Tono.Sol, Tono.Turquesa, Color(0xFF7C9BFF), Color(0xFFE99BE0), Color(0xFF9BD66B))
    val f = cs[color % cs.size]
    Box(Modifier.size(tam).clip(CircleShape).background(f), contentAlignment = Alignment.Center) {
        Text(
            nombre.take(1).uppercase(),
            color = Tono.Tinta,
            fontWeight = FontWeight.Bold,
            style = if (tam > 50.dp) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleMedium,
        )
    }
}

fun hace(ms: Long, ahora: Long = System.currentTimeMillis()): String {
    val d =
        ChronoUnit.DAYS.between(
            Instant.ofEpochMilli(ms).atZone(ZONA_PANAMA).toLocalDate(),
            Instant.ofEpochMilli(ahora).atZone(ZONA_PANAMA).toLocalDate(),
        )
    return when {
        d <= 0L -> "hoy"
        d == 1L -> "ayer"
        d < 30 -> "hace $d días"
        d < 60 -> "hace un mes"
        d < 365 -> "hace ${d / 30} meses"
        else -> "hace más de un año"
    }
}

fun Promo.resumen() =
    when (tipo) {
        "PORCENTAJE" -> "$valor %"
        "MONTO" -> "−${dolares(valor).removeSuffix(".00")}"
        "DOS_POR_UNO" -> "2x1"
        else -> "Gratis"
    }

fun codigoQr(texto: String, lado: Int = 640): ImageBitmap {
    val m = QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, lado, lado, mapOf(EncodeHintType.MARGIN to 1))
    val px = IntArray(lado * lado) { if (m[it % lado, it / lado]) 0xFF101B3B.toInt() else -1 }
    return android.graphics.Bitmap.createBitmap(px, lado, lado, android.graphics.Bitmap.Config.ARGB_8888)
        .asImageBitmap()
}

/** Número que sube contando, para los puntos. */
@Composable
fun contando(meta: Long): Long {
    val a = remember { Animatable(0f) }
    LaunchedEffect(meta) { a.animateTo(meta.toFloat(), tween(900, easing = FastOutSlowInEasing)) }
    return if (a.isRunning) a.value.toLong() else if (a.value == meta.toFloat()) meta else a.value.toLong()
}

/** ¿La persona pidió menos movimiento en su teléfono? */
@Composable
fun sinMovimiento(): Boolean {
    val c = LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(
            c.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
}
