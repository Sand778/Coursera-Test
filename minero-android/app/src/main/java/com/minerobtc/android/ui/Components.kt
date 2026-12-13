package com.minerobtc.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minerobtc.android.core.EventKind
import com.minerobtc.android.core.MinerState

/** Estados con significado (bien, aviso, grave): siempre con icono y texto, nunca solo color. */
enum class Tone { GOOD, WARNING, CRITICAL, INFO, NEUTRAL }

data class ToneStyle(val color: Color, val text: Color, val background: Color, val icon: ImageVector)

@Composable
fun toneStyle(tone: Tone): ToneStyle {
    val c = Tokens.colors
    return when (tone) {
        Tone.GOOD -> ToneStyle(c.good, c.goodText, c.good.copy(alpha = 0.12f), Icons.Outlined.CheckCircle)
        Tone.WARNING -> ToneStyle(c.warning, c.warningText, c.warningBg, Icons.Outlined.WarningAmber)
        Tone.CRITICAL -> ToneStyle(c.critical, c.criticalText, c.criticalBg, Icons.Outlined.ErrorOutline)
        Tone.INFO -> ToneStyle(c.series1, c.series1, c.infoBg, Icons.Outlined.Info)
        Tone.NEUTRAL -> ToneStyle(c.neutral, c.textSecondary, c.surface2, Icons.Outlined.Info)
    }
}

fun MinerState.tone(): Tone = when (this) {
    MinerState.MINING -> Tone.GOOD
    MinerState.PAUSED -> Tone.WARNING
    MinerState.CONNECTING -> Tone.INFO
    MinerState.ERROR -> Tone.CRITICAL
    MinerState.STOPPED -> Tone.NEUTRAL
}

fun MinerState.icon(): ImageVector = when (this) {
    MinerState.MINING -> Icons.Outlined.CheckCircle
    MinerState.PAUSED -> Icons.Outlined.PauseCircle
    MinerState.CONNECTING -> Icons.Outlined.Sync
    MinerState.ERROR -> Icons.Outlined.ErrorOutline
    MinerState.STOPPED -> Icons.Outlined.StopCircle
}

fun EventKind.tone(): Tone = when (this) {
    EventKind.OK -> Tone.GOOD
    EventKind.INFO -> Tone.NEUTRAL
    EventKind.WARN -> Tone.WARNING
    EventKind.ERROR -> Tone.CRITICAL
}

@Composable
fun SectionCard(
    title: String?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Tokens.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.surface1)
            .border(1.dp, c.border, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (title != null) {
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary,
                    modifier = Modifier.semantics { heading() })
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
            }
        }
        content()
    }
}

@Composable
fun StatusPill(label: String, tone: Tone, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val s = toneStyle(tone)
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(s.background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon ?: s.icon, contentDescription = null, tint = s.color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = s.text)
    }
}

/** Mensaje destacado (información, aviso o error) con icono. */
@Composable
fun Banner(text: String, tone: Tone, modifier: Modifier = Modifier, title: String? = null, action: (@Composable RowScope.() -> Unit)? = null) {
    val s = toneStyle(tone)
    val c = Tokens.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(s.background)
            .border(1.dp, s.color.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(s.icon, contentDescription = null, tint = s.color, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
            }
        }
        if (action != null) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End, content = action)
        }
    }
}

/** Cifra con su etiqueta, para las cuadrículas de estadísticas. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, detail: String? = null) {
    val c = Tokens.colors
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface2)
            .padding(12.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleLarge, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (detail != null) {
            Text(detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Fila "etiqueta ........ valor" con un icono de estado opcional. */
@Composable
fun InfoRow(label: String, value: String, tone: Tone? = null, icon: ImageVector? = null) {
    val c = Tokens.colors
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.weight(1f))
        if (tone != null) {
            val s = toneStyle(tone)
            Icon(s.icon, contentDescription = null, tint = s.color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = c.textPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.padding(start = 8.dp).widthIn(max = 220.dp),
        )
    }
}

@Composable
fun Dot(color: Color, modifier: Modifier = Modifier, label: String? = null) {
    Box(
        modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(color)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier),
    )
}
