package app.inversia.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.inversia.core.Estimate
import app.inversia.core.ValuePoint
import app.inversia.ui.Format
import app.inversia.ui.theme.Inversia

/**
 * Línea de valor en el tiempo. Al arrastrar horizontalmente muestra el valor de ese día;
 * el desplazamiento vertical de la pantalla sigue funcionando encima de la gráfica.
 */
@Composable
fun ValueChart(points: List<ValuePoint>, modifier: Modifier = Modifier, height: Int = 180) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val line = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.background
    val grid = Inversia.money.grid
    if (points.size < 2) {
        Box(modifier.fillMaxWidth().height(height.dp), contentAlignment = Alignment.Center) {
            Text(
                "La gráfica aparecerá cuando haya al menos dos días de historia.",
                style = MaterialTheme.typography.bodyMedium, color = ink, textAlign = TextAlign.Center,
            )
        }
        return
    }
    val min = remember(points) { points.minOf { it.value } }
    val max = remember(points) { points.maxOf { it.value } }
    var picked by remember(points) { mutableStateOf<Int?>(null) }
    val summary = "Gráfica del ${Format.day(points.first().epochSeconds)} al ${Format.day(points.last().epochSeconds)}: " +
        "de ${Format.usd(points.first().value)} a ${Format.usd(points.last().value)}. " +
        "Mínimo ${Format.usd(min)}, máximo ${Format.usd(max)}."

    Column(modifier.fillMaxWidth().semantics { contentDescription = summary }) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.SpaceBetween) {
            val p = picked?.let { points[it] }
            Text(
                if (p != null) "${Format.day(p.epochSeconds)}: ${Format.usd(p.value)}" else "Máximo ${Format.usd(max)}",
                style = MaterialTheme.typography.labelMedium,
                color = if (p != null) MaterialTheme.colorScheme.onBackground else ink,
            )
        }
        Spacer(Modifier.height(4.dp))
        Canvas(
            Modifier.fillMaxWidth().height(height.dp).pointerInput(points) {
                fun indexAt(x: Float) = ((x / size.width) * (points.size - 1)).toInt().coerceIn(0, points.size - 1)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                        change.consume()
                        picked = indexAt(change.position.x)
                    }
                    if (start != null) {
                        horizontalDrag(start.id) { change ->
                            change.consume()
                            picked = indexAt(change.position.x)
                        }
                    }
                    picked = null
                }
            },
        ) {
            val pad = 6.dp.toPx()
            val span = (max - min).takeIf { it > 0 } ?: 1.0
            fun at(i: Int) = Offset(
                x = pad + (size.width - 2 * pad) * i / (points.size - 1),
                y = pad + ((max - points[i].value) / span).toFloat() * (size.height - 2 * pad),
            )
            drawLine(grid, Offset(0f, pad), Offset(size.width, pad), 1.dp.toPx())
            drawLine(grid, Offset(0f, size.height - pad), Offset(size.width, size.height - pad), 1.dp.toPx())
            val path = Path().apply {
                moveTo(at(0).x, at(0).y)
                for (i in 1 until points.size) lineTo(at(i).x, at(i).y)
            }
            val area = Path().apply {
                addPath(path)
                lineTo(at(points.size - 1).x, size.height - pad)
                lineTo(at(0).x, size.height - pad)
                close()
            }
            drawPath(area, line.copy(alpha = 0.10f))
            drawPath(path, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            val mark = at(picked ?: (points.size - 1))
            if (picked != null) drawLine(ink, Offset(mark.x, 0f), Offset(mark.x, size.height), 1.dp.toPx())
            drawCircle(surface, 6.dp.toPx(), mark)
            drawCircle(line, 4.dp.toPx(), mark)
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(Format.month(points.first().epochSeconds), style = MaterialTheme.typography.bodySmall, color = ink)
            Text("Mínimo ${Format.usd(min)}", style = MaterialTheme.typography.bodySmall, color = ink)
            Text("Hoy", style = MaterialTheme.typography.bodySmall, color = ink)
        }
    }
}

/**
 * Lo que podría valer un monto al final del plazo. La línea punteada es lo invertido: todo
 * lo que queda a su izquierda es pérdida y lo que queda a su derecha, ganancia.
 */
