package com.minerobtc.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minerobtc.android.core.Format
import com.minerobtc.android.core.HistoryPoint
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** Redondea hacia arriba a un valor "redondo" (1, 1,2, 1,5, 2, 2,5, 3, 4, 5, 6, 8 × 10ⁿ) para el eje. */
internal fun niceCeil(value: Double): Double {
    if (value <= 0) return 1.0
    val exponent = floor(log10(value))
    val base = 10.0.pow(exponent)
    val fraction = value / base
    val nice = listOf(1.0, 1.2, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0).first { fraction <= it + 1e-9 }
    return nice * base
}

/** Velocidad abreviada para las etiquetas del eje ("400 k", "1,2 M"). */
internal fun shortRate(value: Double): String = when {
    value >= 1e9 -> "${Format.decimal(value / 1e9, if (value % 1e9 == 0.0) 0 else 1)} G"
    value >= 1e6 -> "${Format.decimal(value / 1e6, if (value % 1e6 == 0.0) 0 else 1)} M"
    value >= 1e3 -> "${Format.decimal(value / 1e3, if (value % 1e3 == 0.0) 0 else 1)} k"
    else -> Format.integer(value)
}

/**
 * Gráfica de línea de la velocidad. Una sola serie (sin leyenda), cuadrícula discreta,
 * línea de 2 dp y, al tocar o deslizar, una cruz con el valor exacto del punto.
 * Los huecos (pausas o minería detenida) cortan la línea en vez de inventar datos.
 */
