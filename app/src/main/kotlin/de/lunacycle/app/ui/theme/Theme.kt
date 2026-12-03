package de.lunacycle.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = TerracottaPrimaryLight,
    onPrimary = OnTerracottaPrimaryLight,
    primaryContainer = TerracottaContainerLight,
    onPrimaryContainer = OnTerracottaContainerLight,
    secondary = SageSecondaryLight,
    onSecondary = OnSageSecondaryLight,
    secondaryContainer = SageSecondaryContainerLight,
    onSecondaryContainer = OnSageSecondaryContainerLight,
    tertiary = SandTertiaryLight,
    onTertiary = OnSandTertiaryLight,
    tertiaryContainer = SandTertiaryContainerLight,
    onTertiaryContainer = OnSandTertiaryContainerLight,
    background = BackgroundLinenLight,
    onBackground = OnBackgroundCocoaLight,
    surface = SurfaceCreamLight,
    onSurface = OnSurfaceCocoaLight,
    surfaceVariant = SurfaceVariantPebbleLight,
    onSurfaceVariant = OnSurfaceVariantClayLight,
    outline = OutlineStoneLight,
    outlineVariant = OutlineVariantLinenLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = TerracottaPrimaryDark,
    onPrimary = OnTerracottaPrimaryDark,
    primaryContainer = TerracottaContainerDark,
    onPrimaryContainer = OnTerracottaContainerDark,
    secondary = SageSecondaryDark,
    onSecondary = OnSageSecondaryDark,
    secondaryContainer = SageSecondaryContainerDark,
    onSecondaryContainer = OnSageSecondaryContainerDark,
    tertiary = SandTertiaryDark,
    onTertiary = OnSandTertiaryDark,
    tertiaryContainer = SandTertiaryContainerDark,
    onTertiaryContainer = OnSandTertiaryContainerDark,
    background = BackgroundEspressoDark,
    onBackground = OnBackgroundCreamDark,
    surface = SurfaceEspressoDark,
    onSurface = OnSurfaceCreamDark,
    surfaceVariant = SurfaceVariantBarkDark,
    onSurfaceVariant = OnSurfaceVariantSandDark,
    outline = OutlineBarkDark,
    outlineVariant = OutlineVariantBarkDark,
)

val LocalLunaCycleColors = staticCompositionLocalOf { LightLunaCyclePalette }

@Composable
fun LunaCycleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val cyclePalette = if (darkTheme) DarkLunaCyclePalette else LightLunaCyclePalette

    CompositionLocalProvider(LocalLunaCycleColors provides cyclePalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LunaCycleTypography,
            shapes = LunaCycleShapes,
            content = content,
        )
    }
}
