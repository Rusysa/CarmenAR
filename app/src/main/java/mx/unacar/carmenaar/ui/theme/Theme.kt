package mx.unacar.carmenaar.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import mx.unacar.carmenaar.domain.NivelRiesgo

/** Preferencia de apariencia elegida por el usuario. */
enum class ModoTema(val etiqueta: String) {
    SISTEMA("Auto"),
    CLARO("Claro"),
    OSCURO("Oscuro"),
}

/** Paleta plana (sin degradados) que cambia segun el modo claro / oscuro. */
class CarmenPalette(
    val oscuro: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val outline: Color,
    val primary: Color,
    val onPrimary: Color,
    val accent: Color,
    val text: Color,
    val textDim: Color,
    val warning: Color,
)

/** Negro AMOLED puro para el modo oscuro. */
private val PaletaOscura = CarmenPalette(
    oscuro = true,
    bg = Color(0xFF000000),
    surface = Color(0xFF0B0B0B),
    surfaceHigh = Color(0xFF161616),
    outline = Color(0xFF2B2B2B),
    primary = Color(0xFF2EC4F1),
    onPrimary = Color(0xFF00131D),
    accent = Color(0xFF7EE787),
    text = Color(0xFFF2F2F2),
    textDim = Color(0xFFA3A3A3),
    warning = Color(0xFFFFD166),
)

/** Blanco para el modo claro. */
private val PaletaClara = CarmenPalette(
    oscuro = false,
    bg = Color(0xFFFFFFFF),
    surface = Color(0xFFF5F6F7),
    surfaceHigh = Color(0xFFEBEDEF),
    outline = Color(0xFFD3D7DB),
    primary = Color(0xFF0A6C94),
    onPrimary = Color(0xFFFFFFFF),
    accent = Color(0xFF17813A),
    text = Color(0xFF111418),
    textDim = Color(0xFF59636D),
    warning = Color(0xFF9A6700),
)

/** Paleta activa; las pantallas la leen con los accesos `CarmenBg`, `CarmenText`, etc. */
val LocalCarmenPalette = staticCompositionLocalOf { PaletaOscura }

val CarmenBg: Color @Composable get() = LocalCarmenPalette.current.bg
val CarmenSurface: Color @Composable get() = LocalCarmenPalette.current.surface
val CarmenSurfaceHigh: Color @Composable get() = LocalCarmenPalette.current.surfaceHigh
val CarmenOutline: Color @Composable get() = LocalCarmenPalette.current.outline
val CarmenPrimary: Color @Composable get() = LocalCarmenPalette.current.primary
val CarmenAccent: Color @Composable get() = LocalCarmenPalette.current.accent
val CarmenText: Color @Composable get() = LocalCarmenPalette.current.text
val CarmenTextDim: Color @Composable get() = LocalCarmenPalette.current.textDim
val CarmenWarning: Color @Composable get() = LocalCarmenPalette.current.warning

private fun esquema(p: CarmenPalette) = if (p.oscuro) {
    darkColorScheme(
        primary = p.primary,
        onPrimary = p.onPrimary,
        primaryContainer = Color(0xFF0C3B50),
        onPrimaryContainer = Color(0xFFBEEBFF),
        secondary = p.accent,
        onSecondary = Color(0xFF06210D),
        secondaryContainer = Color(0xFF14402A),
        onSecondaryContainer = Color(0xFFC8F7D0),
        tertiary = p.warning,
        onTertiary = Color(0xFF2A1D00),
        background = p.bg,
        onBackground = p.text,
        surface = p.surface,
        onSurface = p.text,
        surfaceVariant = p.surfaceHigh,
        onSurfaceVariant = p.textDim,
        outline = p.outline,
        outlineVariant = Color(0xFF222222),
        error = Color(0xFFFF6B6B),
        onError = Color(0xFF2A0505),
    )
} else {
    lightColorScheme(
        primary = p.primary,
        onPrimary = p.onPrimary,
        primaryContainer = Color(0xFFD6EEF9),
        onPrimaryContainer = Color(0xFF00334A),
        secondary = p.accent,
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD4F0DC),
        onSecondaryContainer = Color(0xFF00210B),
        tertiary = p.warning,
        onTertiary = Color(0xFFFFFFFF),
        background = p.bg,
        onBackground = p.text,
        surface = p.surface,
        onSurface = p.text,
        surfaceVariant = p.surfaceHigh,
        onSurfaceVariant = p.textDim,
        outline = p.outline,
        outlineVariant = Color(0xFFE3E6E9),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
    )
}

private val CarmenTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.Black,
        fontSize = 56.sp,
        lineHeight = 60.sp,
        letterSpacing = (-2).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.sp,
    ),
)

/** Tema Material 3 de la app: aplica la paleta clara u oscura según [ModoTema] y el sistema. */
@Composable
fun CarmenARTheme(
    modo: ModoTema = ModoTema.SISTEMA,
    content: @Composable () -> Unit,
) {
    val oscuro = when (modo) {
        ModoTema.SISTEMA -> isSystemInDarkTheme()
        ModoTema.CLARO -> false
        ModoTema.OSCURO -> true
    }
    val paleta = if (oscuro) PaletaOscura else PaletaClara

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !oscuro
            controller.isAppearanceLightNavigationBars = !oscuro
        }
    }

    CompositionLocalProvider(LocalCarmenPalette provides paleta) {
        MaterialTheme(
            colorScheme = esquema(paleta),
            typography = CarmenTypography,
            content = content,
        )
    }
}

/** Color principal del nivel de riesgo. */
fun riesgoColor(nivel: NivelRiesgo): Color = when (nivel) {
    NivelRiesgo.BAJO -> Color(0xFF3DD68C)
    NivelRiesgo.MEDIO -> Color(0xFFF2CC60)
    NivelRiesgo.ALTO -> Color(0xFFFF9F45)
    NivelRiesgo.MUY_ALTO -> Color(0xFFFF6B6B)
    NivelRiesgo.EXTREMO -> Color(0xFFFF4D6D)
}

/** Fondo suave para el nivel de riesgo. */
@Composable
fun riesgoContainer(nivel: NivelRiesgo): Color =
    riesgoColor(nivel).copy(alpha = if (LocalCarmenPalette.current.oscuro) 0.12f else 0.10f)
