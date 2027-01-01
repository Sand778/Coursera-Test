package com.rutamall.nucleo.ui.comun

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Lo que ocupan los botones del teléfono cuando la pantalla llega hasta abajo; cero si hay barra de pestañas. */
val LocalPie = compositionLocalOf { 0.dp }

@Composable
fun altoDelPie(conBarra: Boolean): Dp =
    if (conBarra) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** Espacio para el final de una página que se desliza: sin él, los botones del teléfono tapan lo último. */
@Composable fun pie(ademas: Dp = 0.dp): Dp = LocalPie.current + ademas
