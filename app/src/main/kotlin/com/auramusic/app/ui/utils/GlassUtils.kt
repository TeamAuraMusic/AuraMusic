/**
 * Auramusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.app.ui.utils

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.auramusic.app.constants.LiquidGlassBlurRadiusKey
import com.auramusic.app.constants.LiquidGlassCornerRadiusKey
import com.auramusic.app.constants.LiquidGlassEffectKey
import com.auramusic.app.constants.LiquidGlassOpacityKey
import com.auramusic.app.utils.rememberPreference

/**
 * Liquid Glass Effect - Apple/iOS style frosted glass
 * Creates a translucent frosted glass appearance with blur effect
 * Adapts to light/dark themes automatically using surface luminance.
 * 
 * @param enabled Whether the liquid glass effect is enabled
 * @param cornerRadius The corner radius for the glass effect
 * @param alpha The transparency alpha (0.0 to 1.0)
 * @param blurRadius The blur intensity (requires Android 12+)
 */
@Composable
fun Modifier.liquidGlass(
    enabled: Boolean,
    cornerRadius: Dp = 16.dp,
    alpha: Float = 0.15f,
    blurRadius: Dp = 20.dp
): Modifier {
    return this.then(
        if (enabled) {
            val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            val glassBaseAlpha = if (isDark) alpha.coerceAtLeast(0.3f) else alpha
            val shineAlpha = if (isDark) 0.18f else 0.28f
            Modifier
                .clip(RoundedCornerShape(cornerRadius))
                .background(
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = glassBaseAlpha)
                )
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = shineAlpha),
                            Color.White.copy(alpha = shineAlpha * 0.3f),
                            Color.Transparent
                        )
                    ),
                    RoundedCornerShape(cornerRadius)
                )
        } else {
            Modifier
        }
    )
}

/**
 * Liquid Glass container - provides the frosted glass background
 */
@Composable
fun LiquidGlassContainer(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    if (enabled) {
        val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val baseAlpha = if (isDark) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.35f else 0.3f
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.2f else 0.15f
        }
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(cornerRadius))
                .background(
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = baseAlpha)
                )
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.16f else 0.22f),
                            Color.White.copy(alpha = if (isDark) 0.05f else 0.07f),
                            Color.Transparent
                        )
                    ),
                    RoundedCornerShape(cornerRadius)
                )
        ) {
            content()
        }
    } else {
        Box(modifier = modifier) {
            content()
        }
    }
}

/**
 * Simple frosted glass background for cards and containers
 */
@Composable
fun FrostedGlassCard(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    if (enabled) {
        val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val glassColor = MaterialTheme.colorScheme.surfaceVariant.copy(
            alpha = if (isDark) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.35f else 0.3f
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.25f else 0.2f
            }
        )
        val shimmerAlpha = if (isDark) 0.1f else 0.08f
        
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(cornerRadius))
                .background(
                    color = glassColor
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Color.White.copy(alpha = shimmerAlpha),
                        RoundedCornerShape(cornerRadius)
                    )
            ) {
                content()
            }
        }
    } else {
        Box(modifier = modifier) {
            content()
        }
    }
}

/**
 * Convenience modifier that reads liquid glass preferences and applies the effect.
 * Use this for quick integration in any composable.
 */
@Composable
fun Modifier.liquidGlassFromPrefs(): Modifier {
    val enabled by rememberPreference(LiquidGlassEffectKey, defaultValue = false)
    val blurRadius by rememberPreference(LiquidGlassBlurRadiusKey, defaultValue = 20f)
    val cornerRadius by rememberPreference(LiquidGlassCornerRadiusKey, defaultValue = 16f)
    val opacity by rememberPreference(LiquidGlassOpacityKey, defaultValue = 0.15f)
    return this.liquidGlass(
        enabled = enabled,
        cornerRadius = cornerRadius.dp,
        alpha = opacity,
        blurRadius = blurRadius.dp
    )
}

/**
 * Convenience container that reads liquid glass preferences and applies the effect.
 */
@Composable
fun LiquidGlassContainerFromPrefs(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val enabled by rememberPreference(LiquidGlassEffectKey, defaultValue = false)
    LiquidGlassContainer(
        enabled = enabled,
        modifier = modifier,
        cornerRadius = cornerRadius,
        content = content
    )
}
