package com.minerobtc.android.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Tokens de color (los mismos que el panel de la versión de PC, validados en claro y oscuro). */
@Immutable
data class MineroColors(
    val page: Color,
    val surface1: Color,
    val surface2: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val gridline: Color,
    val baseline: Color,
    val border: Color,
    val series1: Color,
    val accent: Color,
    val accentInk: Color,
    val good: Color,
    val goodText: Color,
    val warning: Color,
    val warningText: Color,
    val critical: Color,
    val criticalText: Color,
    val infoBg: Color,
    val infoBorder: Color,
    val criticalBg: Color,
    val warningBg: Color,
    val neutral: Color,
)

val LightTokens = MineroColors(
    page = Color(0xFFF6F6F4),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF3F3F1),
    textPrimary = Color(0xFF191919),
    textSecondary = Color(0xFF666666),
    gridline = Color(0xFFE7E7E7),
    baseline = Color(0xFFC2C2C2),
    border = Color(0x1A0B0B0B),
    series1 = Color(0xFF257DE0),
    accent = Color(0xFFF7931A),
    accentInk = Color(0xFF1A1203),
    good = Color(0xFF0AAC23),
    goodText = Color(0xFF006C10),
    warning = Color(0xFFFBB315),
    warningText = Color(0xFF7A5200),
    critical = Color(0xFFDC3C3D),
    criticalText = Color(0xFFB42324),
    infoBg = Color(0xFFEEF5FD),
    infoBorder = Color(0xFFB6D5F8),
    criticalBg = Color(0xFFFDEEEE),
    warningBg = Color(0xFFFFF6E0),
    neutral = Color(0xFF8A8A8A),
)

val DarkTokens = MineroColors(
    page = Color(0xFF0B0B0B),
    surface1 = Color(0xFF191919),
    surface2 = Color(0xFF222222),
    textPrimary = Color(0xFFEFEFEF),
    textSecondary = Color(0xFF9C9C9C),
    gridline = Color(0xFF303030),
    baseline = Color(0xFF474747),
    border = Color(0x1AFFFFFF),
    series1 = Color(0xFF338CED),
    accent = Color(0xFFF7931A),
    accentInk = Color(0xFF1A1203),
    good = Color(0xFF0AAC23),
    goodText = Color(0xFF53C556),
    warning = Color(0xFFFBB315),
    warningText = Color(0xFFFBC54F),
    critical = Color(0xFFDC3C3D),
    criticalText = Color(0xFFF07071),
    infoBg = Color(0xFF13263B),
    infoBorder = Color(0xFF1B64BE),
    criticalBg = Color(0xFF3A1818),
    warningBg = Color(0xFF342709),
    neutral = Color(0xFF8A8A8A),
)

val LocalMineroColors = staticCompositionLocalOf { LightTokens }

object Tokens {
    val colors: MineroColors
        @Composable get() = LocalMineroColors.current
}

val MonoStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp)

@Composable
fun MineroTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val t = if (dark) DarkTokens else LightTokens
    val scheme = if (dark) {
        darkColorScheme(
            primary = t.accent, onPrimary = t.accentInk,
            primaryContainer = Color(0xFF4A2D08), onPrimaryContainer = Color(0xFFFFDDB8),
            secondaryContainer = Color(0xFF3A2A16), onSecondaryContainer = t.textPrimary,
            background = t.page, onBackground = t.textPrimary,
            surface = t.surface1, onSurface = t.textPrimary,
            surfaceVariant = t.surface2, onSurfaceVariant = t.textSecondary,
            surfaceContainer = t.surface1, surfaceContainerHigh = t.surface2, surfaceContainerLow = t.surface1,
            surfaceContainerHighest = t.surface2,
            outline = t.baseline, outlineVariant = t.gridline,
            error = t.critical, onError = Color.White,
        )
    } else {
        lightColorScheme(
            // En modo claro el naranja de marca no tiene contraste suficiente como texto:
            // los textos y controles usan un naranja oscuro (5,2:1); los botones grandes, el de marca.
            primary = Color(0xFFA35200), onPrimary = Color.White,
            primaryContainer = Color(0xFFFFE6C7), onPrimaryContainer = Color(0xFF3D2300),
            secondaryContainer = Color(0xFFFFE6C7), onSecondaryContainer = t.textPrimary,
            background = t.page, onBackground = t.textPrimary,
            surface = t.surface1, onSurface = t.textPrimary,
            surfaceVariant = t.surface2, onSurfaceVariant = t.textSecondary,
            surfaceContainer = t.surface1, surfaceContainerHigh = t.surface2, surfaceContainerLow = t.surface1,
            surfaceContainerHighest = t.surface2,
            outline = t.baseline, outlineVariant = t.gridline,
            error = t.critical, onError = Color.White,
        )
    }
    val base = Typography()
    val typography = base.copy(
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
    CompositionLocalProvider(LocalMineroColors provides t) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
