package com.auramusic.desktop

import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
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
        val windowState = rememberWindowState(width = 1280.dp, height = 860.dp)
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
