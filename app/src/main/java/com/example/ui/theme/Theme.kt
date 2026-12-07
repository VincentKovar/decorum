package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DecorumColorScheme = darkColorScheme(
    primary = BurnishedGold,
    onPrimary = EmeraldVoid,
    primaryContainer = BronzeSurface,
    onPrimaryContainer = PaleGold,
    secondary = SuccessMint,
    onSecondary = EmeraldVoid,
    secondaryContainer = EmeraldCardSurface,
    onSecondaryContainer = IvoryParchment,
    tertiary = IvoryParchment,
    onTertiary = InkCharcoal,
    background = EmeraldVoid,
    onBackground = IvoryParchment,
    surface = EmeraldTable,
    onSurface = IvoryParchment,
    surfaceVariant = EmeraldSurface,
    onSurfaceVariant = MutedSageText,
    outline = EmeraldOutline,
    outlineVariant = DeepGold,
    error = AlertRuby,
    onError = EmeraldVoid
)

val DecorumShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun DecorumTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DecorumColorScheme,
        typography = DecorumTypography,
        shapes = DecorumShapes,
        content = content
    )
}