@Composable
fun HashrateChart(points: List<HistoryPoint>, modifier: Modifier = Modifier) {
    val c = Tokens.colors
    val measurer = rememberTextMeasurer()
    var selected by remember { mutableStateOf<Int?>(null) }
    val hasData = points.size >= 2 && points.any { it.hashrate > 0 }

    if (!hasData) {
        Box(modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
            Text(
                "Todavía no hay datos.\nLa gráfica se llena mientras el teléfono mina.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    val maxValue = points.maxOf { it.hashrate }
    val average = points.filter { it.hashrate > 0 }.map { it.hashrate }.average()
    val top = niceCeil(maxValue * 1.1)
    val t0 = points.first().timeMillis
    val t1 = points.last().timeMillis.coerceAtLeast(t0 + 1)
    val labelStyle = TextStyle(fontSize = 11.sp, color = c.textSecondary)
    val description = "Gráfica de velocidad de la última hora: promedio ${Format.hashrate(average)}, " +
        "máximo ${Format.hashrate(maxValue)}. Toca la gráfica para ver cada punto."

    Canvas(
        modifier
            .fillMaxWidth()
            .height(200.dp)
            .semantics { contentDescription = description }
            .pointerInput(points) {
                detectTapGestures(onPress = { offset ->
                    selected = nearestIndex(points, offset.x, size.width.toFloat(), 44.dp.toPx(), t0, t1)
                    tryAwaitRelease()
                })
            }
            .pointerInput(points) {
                detectDragGestures(
                    onDragStart = { selected = nearestIndex(points, it.x, size.width.toFloat(), 44.dp.toPx(), t0, t1) },
                    onDrag = { change, _ -> selected = nearestIndex(points, change.position.x, size.width.toFloat(), 44.dp.toPx(), t0, t1) },
                )
            },
    ) {
        val leftPad = 44.dp.toPx()
        val bottomPad = 22.dp.toPx()
        val topPad = 8.dp.toPx()
        val plotW = size.width - leftPad
        val plotH = size.height - bottomPad - topPad
        fun x(t: Long) = leftPad + (t - t0).toFloat() / (t1 - t0).toFloat() * plotW
        fun y(v: Double) = topPad + plotH - (v / top).toFloat() * plotH

        // Cuadrícula y eje Y (0, mitad, máximo).
        for (i in 0..2) {
            val value = top * i / 2
            val yy = y(value)
            drawLine(if (i == 0) c.baseline else c.gridline, Offset(leftPad, yy), Offset(size.width, yy), strokeWidth = 1.dp.toPx())
            val label = measurer.measure(shortRate(value), labelStyle)
            drawText(label, topLeft = Offset(leftPad - label.size.width - 6.dp.toPx(), yy - label.size.height / 2f))
        }

        // Eje X: hora de inicio, mitad y fin (sin repetir etiquetas iguales).
        val times = listOf(t0, (t0 + t1) / 2, t1)
        var lastText = ""
        times.forEachIndexed { i, t ->
            val text = Format.time(t).substring(0, 5)
            if (text == lastText) return@forEachIndexed
            lastText = text
            val label = measurer.measure(text, labelStyle)
            val xx = when (i) {
                0 -> leftPad
                2 -> size.width - label.size.width
                else -> x(t) - label.size.width / 2f
            }
            drawText(label, topLeft = Offset(xx, size.height - label.size.height))
        }

        // Línea (cortada en los huecos de más de 15 s) y área suave debajo.
        val line = Path()
        val area = Path()
        var started = false
        var segmentStartX = 0f
        var prevX = 0f
        var prevT = 0L
        fun closeArea() {
            area.lineTo(prevX, y(0.0))
            area.lineTo(segmentStartX, y(0.0))
            area.close()
        }
        for (p in points) {
            val px = x(p.timeMillis)
            val py = y(p.hashrate)
            if (!started || p.timeMillis - prevT > 15_000) {
                if (started) closeArea()
                line.moveTo(px, py)
                area.moveTo(px, py)
                segmentStartX = px
                started = true
            } else {
                line.lineTo(px, py)
                area.lineTo(px, py)
            }
            prevX = px
            prevT = p.timeMillis
        }
        closeArea()
        drawPath(area, Brush.verticalGradient(listOf(c.series1.copy(alpha = 0.18f), c.series1.copy(alpha = 0.0f)),
            startY = topPad, endY = topPad + plotH))
        drawPath(line, c.series1, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Cruz y burbuja con el valor del punto tocado.
        selected?.let { index ->
            val p = points.getOrNull(index) ?: return@let
            val px = x(p.timeMillis)
            val py = y(p.hashrate)
            drawLine(c.baseline, Offset(px, topPad), Offset(px, topPad + plotH), strokeWidth = 1.dp.toPx())
            drawCircle(c.surface1, radius = 6.dp.toPx(), center = Offset(px, py))
            drawCircle(c.series1, radius = 4.dp.toPx(), center = Offset(px, py))
            val text = "${Format.time(p.timeMillis)} · ${Format.hashrate(p.hashrate)}"
            val label = measurer.measure(text, TextStyle(fontSize = 12.sp, color = c.textPrimary))
            val padH = 8.dp.toPx()
            val padV = 5.dp.toPx()
            val boxW = label.size.width + padH * 2
            val boxH = label.size.height + padV * 2
            val bx = (px - boxW / 2).coerceIn(leftPad, size.width - boxW)
            val by = topPad
            drawRoundRect(c.surface2, Offset(bx, by), Size(boxW, boxH), CornerRadius(6.dp.toPx()))
            drawRoundRect(c.border, Offset(bx, by), Size(boxW, boxH), CornerRadius(6.dp.toPx()), style = Stroke(1.dp.toPx()))
            drawText(label, topLeft = Offset(bx + padH, by + padV))
        }
    }
}

private fun nearestIndex(points: List<HistoryPoint>, xPos: Float, width: Float, leftPad: Float, t0: Long, t1: Long): Int {
    val fraction = ((xPos - leftPad) / (width - leftPad).coerceAtLeast(1f)).coerceIn(0f, 1f)
    val target = t0 + ((t1 - t0) * fraction).toLong()
    var best = 0
    var bestDist = Long.MAX_VALUE
    points.forEachIndexed { i, p ->
        val d = kotlin.math.abs(p.timeMillis - target)
        if (d < bestDist) {
            bestDist = d
            best = i
        }
    }
    return best
}