@Composable
fun OutcomeRange(amount: Double, estimate: Estimate, modifier: Modifier = Modifier) {
    val money = Inversia.money
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surface
    val low = amount * (1 + estimate.low)
    val mid = amount * (1 + estimate.mid)
    val high = amount * (1 + estimate.high)
    val losing = Math.round(estimate.lossChance * 10).toInt().coerceIn(0, 10)
    val odds = when (losing) {
        0 -> "Muy rara vez terminarías con menos de lo que pusiste"
        10 -> "Casi siempre terminarías con menos de lo que pusiste"
        1 -> "1 de cada 10 veces terminarías con menos de lo que pusiste"
        else -> "$losing de cada 10 veces terminarías con menos de lo que pusiste"
    }

    Column(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "Si inviertes ${Format.usdRough(amount)}, en ${estimate.horizon.label} podrías tener entre " +
                "${Format.usdRough(low, amount)} si va mal y ${Format.usdRough(high, amount)} si va bien. Punto medio ${Format.usdRough(mid, amount)}. $odds."
        },
    ) {
        Column(Modifier.clearAndSetSemantics { }) {
            Canvas(Modifier.fillMaxWidth().height(34.dp)) {
                val from = minOf(low, amount)
                val to = maxOf(high, amount)
                fun x(v: Double) = ((v - from) / (to - from)).toFloat() * size.width
                val top = 9.dp.toPx()
                val h = 16.dp.toPx()
                val r = CornerRadius(4.dp.toPx())
                val bar = Path().apply { addRoundRect(RoundRect(Rect(Offset(x(low), top), Size(x(high) - x(low), h)), r)) }
                val cut = x(amount)
                clipPath(bar) {
                    drawRect(money.lossSoft, Offset(0f, top), Size(cut - 1.dp.toPx(), h))
                    drawRect(money.gainSoft, Offset(cut + 1.dp.toPx(), top), Size(size.width, h))
                }
                val edge = cut.coerceIn(1f, size.width - 1f)
                drawLine(
                    muted, Offset(edge, 0f), Offset(edge, size.height), 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                )
                val c = Offset(x(mid).coerceIn(7.dp.toPx(), size.width - 7.dp.toPx()), top + h / 2)
                drawCircle(surface, 7.dp.toPx(), c)
                drawCircle(ink, 5.dp.toPx(), c)
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                RangeLabel("Si va mal", Format.usdRough(low, amount), TextAlign.Start, Modifier.weight(1f))
                RangeLabel("Punto medio", Format.usdRough(mid, amount), TextAlign.Center, Modifier.weight(1f))
                RangeLabel("Si va bien", Format.usdRough(high, amount), TextAlign.End, Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(10) { i ->
                    Box(Modifier.size(12.dp).clip(CircleShape).background(if (i < losing) money.loss else money.gainSoft))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("$odds.", style = MaterialTheme.typography.bodyMedium, color = ink)
        }
    }
}

@Composable
private fun RangeLabel(title: String, value: String, align: TextAlign, modifier: Modifier) {
    Column(modifier) {
        Text(title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = align)
        Text(value, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = align)
    }
}

/** Una parte de la cartera comparada con su meta. */
@Composable
fun PlanMeter(label: String, actual: Double, target: Double, modifier: Modifier = Modifier) {
    val fill = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "$label: tienes ${Format.pct(actual)}, tu meta es ${Format.pct(target)}"
        },
    ) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("${Format.pct(actual)} · meta ${Format.pct(target)}", style = MaterialTheme.typography.bodyMedium, color = muted)
        }
        Spacer(Modifier.height(4.dp))
        Canvas(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(4.dp))) {
            val top = 3.dp.toPx()
            val h = 8.dp.toPx()
            drawRoundRect(track, Offset(0f, top), Size(size.width, h), CornerRadius(4.dp.toPx()))
            if (actual > 0) {
                drawRoundRect(fill, Offset(0f, top), Size(size.width * actual.coerceIn(0.0, 1.0).toFloat(), h), CornerRadius(4.dp.toPx()))
            }
            val x = (size.width * target.toFloat()).coerceIn(1f, size.width - 1f)
            drawLine(muted, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
        }
    }
}
