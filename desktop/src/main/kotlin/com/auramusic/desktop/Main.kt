package com.auramusic.desktop

import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.GraphicsEnvironment
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade

fun main() {
    // Coil 3 has no platform default network fetcher on JVM, so register one up front.
    // Without this AsyncImage cannot load artwork over HTTPS.
    SingletonImageLoader.setSafe { context ->
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory()) }
            .crossfade(true)
            .build()
    }

    application {
        // Fit the window to the actual screen so it never opens larger than a
        // small laptop display. The UI is designed for 1280×860 but scales down.
        val screen = runCatching {
            GraphicsEnvironment.getLocalGraphicsEnvironment()
                .defaultScreenDevice
                .defaultConfiguration
                .bounds
        }.getOrNull()
        val w = screen?.width ?: 1280
        val h = screen?.height ?: 860
        val winW = minOf(1280, (w * 0.94).toInt()).coerceAtLeast(800)
        val winH = minOf(860, (h * 0.90).toInt()).coerceAtLeast(560)

        val windowState = rememberWindowState(size = DpSize(winW.dp, winH.dp))
        Window(
            onCloseRequest = ::exitApplication,
            title = "AuraMusic",
            state = windowState,
            icon = painterResource("aura_icon_256.png"),
        ) {
            AuraMusicApp()
        }
    }
}
