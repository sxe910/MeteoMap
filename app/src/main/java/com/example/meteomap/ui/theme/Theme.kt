package com.example.meteomap.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Sky blue for the brand, warm sun orange as the single accent. */
private val Sky = Color(0xFF2F6BFF)
private val SkyLight = Color(0xFF9DBBFF)
private val Sun = Color(0xFFFF9F1C)

private val LightColors = lightColorScheme(
    primary = Sky,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3EBFF),
    onPrimaryContainer = Color(0xFF0B2A6B),
    secondary = Color(0xFF5B6B8C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDF1F8),
    onSecondaryContainer = Color(0xFF1B2638),
    tertiary = Sun,
    onTertiary = Color(0xFF2B1700),
    tertiaryContainer = Color(0xFFFFEBD1),
    onTertiaryContainer = Color(0xFF4A2A00),
    background = Color(0xFFF5F7FB),
    onBackground = Color(0xFF141821),
    surface = Color.White,
    onSurface = Color(0xFF141821),
    surfaceVariant = Color(0xFFF0F3F9),
    onSurfaceVariant = Color(0xFF6A7385),
    surfaceContainerLow = Color(0xFFF7F9FC),
    surfaceContainer = Color(0xFFF1F4F9),
    surfaceContainerHigh = Color(0xFFEBEFF6),
    outline = Color(0xFFD3D9E4),
    outlineVariant = Color(0xFFE6EAF1),
    error = Color(0xFFE5484D),
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = Color(0xFF7A1418)
)

private val DarkColors = darkColorScheme(
    primary = SkyLight,
    onPrimary = Color(0xFF07214F),
    primaryContainer = Color(0xFF1C3770),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFFB4C0D8),
    onSecondary = Color(0xFF1E293C),
    secondaryContainer = Color(0xFF263042),
    onSecondaryContainer = Color(0xFFDCE3F0),
    tertiary = Color(0xFFFFB55C),
    onTertiary = Color(0xFF3A2000),
    tertiaryContainer = Color(0xFF4E3000),
    onTertiaryContainer = Color(0xFFFFDDB5),
    background = Color(0xFF0E1117),
    onBackground = Color(0xFFE6E9F0),
    surface = Color(0xFF161A22),
    onSurface = Color(0xFFE6E9F0),
    surfaceVariant = Color(0xFF20252F),
    onSurfaceVariant = Color(0xFF9AA3B5),
    surfaceContainerLow = Color(0xFF1A1E27),
    surfaceContainer = Color(0xFF1E232D),
    surfaceContainerHigh = Color(0xFF252B36),
    outline = Color(0xFF3A4252),
    outlineVariant = Color(0xFF2B313D),
    error = Color(0xFFFF8A8E),
    errorContainer = Color(0xFF4A1416),
    onErrorContainer = Color(0xFFFFDAD9)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

private val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontWeight = FontWeight.Light, fontSize = 72.sp, lineHeight = 76.sp),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold)
    )
}

/** Big, airy number style used for headline temperatures. */
val TemperatureStyle = TextStyle(fontWeight = FontWeight.Light, fontSize = 64.sp, lineHeight = 68.sp)

@Composable
fun MeteoMapTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
