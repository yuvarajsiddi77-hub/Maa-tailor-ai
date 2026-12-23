package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = SilkMaroon,
    onPrimary = WarmIvory,
    primaryContainer = RoseSilkContainer,
    onPrimaryContainer = DeepWine,
    secondary = ZariGold,
    onSecondary = WarmIvory,
    secondaryContainer = ChampagneSilk,
    onSecondaryContainer = DeepBronze,
    tertiary = PeacockTeal,
    onTertiary = WarmIvory,
    tertiaryContainer = SoftJadeContainer,
    onTertiaryContainer = DeepPeacock,
    background = IvoryMuslin,
    onBackground = EspressoInk,
    surface = IvoryMuslin,
    onSurface = EspressoInk,
    surfaceVariant = WarmLinen,
    onSurfaceVariant = WarmTaupe,
    surfaceContainerLowest = PureCream,
    surfaceContainerLow = SoftParchment,
    surfaceContainer = WarmLinen,
    surfaceContainerHigh = SandLinen,
    outline = ThreadBorder,
    outlineVariant = SoftThread,
    error = CrimsonError,
    onError = WarmIvory,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = DeepWine
)

private val DarkColors = darkColorScheme(
    primary = DarkRosePrimary,
    onPrimary = DarkWineOnPrimary,
    primaryContainer = DarkMaroonContainer,
    onPrimaryContainer = RoseSilkContainer,
    secondary = DarkGoldSecondary,
    onSecondary = DeepBronze,
    secondaryContainer = DarkGoldContainer,
    onSecondaryContainer = ChampagneSilk,
    tertiary = DarkTealTertiary,
    onTertiary = DeepPeacock,
    tertiaryContainer = DarkTealContainer,
    onTertiaryContainer = SoftJadeContainer,
    background = DarkPlumGround,
    onBackground = DarkInk,
    surface = DarkPlumGround,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkTaupe,
    surfaceContainerLowest = DarkPlumGround,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    outline = DarkTaupe,
    outlineVariant = DarkThread,
    error = DarkRosePrimary,
    onError = DarkWineOnPrimary,
    errorContainer = DarkMaroonContainer,
    onErrorContainer = RoseSilkContainer
)

val MaaTailorShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MaaTailorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MaaTailorTypography,
        shapes = MaaTailorShapes,
        content = content
    )
}
