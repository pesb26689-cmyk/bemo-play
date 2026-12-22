package com.lostf1sh.pixelplayeross.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.core.view.WindowCompat
import com.lostf1sh.pixelplayeross.data.preferences.InterfaceAppearance
import com.lostf1sh.pixelplayeross.data.preferences.ThemePreset
import com.lostf1sh.pixelplayeross.presentation.viewmodel.ColorSchemePair
import androidx.core.graphics.ColorUtils

val LocalPixelPlayerDarkTheme = staticCompositionLocalOf { false }
val LocalPixelPlayerAmoledTheme = staticCompositionLocalOf { false }
val LocalShowScrollbar = staticCompositionLocalOf { true }
internal val LocalUseSystemFont = staticCompositionLocalOf { false }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Suppress("DEPRECATION")
@Composable
fun PixelPlayerStatusBarStyle(
    color: Color,
    useDarkIcons: Boolean = ColorUtils.calculateLuminance(color.toArgb()) > 0.55,
    navigationColor: Color? = null,
    useDarkNavigationIcons: Boolean = navigationColor
        ?.let { ColorUtils.calculateLuminance(it.toArgb()) > 0.55 }
        ?: useDarkIcons
) {
    val view = LocalView.current
    if (view.isInEditMode) return

    val updateNavigationBar = navigationColor != null
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
        }

        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = useDarkIcons

            if (updateNavigationBar) {
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                isAppearanceLightNavigationBars = useDarkNavigationIcons
            }
        }
    }
}

val DarkColorScheme = darkColorScheme(
    primary = BemoPalette.Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF231B45),
    onPrimaryContainer = BemoPalette.TextPrimary,
    secondary = BemoPalette.AccentSoft,
    onSecondary = BemoPalette.SelectedChipText,
    secondaryContainer = Color(0xFF1D1938),
    onSecondaryContainer = BemoPalette.TextPrimary,
    tertiary = BemoPalette.NeonCyan,
    onTertiary = Color(0xFF001F2E),
    tertiaryContainer = Color(0xFF0F2B40),
    onTertiaryContainer = Color(0xFFC8EEFF),
    background = BemoPalette.Background,
    onBackground = BemoPalette.TextPrimary,
    surface = BemoPalette.Card,
    onSurface = BemoPalette.TextPrimary,
    surfaceVariant = BemoPalette.CardElevated,
    onSurfaceVariant = BemoPalette.TextSecondary,
    surfaceDim = BemoPalette.BackgroundBottom,
    surfaceBright = Color(0xFF272442),
    surfaceContainerLowest = BemoPalette.BackgroundBottom,
    surfaceContainerLow = Color(0xFF0C0C18),
    surfaceContainer = BemoPalette.Card,
    surfaceContainerHigh = BemoPalette.CardElevated,
    surfaceContainerHighest = Color(0xFF22203A),
    outline = BemoPalette.Outline,
    outlineVariant = BemoPalette.CardBorder,
    error = Color(0xFFFF5C75),
    onError = Color.White
)

val LightColorScheme = lightColorScheme(
    primary = BemoPalette.NeonIndigo,
    onPrimary = PixelPlayerWhite,
    primaryContainer = Color(0xFFE7E2FF),
    onPrimaryContainer = Color(0xFF180A52),
    secondary = BemoPalette.NeonMagenta,
    onSecondary = PixelPlayerWhite,
    secondaryContainer = Color(0xFFFDE4F9),
    onSecondaryContainer = Color(0xFF560A4A),
    tertiary = Color(0xFF0088CC),
    onTertiary = PixelPlayerWhite,
    tertiaryContainer = Color(0xFFD9F3FF),
    onTertiaryContainer = Color(0xFF002D47),
    background = Color(0xFFF5F4FC),
    onBackground = Color(0xFF131126),
    surface = Color(0xFFFCFBFF),
    onSurface = Color(0xFF131126),
    surfaceVariant = Color(0xFFEBE8F7),
    onSurfaceVariant = Color(0xFF4D486B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F6FD),
    surfaceContainer = Color(0xFFF0EEF9),
    surfaceContainerHigh = Color(0xFFE9E6F5),
    surfaceContainerHighest = Color(0xFFE0DCF0),
    outline = Color(0xFF7B749E),
    outlineVariant = Color(0xFFD3CEEA),
    surfaceTint = BemoPalette.NeonIndigo,
    error = Color(0xFFD92D4E),
    onError = PixelPlayerWhite
)

