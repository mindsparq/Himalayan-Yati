package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val YetiDarkColorScheme = darkColorScheme(
    primary = IceAccent,
    onPrimary = ObsidianNight,
    primaryContainer = SlateCavern,
    onPrimaryContainer = SnowWhite,
    secondary = EmberOrange,
    onSecondary = ObsidianNight,
    secondaryContainer = FrostCard,
    onSecondaryContainer = CampfireGold,
    tertiary = FearViolet,
    onTertiary = ObsidianNight,
    background = ObsidianNight,
    onBackground = SnowWhite,
    surface = DeepGlacier,
    onSurface = SnowWhite,
    surfaceVariant = SlateCavern,
    onSurfaceVariant = ColdMist,
    outline = MutedSteel,
    error = DangerRed,
    onError = SnowWhite
)

private val YetiShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun YetiHimalayasTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = YetiDarkColorScheme,
        typography = YetiTypography,
        shapes = YetiShapes,
        content = content
    )
}
