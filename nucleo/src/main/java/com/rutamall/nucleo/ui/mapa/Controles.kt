package com.rutamall.nucleo.ui.mapa

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*

@Composable
fun SelectorPiso(
    m: Mall,
    piso: Int,
    modifier: Modifier = Modifier,
    resaltar: Set<Int> = emptySet(),
    alElegir: (Int) -> Unit,
) =
    Surface(
        modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 5.dp,
    ) {
        Column(Modifier.padding(4.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            m.pisos
                .sortedByDescending { it.id }
                .forEach { p ->
                    val on = p.id == piso
                    Box(
                        Modifier.size(46.dp, 42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) Tono.Sol else Color.Transparent)
                            .clickable(role = Role.RadioButton) { alElegir(p.id) }
                            .semantics {
                                selected = on
                                contentDescription = p.name
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            corto(p),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (on) Tono.Tinta else MaterialTheme.colorScheme.onSurface,
                        )
                        if (p.id in resaltar && !on)
                            Box(
                                Modifier.align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Tono.Coral)
                            )
                    }
                }
        }
    }

private fun corto(p: Piso) =
    when {
        p.name.startsWith("Planta Baja") -> "PB"
        p.name.startsWith("Planta Alta") -> "PA"
        p.name.startsWith("Sótano") -> "S"
        p.name.startsWith("Nivel") -> "N${p.name.filter { it.isDigit() }}"
        else -> "${p.id}"
    }

@Composable
fun BotonMapa(i: ImageVector, d: String, modifier: Modifier = Modifier, f: () -> Unit) =
    Surface(
        f,
        modifier.size(48.dp),
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 5.dp,
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(i, d, tint = MaterialTheme.colorScheme.onSurface) }
    }
