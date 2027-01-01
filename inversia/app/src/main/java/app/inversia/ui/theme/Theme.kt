package app.inversia.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Colores con significado propio. Nunca van solos: siempre con signo, palabra o icono. */
@Immutable
data class MoneyColors(
    val gain: Color,
    val loss: Color,
    val gainSoft: Color,
    val lossSoft: Color,
    val realBg: Color,
    val realInk: Color,
    val practiceBg: Color,
    val practiceInk: Color,
    val demoBg: Color,
    val demoInk: Color,
    val grid: Color,
)

private val LightMoney = MoneyColors(
    gain = Color(0xFF0B7A4B), loss = Color(0xFFB4332A),
    gainSoft = Color(0xFF9AD7BC), lossSoft = Color(0xFFF0B0A8),
    realBg = Color(0xFFB4470A), realInk = Color.White,
    practiceBg = Color(0xFFDFE7FD), practiceInk = Color(0xFF1B3796),
    demoBg = Color(0xFFE6EAF1), demoInk = Color(0xFF3D4960),
    grid = Color(0xFFDDE3EC),
)

private val DarkMoney = MoneyColors(
    gain = Color(0xFF4CC790), loss = Color(0xFFFF8F83),
    gainSoft = Color(0xFF1F5F47), lossSoft = Color(0xFF7A332C),
    realBg = Color(0xFFD9661F), realInk = Color(0xFF1D0B00),
    practiceBg = Color(0xFF1E2C58), practiceInk = Color(0xFFC6D3FF),
    demoBg = Color(0xFF232D3F), demoInk = Color(0xFFC3CCDC),
    grid = Color(0xFF263249),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF2348C7), onPrimary = Color.White,
    primaryContainer = Color(0xFFE3E9FC), onPrimaryContainer = Color(0xFF14296F),
    secondaryContainer = Color(0xFFE3E9FC), onSecondaryContainer = Color(0xFF14296F),
    background = Color(0xFFF5F7FA), onBackground = Color(0xFF101A2B),
    surface = Color.White, onSurface = Color(0xFF101A2B),
    surfaceVariant = Color(0xFFEDF1F6), onSurfaceVariant = Color(0xFF536078),
    surfaceContainer = Color.White, surfaceContainerLow = Color.White, surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFEDF1F6),
    outline = Color(0xFF8A95A8), outlineVariant = Color(0xFFDDE3EC),
    error = Color(0xFFB4332A), onError = Color.White,
    errorContainer = Color(0xFFFCE9E6), onErrorContainer = Color(0xFF6E1B14),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF9BB1FF), onPrimary = Color(0xFF0B1740),
    primaryContainer = Color(0xFF22336B), onPrimaryContainer = Color(0xFFDCE4FF),
    secondaryContainer = Color(0xFF22336B), onSecondaryContainer = Color(0xFFDCE4FF),
    background = Color(0xFF0D131E), onBackground = Color(0xFFEAF0FA),
    surface = Color(0xFF151D2B), onSurface = Color(0xFFEAF0FA),
    surfaceVariant = Color(0xFF1E2839), onSurfaceVariant = Color(0xFF9FABC1),
    surfaceContainer = Color(0xFF151D2B), surfaceContainerLow = Color(0xFF151D2B), surfaceContainerHigh = Color(0xFF1B2434),
    surfaceContainerHighest = Color(0xFF1E2839),
    outline = Color(0xFF6B7891), outlineVariant = Color(0xFF263249),
    error = Color(0xFFFF8F83), onError = Color(0xFF3A0905),
    errorContainer = Color(0xFF4A1A15), onErrorContainer = Color(0xFFFFDAD5),
)

private val LocalMoney = staticCompositionLocalOf { LightMoney }

/** Cifras de ancho fijo para que los montos no bailen al cambiar. */
private const val TABULAR = "tnum"

private val Type = Typography().let { base ->
    base.copy(
        displayMedium = TextStyle(fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.02).em, fontFeatureSettings = TABULAR),
        headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em, fontFeatureSettings = TABULAR),
        titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR),
        titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontFeatureSettings = TABULAR),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = TABULAR),
        bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = TABULAR),
        labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR),
        labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = TABULAR),
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
)

object Inversia {
    val money: MoneyColors
        @Composable get() = LocalMoney.current
}

@Composable
fun InversiaTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMoney provides if (dark) DarkMoney else LightMoney) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = Type,
            shapes = AppShapes,
            content = content,
        )
    }
}
