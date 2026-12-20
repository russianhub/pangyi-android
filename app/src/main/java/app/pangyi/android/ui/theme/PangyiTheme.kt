package app.pangyi.android.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppThemePreference

// Exact iOS PangyiAccent & brand design tokens (from pangyi-ios Assets.xcassets & StudyHome.swift)
val PangyiAccentLight = Color(0xFFA6401D)
val PangyiAccentDark = Color(0xFFFF9C66)
val PangyiStressRedLight = Color(0xFFDB383D)
val PangyiStressRedDark = Color(0xFFFF6E6E)

val PangyiGroupedBgLight = Color(0xFFF2F2F7)
val PangyiGroupedBgDark = Color(0xFF000000)
val PangyiCardSurfaceLight = Color(0xFFFFFFFF)
val PangyiCardSurfaceDark = Color(0xFF1C1C1E)
val PangyiCardBorderLight = Color(0x0D000000)
val PangyiCardBorderDark = Color(0x1AFFFFFF)

val PangyiHeroStartLight = Color(0xFF2459E0)
val PangyiHeroEndLight = Color(0xFF0594A3)
val PangyiHeroStartDark = Color(0xFF1C3D9E)
val PangyiHeroEndDark = Color(0xFF085C70)

val PangyiArenaStart = Color(0xFF1F2E54)
val PangyiArenaEnd = Color(0xFF38477A)

// Legacy aliases preserved for compatibility with existing screens
val PangyiCrimson = PangyiAccentLight
val PangyiCrimsonLight = Color(0xFFC25128)
val PangyiIndigo = Color(0xFF2459E0)
val PangyiGold = Color(0xFFF59E0B)

// iOS POS badge tints
val PangyiPosNoun = Color(0xFF2670E0)
val PangyiPosVerb = Color(0xFF7D47DB)
val PangyiPosAdj = Color(0xFF0A948F)
val PangyiPosAdv = Color(0xFFE0751A)
val PangyiPosInterj = Color(0xFFDB3D70)
val PangyiPosOther = Color(0xFF4D5CD1)

private val LightColors = lightColorScheme(
    primary = PangyiAccentLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFCE9DF),
    onPrimaryContainer = Color(0xFF6B240C),
    secondary = PangyiHeroStartLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8F0FE),
    onSecondaryContainer = Color(0xFF15388A),
    tertiary = PangyiHeroEndLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0F4F6),
    onTertiaryContainer = Color(0xFF044D56),
    background = PangyiGroupedBgLight,
    onBackground = Color(0xFF1C1C1E),
    surface = PangyiCardSurfaceLight,
    onSurface = Color(0xFF1C1C1E),
    surfaceVariant = Color(0xFFE5E5EA),
    onSurfaceVariant = Color(0xFF6C6C70),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = PangyiCardSurfaceLight,
    surfaceContainerLow = PangyiCardSurfaceLight,
    surfaceContainer = PangyiCardSurfaceLight,
    surfaceContainerHigh = Color(0xFFF2F2F7),
    surfaceContainerHighest = Color(0xFFE5E5EA),
    outline = Color(0xFFD1D1D6),
    outlineVariant = Color(0xFFE5E5EA)
)

private val DarkColors = darkColorScheme(
    primary = PangyiAccentDark,
    onPrimary = Color(0xFF3B1303),
    primaryContainer = Color(0xFF5A2310),
    onPrimaryContainer = Color(0xFFFFDBCA),
    secondary = Color(0xFF8AB4F8),
    onSecondary = Color(0xFF0D255E),
    secondaryContainer = Color(0xFF1E3266),
    onSecondaryContainer = Color(0xFFDCE7FF),
    tertiary = Color(0xFF4DD0E1),
    onTertiary = Color(0xFF00363D),
    tertiaryContainer = Color(0xFF0A4752),
    onTertiaryContainer = Color(0xFFC8F3F8),
    background = PangyiGroupedBgDark,
    onBackground = Color(0xFFF2F2F7),
    surface = PangyiCardSurfaceDark,
    onSurface = Color(0xFFF2F2F7),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFAEAEB2),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = PangyiCardSurfaceDark,
    surfaceContainerLow = PangyiCardSurfaceDark,
    surfaceContainer = PangyiCardSurfaceDark,
    surfaceContainerHigh = Color(0xFF2C2C2E),
    surfaceContainerHighest = Color(0xFF3A3A3C),
    outline = Color(0xFF3A3A3C),
    outlineVariant = Color(0xFF2C2C2E)
)

@Composable
fun PangyiTheme(
    prefs: AppPreferences,
    content: @Composable () -> Unit
) {
    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }

    val context = LocalContext.current
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    val colorScheme = when {
        prefs.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> DarkColors
        else -> LightColors
    }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale * prefs.fontScale.multiplier
    )

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
