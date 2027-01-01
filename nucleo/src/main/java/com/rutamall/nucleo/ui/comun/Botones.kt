package com.rutamall.nucleo.ui.comun

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.R
import com.rutamall.nucleo.pantallas.comercio.activo
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.tema.Tono
import kotlin.math.min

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
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
    ) {
        if (icono != null) {
            Icon(icono, null, Modifier.size(21.dp))
            Spacer(Modifier.width(9.dp))
        }
        Text(texto, textAlign = TextAlign.Center)
    }

@Composable
fun BotonBorde(
    texto: String,
    icono: ImageVector? = null,
    modifier: Modifier = Modifier,
    activo: Boolean = true,
    alTocar: () -> Unit,
) =
    OutlinedButton(
        alTocar,
        modifier.heightIn(min = 52.dp),
        enabled = activo,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    ) {
        if (icono != null) {
            Icon(icono, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(texto, textAlign = TextAlign.Center)
    }

/** Parece un campo de búsqueda, pero abre la pantalla de buscar. */
@Composable
fun CajaBuscar(texto: String, color: Color, frente: Color, modifier: Modifier = Modifier, alTocar: () -> Unit) =
    Surface(
        alTocar,
        modifier.fillMaxWidth().heightIn(min = 54.dp),
        shape = RoundedCornerShape(18.dp),
        color = color,
        contentColor = frente,
        shadowElevation = 4.dp,
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = if (frente == Tono.Tinta) Tono.Cobalto else frente)
            Spacer(Modifier.width(12.dp))
            Text(texto, style = MaterialTheme.typography.bodyLarge)
        }
    }

/** Fila con ícono que lleva a otra pantalla. */
@Composable
fun FilaMenu(
    icono: ImageVector,
    color: Color,
    titulo: String,
    detalle: String? = null,
    modifier: Modifier = Modifier,
    fin: @Composable (() -> Unit)? = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) },
    alTocar: () -> Unit,
) =
    Row(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = alTocar)
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Redondel(icono, color)
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            if (!detalle.isNullOrEmpty())
                Text(
                    detalle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
        }
        fin?.invoke()
    }

@Composable
fun Interruptor(titulo: String, detalle: String, encendido: Boolean, alCambiar: (Boolean) -> Unit) =
    Row(
        Modifier.fillMaxWidth()
            .toggleable(encendido, role = Role.Switch, onValueChange = alCambiar)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            Text(
                detalle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(encendido, null)
    }

/** Formulario corto dentro de la pantalla: así se lee completo con letra grande y con el teclado abierto. */
@Composable
fun Formulario(
    titulo: String,
    boton: String,
    activo: Boolean,
    cerrar: () -> Unit,
    enviar: () -> Unit,
    modifier: Modifier = Modifier,
    campos: @Composable ColumnScope.() -> Unit,
) =
    Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(titulo, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            campos()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(cerrar, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(txt(R.string.comun_cancelar)) }
                BotonSol(boton, modifier = Modifier.weight(1.4f), activo = activo, alTocar = enviar)
            }
        }
    }

/** Con la letra muy grande, lo que va en una fila pasa a varias. */
@Composable fun letraGrande() = LocalDensity.current.fontScale > 1.4f

/** Escoger una entre pocas opciones. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Elegir(opciones: List<Pair<T, String>>, actual: T, modifier: Modifier = Modifier, alElegir: (T) -> Unit) {
    if (letraGrande())
        FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            opciones.forEach { (v, t) ->
                FilterChip(actual == v, { alElegir(v) }, { Text(t) }, Modifier.heightIn(min = 48.dp))
            }
        }
    else
        SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
            opciones.forEachIndexed { i, (v, t) ->
                SegmentedButton(
                    actual == v,
                    { alElegir(v) },
                    SegmentedButtonDefaults.itemShape(i, opciones.size),
                    icon = {},
                ) {
                    Text(t)
                }
            }
        }
}
