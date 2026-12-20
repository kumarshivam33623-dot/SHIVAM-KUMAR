package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = CardamomGreen,
    onPrimary = OnCardamomGreen,
    primaryContainer = CardamomContainer,
    onPrimaryContainer = OnCardamomContainer,
    secondary = MarigoldSaffron,
    onSecondary = OnMarigoldSaffron,
    secondaryContainer = MarigoldContainer,
    onSecondaryContainer = OnMarigoldContainer,
    tertiary = TerracottaSpice,
    onTertiary = OnTerracottaSpice,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = OnTerracottaContainer,
    background = WarmIvory,
    onBackground = DeepEspresso,
    surface = WarmIvory,
    onSurface = DeepEspresso,
    surfaceVariant = WarmSurface,
    onSurfaceVariant = MutedStone,
    surfaceContainerLowest = WarmIvory,
    surfaceContainerLow = WarmSurfaceLow,
    surfaceContainer = WarmSurface,
    surfaceContainerHigh = WarmSurfaceHigh,
    outline = SoftOutline,
    error = ErrorCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldGlow,
    onPrimary = OnEmeraldGlow,
    primaryContainer = EmeraldDarkContainer,
    onPrimaryContainer = OnEmeraldDarkContainer,
    secondary = SaffronGlow,
    onSecondary = OnSaffronGlow,
    secondaryContainer = SaffronDarkContainer,
    onSecondaryContainer = OnSaffronDarkContainer,
    tertiary = SpiceGlow,
    onTertiary = OnSpiceGlow,
    tertiaryContainer = SpiceDarkContainer,
    onTertiaryContainer = OnSpiceDarkContainer,
    background = NightBotanicalBg,
    onBackground = WarmCreamText,
    surface = NightBotanicalBg,
    onSurface = WarmCreamText,
    surfaceVariant = NightBotanicalSurface,
    onSurfaceVariant = MutedSageText,
    surfaceContainerLowest = NightBotanicalBg,
    surfaceContainerLow = NightBotanicalSurface,
    surfaceContainer = NightBotanicalSurface,
    surfaceContainerHigh = NightBotanicalHigh,
    outline = DarkOutline
)

val ChhotaBazaarShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ChhotaBazaarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ChhotaBazaarShapes,
        content = content
    )
}
