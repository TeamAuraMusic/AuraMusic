package com.auramusic.desktop.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ── AuraMusic brand palette ──────────────────────────────────────────────────

val AuraPurple      = Color(0xFF7C4DFF)
val AuraPurpleLight = Color(0xFFB47CFF)
val AuraPurpleDark  = Color(0xFF4A00C8)
val AuraDeepBlack   = Color(0xFF0A0A0F)
val AuraSurface     = Color(0xFF141420)
val AuraSurface2    = Color(0xFF1E1E2E)
val AuraOnSurface   = Color(0xFFE0E0F0)
val AuraSubtle      = Color(0xFF8888AA)
val AuraError       = Color(0xFFCF6679)
val AuraGreen       = Color(0xFF4CAF50)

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
    error              = AuraError,
    onError            = Color.White,
    outline            = Color(0xFF44445A),
)

val LightColorScheme = lightColorScheme(
    primary            = AuraPurpleDark,
    onPrimary          = Color.White,
    primaryContainer   = Color(0xFFEADDFF),
    onPrimaryContainer = AuraPurpleDark,
    secondary          = AuraPurple,
    onSecondary        = Color.White,
    background         = Color(0xFFF6F5FF),
    onBackground       = Color(0xFF1A1A2E),
    surface            = Color.White,
    onSurface          = Color(0xFF1A1A2E),
    surfaceVariant     = Color(0xFFECE8F4),
    onSurfaceVariant   = Color(0xFF4A4760),
    error              = Color(0xFFB00020),
    onError            = Color.White,
    outline            = Color(0xFFB0AECC),
)

// ── Theme mode ────────────────────────────────────────────────────────────────

enum class AppTheme { DARK, LIGHT, BLACK }

val LocalAppTheme = staticCompositionLocalOf { AppTheme.DARK }

val BlackColorScheme = DarkColorScheme.copy(
    background = Color.Black,
    surface    = Color(0xFF0D0D0D),
)

@Composable
fun AuraMusicTheme(
    theme: AppTheme = AppTheme.DARK,
    content: @Composable () -> Unit,
) {
    val colors = when (theme) {
        AppTheme.DARK  -> DarkColorScheme
        AppTheme.LIGHT -> LightColorScheme
        AppTheme.BLACK -> BlackColorScheme
    }
    CompositionLocalProvider(LocalAppTheme provides theme) {
        MaterialTheme(
            colorScheme = colors,
            typography  = AuraTypography,
            content     = content,
        )
    }
}
