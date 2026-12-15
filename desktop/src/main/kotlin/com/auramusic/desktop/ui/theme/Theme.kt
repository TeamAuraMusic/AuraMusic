package com.auramusic.desktop.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme

// ── AuraMusic brand palette ──────────────────────────────────────────────────

val AuraPurple      = Color(0xFF8B5CF6)
val AuraPurpleLight = Color(0xFFC4B5FD)
val AuraPurpleDark  = Color(0xFF5B21B6)
val AuraDeepBlack   = Color(0xFF08070D)
val AuraSurface     = Color(0xFF12101A)
val AuraSurface2    = Color(0xFF1A1726)
val AuraSurface3    = Color(0xFF231F31)
val AuraOnSurface   = Color(0xFFF1F0F4)
val AuraSubtle      = Color(0xFFA7A5B1)
val AuraError       = Color(0xFFF87171)
val AuraGreen       = Color(0xFF4ADE80)

// ── Color schemes ─────────────────────────────────────────────────────────────

val DarkColorScheme = darkColorScheme(
    primary            = AuraPurple,
    onPrimary          = Color.White,
    primaryContainer   = AuraPurpleDark,
    onPrimaryContainer = AuraPurpleLight,
    secondary          = AuraPurpleLight,
    onSecondary        = AuraDeepBlack,
    background         = AuraDeepBlack,
    onBackground       = AuraOnSurface,
    surface            = AuraSurface,
    onSurface          = AuraOnSurface,
    surfaceVariant     = AuraSurface2,
    onSurfaceVariant   = AuraSubtle,
    surfaceContainer   = AuraSurface2,
    surfaceContainerLow = Color(0xFF100E17),
    surfaceContainerLowest = Color(0xFF0B0A11),
    surfaceContainerHigh = AuraSurface3,
    error              = AuraError,
    onError            = Color(0xFF2A0A0A),
    outline            = Color(0xFF3A3A56),
    outlineVariant     = Color(0xFF2A2A42),
)

val LightColorScheme = lightColorScheme(
    primary            = AuraPurpleDark,
    onPrimary          = Color.White,
    primaryContainer   = Color(0xFFEDE9FE),
    onPrimaryContainer = AuraPurpleDark,
    secondary          = AuraPurple,
    onSecondary        = Color.White,
    background         = Color(0xFFF7F6FC),
    onBackground       = Color(0xFF14142B),
    surface            = Color.White,
    onSurface          = Color(0xFF14142B),
    surfaceVariant     = Color(0xFFF0EEF9),
    onSurfaceVariant   = Color(0xFF5A5872),
    surfaceContainer   = Color(0xFFFAF9FE),
    surfaceContainerHigh = Color(0xFFF1EFFA),
    error              = Color(0xFFB91C1C),
    onError            = Color.White,
    outline            = Color(0xFFC9C5DD),
    outlineVariant     = Color(0xFFE6E3F0),
)

// ── Theme mode ────────────────────────────────────────────────────────────────

enum class AppTheme { DARK, LIGHT, BLACK }

val LocalAppTheme = staticCompositionLocalOf { AppTheme.DARK }

val BlackColorScheme = DarkColorScheme.copy(
    background = Color.Black,
    surface    = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF111111),
    surfaceContainerHigh = Color(0xFF181818),
)

@Composable
fun AuraMusicTheme(
    theme: AppTheme = AppTheme.DARK,
    dynamicSeed: Color? = null,
    content: @Composable () -> Unit,
) {
    val base = when (theme) {
        AppTheme.DARK  -> DarkColorScheme
        AppTheme.LIGHT -> LightColorScheme
        AppTheme.BLACK -> BlackColorScheme
    }
    // When a seed colour from the playing artwork is available, generate the whole
    // Material scheme from it (same generator the mobile app uses) so the app takes
    // on the colours of the current cover art.
    val colors = if (dynamicSeed != null) {
        val scheme = rememberDynamicColorScheme(
            seedColor = dynamicSeed,
            isDark = theme != AppTheme.LIGHT,
            style = PaletteStyle.TonalSpot,
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
        )
        if (theme == AppTheme.BLACK) {
            scheme.copy(
                background = Color.Black,
                surface = Color(0xFF0A0A0A),
                surfaceContainer = Color(0xFF111111),
                surfaceContainerHigh = Color(0xFF181818),
            )
        } else {
            scheme
        }
    } else {
        base
    }
    CompositionLocalProvider(LocalAppTheme provides theme) {
        MaterialTheme(
            colorScheme = colors,
            typography  = AuraTypography,
            content     = content,
        )
    }
}
