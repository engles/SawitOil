package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SawitLightColorScheme = lightColorScheme(
    primary = AmberPrimary,
    onPrimary = Color.White,
    primaryContainer = AmberSurfaceTint,
    onPrimaryContainer = AmberDark,
    secondary = AmberDark,
    onSecondary = Color.White,
    secondaryContainer = AmberBorder,
    onSecondaryContainer = DarkBannerSurface,
    background = WarmBackground,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFFF3F4F6),
    onSurfaceVariant = TextSecondary,
    outline = CardBorder,
    error = StatusDanger,
    onError = Color.White
)

private val SawitShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun SawitNiagaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SawitLightColorScheme,
        typography = SawitTypography,
        shapes = SawitShapes,
        content = content
    )
}
