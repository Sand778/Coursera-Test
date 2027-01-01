package com.rutamall.nucleo.ui.tema

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rutamall.nucleo.R

/** Paleta tomada de las telas de mola: tinta de fondo y capas de color plano muy saturado. */
object Tono {
    val Tinta = Color(0xFF101B3B)
    val Tinta2 = Color(0xFF1B2A57)
    val Coral = Color(0xFFFF5A4E)
    val CoralOscuro = Color(0xFFD93A2F)
    val Sol = Color(0xFFFFC531)
    val SolOscuro = Color(0xFFB87A00)
    val Turquesa = Color(0xFF19C5B4)
    val TurquesaOscuro = Color(0xFF00786D)
    val Cobalto = Color(0xFF2546E0)
    val Niebla = Color(0xFFF2F5FC)
    val Verde = Color(0xFF14804A)
}

/** Colores del plano, que cambian entre claro y oscuro. */
@Immutable
data class ColoresMapa(
    val fondo: Color,
    val edificio: Color,
    val borde: Color,
    val suelo: Color,
    val vacio: Color,
    val texto: Color,
    val halo: Color,
    val mezcla: Float,
)

val MapaClaro =
    ColoresMapa(
        Color(0xFFE4EAF6),
        Color(0xFFF6F8FD),
        Color(0xFFB9C5DE),
        Color.White,
        Color(0xFFDDE4F1),
        Tono.Tinta,
        Color.White,
        .0f,
    )
val MapaOscuro =
    ColoresMapa(
        Color(0xFF0A1024),
        Color(0xFF141E3E),
        Color(0xFF33426F),
        Color(0xFF22305C),
        Color(0xFF1A2548),
        Color.White,
        Color(0xFF0A1024),
        .32f,
    )
val LocalColoresMapa = staticCompositionLocalOf { MapaClaro }

internal val claro =
    lightColorScheme(
        primary = Tono.Cobalto,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDFE5FF),
        onPrimaryContainer = Color(0xFF0B1E7A),
        secondary = Tono.CoralOscuro,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFE9AD),
        onSecondaryContainer = Tono.Tinta,
        tertiary = Tono.TurquesaOscuro,
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFCFF5F0),
        onTertiaryContainer = Color(0xFF00403A),
        background = Tono.Niebla,
        onBackground = Tono.Tinta,
        surface = Color.White,
        onSurface = Tono.Tinta,
        surfaceVariant = Color(0xFFE8EDF8),
        onSurfaceVariant = Color(0xFF4A5878),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainer = Color(0xFFF0F3FB),
        surfaceContainerHigh = Color(0xFFE9EEF9),
        surfaceContainerHighest = Color(0xFFE2E8F5),
        outline = Color(0xFF8391AF),
        outlineVariant = Color(0xFFD5DCEC),
        error = Color(0xFFBA1A1A),
    )
internal val oscuro =
    darkColorScheme(
        primary = Color(0xFFAFBEFF),
        onPrimary = Color(0xFF0B1E7A),
        primaryContainer = Color(0xFF2D44A8),
        onPrimaryContainer = Color(0xFFE2E7FF),
        secondary = Color(0xFFFF9A90),
        onSecondary = Color(0xFF5A0D07),
        secondaryContainer = Color(0xFF5A4710),
        onSecondaryContainer = Color(0xFFFFEBB5),
        tertiary = Color(0xFF6FE3D6),
        onTertiary = Color(0xFF003731),
        tertiaryContainer = Color(0xFF0B5A52),
        onTertiaryContainer = Color(0xFFCFF5F0),
        background = Color(0xFF0B1228),
        onBackground = Color(0xFFE8ECFA),
        surface = Color(0xFF141D3A),
        onSurface = Color(0xFFE8ECFA),
        surfaceVariant = Color(0xFF232F57),
        onSurfaceVariant = Color(0xFFB4C0DE),
        surfaceContainerLowest = Color(0xFF0B1228),
        surfaceContainerLow = Color(0xFF141D3A),
        surfaceContainer = Color(0xFF192347),
        surfaceContainerHigh = Color(0xFF212C54),
        surfaceContainerHighest = Color(0xFF2A3663),
        outline = Color(0xFF7685AD),
        outlineVariant = Color(0xFF33406B),
    )

val Titulos =
    FontFamily(Font(R.font.bricolage_600, FontWeight.SemiBold), Font(R.font.bricolage_800, FontWeight.ExtraBold))
val Cuerpo =
    FontFamily(
        Font(R.font.figtree_400, FontWeight.Normal),
        Font(R.font.figtree_500, FontWeight.Medium),
        Font(R.font.figtree_600, FontWeight.SemiBold),
        Font(R.font.figtree_700, FontWeight.Bold),
    )

private fun t(tam: Int, alto: Int) =
    TextStyle(
        fontFamily = Titulos,
        fontWeight = FontWeight.ExtraBold,
        fontSize = tam.sp,
        lineHeight = alto.sp,
        letterSpacing = (-.3).sp,
    )

private fun c(tam: Int, alto: Int, w: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Cuerpo, fontWeight = w, fontSize = tam.sp, lineHeight = alto.sp)

private val letras =
    Typography(
        displayLarge = t(52, 54),
        displayMedium = t(42, 44),
        displaySmall = t(34, 37),
        headlineLarge = t(29, 33),
        headlineMedium = t(25, 29),
        headlineSmall = t(21, 25),
        titleLarge = t(19, 24),
        titleMedium = c(16, 21, FontWeight.Bold),
        titleSmall = c(14, 19, FontWeight.Bold),
        bodyLarge = c(16, 23),
        bodyMedium = c(14, 20),
        bodySmall = c(13, 18),
        labelLarge = c(15, 20, FontWeight.Bold),
        labelMedium = c(13, 17, FontWeight.SemiBold),
        labelSmall = c(12, 15, FontWeight.SemiBold),
    )
private val formas =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(32.dp),
    )

@Composable
fun TemaRutaMall(oscuroActivo: Boolean = isSystemInDarkTheme(), contenido: @Composable () -> Unit) =
    CompositionLocalProvider(LocalColoresMapa provides if (oscuroActivo) MapaOscuro else MapaClaro) {
        MaterialTheme(if (oscuroActivo) oscuro else claro, formas, letras, contenido)
    }