fun isAmoledThemePreset(preset: String): Boolean = preset == ThemePreset.AMOLED

/** Keep the source palette's accents and content colors, replacing only its surface hierarchy. */
fun ColorScheme.withAmoledSurfaces(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceBright = Color(0xFF242424),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF080808),
    surfaceContainer = Color(0xFF101010),
    surfaceContainerHigh = Color(0xFF181818),
    surfaceContainerHighest = Color(0xFF242424),
    surfaceVariant = Color(0xFF242424),
)

/**
 * AMOLED always uses a dark palette, even when the app is set to light mode. The accents come
 * from [colorSchemePairOverride] (the app-wide now-playing palette) when the user enabled it,
 * otherwise from the wallpaper/dynamic dark scheme.
 */
internal fun resolveAmoledColorScheme(
    colorSchemePairOverride: ColorSchemePair?,
    wallpaperDarkScheme: () -> ColorScheme,
): ColorScheme = (colorSchemePairOverride?.dark ?: wallpaperDarkScheme()).withAmoledSurfaces()

fun getAmoledColorScheme(
    context: Context,
    colorSchemePairOverride: ColorSchemePair? = null,
): ColorScheme = resolveAmoledColorScheme(colorSchemePairOverride) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        try {
            dynamicDarkColorScheme(context)
        } catch (e: Exception) {
            DarkColorScheme
        }
    } else {
        DarkColorScheme
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PixelPlayerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorSchemePairOverride: ColorSchemePair? = null,
    themePreset: String = ThemePreset.DEFAULT,
    interfaceAppearance: InterfaceAppearance = InterfaceAppearance(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isAmoled = isAmoledThemePreset(themePreset)
    val finalColorScheme = when {
        isAmoled -> remember(context, colorSchemePairOverride) {
            getAmoledColorScheme(context, colorSchemePairOverride)
        }
        // The app's own palette is the product identity, so wallpaper-derived colors are no
        // longer the default. An explicit palette preset still wins (handled above).
        colorSchemePairOverride != null -> {
            if (darkTheme) colorSchemePairOverride.dark else colorSchemePairOverride.light
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    PixelPlayerStatusBarStyle(
        color = finalColorScheme.background,
        navigationColor = finalColorScheme.background
    )

    val systemDensity = LocalDensity.current
    val scalePercent = interfaceAppearance.scalePercent
    val interfaceDensity = remember(systemDensity, scalePercent) {
        if (scalePercent == InterfaceAppearance.DEFAULT_SCALE) {
            systemDensity
        } else {
            object : Density {
                override val density = systemDensity.density * scalePercent / 100f
                override val fontScale = systemDensity.fontScale
                override fun Dp.toSp(): TextUnit = with(systemDensity) { this@toSp.toSp() }
                override fun TextUnit.toDp(): Dp = with(systemDensity) { this@toDp.toDp() }
            }
        }
    }

    CompositionLocalProvider(
        LocalDensity provides interfaceDensity,
        LocalUseSystemFont provides interfaceAppearance.useSystemFont,
        LocalPixelPlayerDarkTheme provides (darkTheme || isAmoled),
        LocalPixelPlayerAmoledTheme provides isAmoled
    ) {
        MaterialTheme(
            colorScheme = finalColorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = if (interfaceAppearance.useSystemFont) SystemTypography else Typography,
            shapes = Shapes,
            content = content
        )
    }
}
