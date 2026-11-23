package mx.unacar.carmenaar.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import mx.unacar.carmenaar.domain.NivelRiesgo

val CarmenBg = Color(0xFF06121F)
val CarmenSurface = Color(0xFF0C1E31)
val CarmenSurfaceHigh = Color(0xFF13304A)
val CarmenOutline = Color(0xFF234B68)
val CarmenPrimary = Color(0xFF2EC4F1)
val CarmenAccent = Color(0xFF7EE787)
val CarmenText = Color(0xFFEAF7FF)
val CarmenTextDim = Color(0xFF9FB9CC)

private val CarmenColors = darkColorScheme(
    primary = CarmenPrimary,
    onPrimary = Color(0xFF00131D),
    primaryContainer = Color(0xFF0C3B50),
    onPrimaryContainer = Color(0xFFBEEBFF),
    secondary = CarmenAccent,
    onSecondary = Color(0xFF06210D),
    secondaryContainer = Color(0xFF14402A),
    onSecondaryContainer = Color(0xFFC8F7D0),
    tertiary = Color(0xFFFFD166),
    onTertiary = Color(0xFF2A1D00),
    background = CarmenBg,
    onBackground = CarmenText,
    surface = CarmenSurface,
    onSurface = CarmenText,
    surfaceVariant = CarmenSurfaceHigh,
    onSurfaceVariant = CarmenTextDim,
    outline = CarmenOutline,
    outlineVariant = Color(0xFF1A3A54),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2A0505),
)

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

@Composable
fun CarmenARTheme(content: @Composable () -> Unit) {
    // La app usa siempre el esquema obscuro: mejor contraste de noche y con lluvia.
    MaterialTheme(
        colorScheme = CarmenColors,
        typography = CarmenTypography,
        content = content,
    )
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
fun riesgoContainer(nivel: NivelRiesgo): Color = riesgoColor(nivel).copy(alpha = 0.14f)
