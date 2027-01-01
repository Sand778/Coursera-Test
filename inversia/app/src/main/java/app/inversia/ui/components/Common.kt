package app.inversia.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.inversia.core.Mode
import app.inversia.ui.theme.Inversia

/** Franja fija que dice siempre con qué dinero se está operando. */
@Composable
fun ModeStrip(mode: Mode, modifier: Modifier = Modifier) {
    val m = Inversia.money
    val (bg, ink, text) = when (mode) {
        Mode.EJEMPLO -> Triple(m.demoBg, m.demoInk, "Ejemplo: precios y dinero inventados")
        Mode.PRACTICA -> Triple(m.practiceBg, m.practiceInk, "Práctica: precios reales, dinero virtual")
        Mode.REAL -> Triple(m.realBg, m.realInk, "Dinero real")
    }
    Text(
        text, modifier.fillMaxWidth().background(bg).padding(vertical = 6.dp, horizontal = 20.dp),
        style = MaterialTheme.typography.labelMedium, color = ink, textAlign = TextAlign.Center,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.padding(top = 28.dp, bottom = 10.dp).semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(18.dp), content = content)
    }
}

/** Panel para listas: las filas ya traen su propio aire arriba y abajo. */
@Composable
fun ListPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 6.dp), content = content)
    }
}

/** Elegir una opción entre pocas; la letra se encoge antes que cortarse. */
@Composable
fun Segments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(scheme.surfaceVariant).padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(MaterialTheme.shapes.small)
                    .background(if (on) scheme.primary else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { onSelect(i) }.padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    label, maxLines = 1, softWrap = false,
                    style = MaterialTheme.typography.labelMedium.copy(color = if (on) scheme.onPrimary else scheme.onSurfaceVariant),
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize),
                )
            }
        }
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false) {
    Button(
        onClick, modifier.heightIn(min = 52.dp), enabled = enabled && !busy,
        shape = MaterialTheme.shapes.medium,
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(10.dp))
        }
        Text(text, textAlign = TextAlign.Center)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick, modifier.heightIn(min = 52.dp), enabled = enabled, shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (enabled) 0.6f else 0.25f)),
    ) {
        Text(text, textAlign = TextAlign.Center)
    }
}

/** Fila de lista: a la izquierda qué es, a la derecha cuánto. Con letra muy grande, el monto baja a otra línea. */
@Composable
fun ListRow(
    title: String,
    subtitle: String,
    value: String? = null,
    delta: String? = null,
    deltaUp: Boolean? = null,
    onClick: (() -> Unit)? = null,
) {
    val base = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
    val row = (if (onClick != null) base.clickable(onClick = onClick) else base).heightIn(min = 60.dp).padding(vertical = 10.dp)
    val hasValue = value != null || delta != null
    if (hasValue && LocalDensity.current.fontScale > 1.25f) {
        Column(row) {
            RowText(title, subtitle)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                value?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
                delta?.let { Delta(it, deltaUp) }
            }
        }
        return
    }
    Row(row, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { RowText(title, subtitle) }
        if (hasValue) {
            Spacer(Modifier.width(16.dp))
            Column(horizontalAlignment = Alignment.End) {
                value?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
                delta?.let { Delta(it, deltaUp) }
            }
        }
    }
}

@Composable
private fun RowText(title: String, subtitle: String) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun Delta(text: String, up: Boolean?, modifier: Modifier = Modifier) {
    val color = when (up) {
        true -> Inversia.money.gain
        false -> Inversia.money.loss
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(text, modifier, style = MaterialTheme.typography.labelMedium, color = color)
}

@Composable
fun RowDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
fun Notice(text: String, modifier: Modifier = Modifier, isError: Boolean = false, action: (@Composable () -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = if (isError) scheme.errorContainer else scheme.surfaceVariant,
        contentColor = if (isError) scheme.onErrorContainer else scheme.onSurface,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            action?.invoke()
        }
    }
}

@Composable
fun Loading(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(14.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

/** Un enlace alineado con el texto que tiene encima. */
@Composable
fun LinkButton(text: String, onClick: () -> Unit) {
    TextButton(onClick, contentPadding = PaddingValues(vertical = 8.dp)) { Text(text) }
}
