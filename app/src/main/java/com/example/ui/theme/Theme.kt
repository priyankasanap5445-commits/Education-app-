package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = OnIndigoContainer,
    secondary = TealSecondary,
    onSecondary = Color.White,
    secondaryContainer = TealContainer,
    onSecondaryContainer = OnTealContainer,
    tertiary = SaffronTertiary,
    onTertiary = Color.White,
    tertiaryContainer = SaffronContainer,
    onTertiaryContainer = OnSaffronContainer,
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = WarmSurface,
    onSurface = InkPrimary,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF4A0E0E)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF9DBDF7),
    onPrimary = Color(0xFF0A244D),
    primaryContainer = Color(0xFF264272),
    onPrimaryContainer = Color(0xFFD9E4FA),
    secondary = Color(0xFF5AD2D0),
    onSecondary = Color(0xFF003736),
    secondaryContainer = Color(0xFF0E4F4E),
    onSecondaryContainer = Color(0xFFCDEEEB),
    tertiary = Color(0xFFF6B472),
    onTertiary = Color(0xFF452400),
    tertiaryContainer = Color(0xFF663800),
    onTertiaryContainer = Color(0xFFFFE5C7),
    background = DarkBackground,
    onBackground = Color(0xFFF2F4F8),
    surface = DarkSurface,
    onSurface = Color(0xFFF2F4F8),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFB8C0D0),
    outline = DarkOutline,
    outlineVariant = Color(0xFF2D3546),
    error = Color(0xFFFF8989),
    onError = Color(0xFF5B0B0B)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun Class6HubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
