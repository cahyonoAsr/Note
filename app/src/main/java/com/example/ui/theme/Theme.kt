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
    primary = TerracottaPrimary,
    onPrimary = TerracottaOnPrimary,
    primaryContainer = TerracottaPrimaryContainer,
    onPrimaryContainer = TerracottaOnPrimaryContainer,
    secondary = WarmSandSecondary,
    onSecondary = WarmSandOnSecondary,
    secondaryContainer = WarmSandSecondaryContainer,
    onSecondaryContainer = WarmSandOnSecondaryContainer,
    tertiary = AmberTertiary,
    onTertiary = AmberOnTertiary,
    tertiaryContainer = AmberTertiaryContainer,
    onTertiaryContainer = AmberOnTertiaryContainer,
    background = RoseBackgroundLight,
    onBackground = InkOnSurfaceLight,
    surface = RoseSurfaceLight,
    onSurface = InkOnSurfaceLight,
    surfaceVariant = RoseSurfaceVariantLight,
    onSurfaceVariant = InkOnSurfaceVariantLight,
    surfaceContainerLow = RoseSurfaceContainerLowLight,
    surfaceContainer = RoseSurfaceContainerLight,
    surfaceContainerHigh = RoseSurfaceContainerHighLight,
    outline = RoseOutlineLight,
    outlineVariant = RoseOutlineVariantLight
)

private val DarkColorScheme = darkColorScheme(
    primary = TerracottaPrimaryDark,
    onPrimary = TerracottaOnPrimaryDark,
    primaryContainer = TerracottaPrimaryContainerDark,
    onPrimaryContainer = TerracottaOnPrimaryContainerDark,
    secondary = WarmSandSecondaryDark,
    onSecondary = WarmSandOnSecondaryDark,
    secondaryContainer = WarmSandSecondaryContainerDark,
    onSecondaryContainer = WarmSandOnSecondaryContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = AmberOnTertiaryDark,
    tertiaryContainer = AmberTertiaryContainerDark,
    onTertiaryContainer = AmberOnTertiaryContainerDark,
    background = EspressoBackgroundDark,
    onBackground = CreamOnSurfaceDark,
    surface = EspressoSurfaceDark,
    onSurface = CreamOnSurfaceDark,
    surfaceVariant = EspressoSurfaceVariantDark,
    onSurfaceVariant = CreamOnSurfaceVariantDark,
    surfaceContainerLow = EspressoSurfaceContainerLowDark,
    surfaceContainer = EspressoSurfaceContainerDark,
    surfaceContainerHigh = EspressoSurfaceContainerHighDark,
    outline = EspressoOutlineDark,
    outlineVariant = EspressoOutlineVariantDark
)

val NotaVaultShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NotaVaultTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = NotaVaultShapes,
        content = content
    )
}
