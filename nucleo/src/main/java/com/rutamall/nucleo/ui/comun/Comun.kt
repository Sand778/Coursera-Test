package com.rutamall.nucleo.ui.comun

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.StarHalf
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.*
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Resumen
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.tema.Tono
import kotlin.math.min
import kotlinx.coroutines.flow.take

/** Motivo de líneas concéntricas que se asoma por la esquina de las cabeceras. */
fun Modifier.mola(
    colores: List<Color> = listOf(Tono.Coral, Tono.Sol, Tono.Turquesa),
    grosor: Dp = 7.dp,
    alfa: Float = 1f,
    izquierda: Boolean = false,
    anillos: Int = 6,
    tope: Dp = 230.dp,
) = drawBehind {
    // con letra grande la caja crece, pero los anillos no: llegarían hasta el texto
    val alto = min(size.height, tope.toPx())
    val g = grosor.toPx()
    val paso = g * 2.1f
    val base = Size(alto * .16f, alto * .16f)
    val cx = if (izquierda) alto * .1f else size.width - alto * .18f
    val cy = alto * .22f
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
            if (atras != null)
                IconButton(atras) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, txt(R.string.comun_volver)) }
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
        txt(R.string.comun_ejemplo),
        MaterialTheme.colorScheme.surfaceContainerHighest,
        frente = MaterialTheme.colorScheme.onSurfaceVariant,
    )

@Composable
fun Redondel(icono: ImageVector, color: Color, tam: Dp = 44.dp, modifier: Modifier = Modifier) =
    Box(
        modifier.size(tam).clip(RoundedCornerShape(tam * .32f)).background(color),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icono, null, Modifier.size(tam * .54f), tint = color.encima(3f))
    }

@Composable
fun Estrellas(n: Double, tam: Dp = 16.dp, modifier: Modifier = Modifier) =
    Row(modifier.semantics { contentDescription = txt(R.string.comun_de_5_estrellas, "%.1f".format(n)) }) {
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
    oferta: Boolean = false,
    nuevo: Boolean = false,
    anuncio: Boolean = false,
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
                if (anuncio) EtiquetaAnuncio()
                if (nuevo) Insignia(txt(R.string.comun_nuevo), Tono.Turquesa, frente = Tono.Tinta)
                if (oferta) Insignia(txt(R.string.comun_oferta), Tono.Coral, frente = Tono.Tinta)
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

/** Cabecera de color con las esquinas redondeadas y el motivo de mola. */
@Composable
fun Cabecera(
    color: Color = Tono.Tinta,
    lineas: List<Color> = listOf(Tono.Coral, Tono.Sol, Tono.Turquesa),
    alfa: Float = 1f,
    anillos: Int = 6,
    contenido: @Composable ColumnScope.() -> Unit,
) =
    Surface(
        color = color,
        contentColor = color.encima(),
        shape = RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().mola(lineas, alfa = alfa, anillos = anillos).statusBarsPadding(),
            content = contenido,
        )
    }
