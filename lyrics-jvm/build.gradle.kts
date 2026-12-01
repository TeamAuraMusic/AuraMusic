// Desktop/JVM build of the mobile lyrics providers.
//
// The seven provider modules (lrclib, betterlyrics, simpmusic, rush, paxsenix,
// musixmatch, kugou) are Android libraries. This module compiles the *same*
// sources against the JVM so the desktop app reuses the exact provider logic
// and provider order without changing the Android modules at all.
plugins {
    kotlin("jvm")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(21)

    sourceSets["main"].kotlin.srcDirs(
        "../lrclib/src/main/kotlin",
        "../betterlyrics/src/main/kotlin",
        "../simpmusic/src/main/kotlin",
        "../rush/src/main/kotlin",
        "../paxsenix/src/main/kotlin",
        "../musixmatch/src/main/kotlin",
        "../kugou/src/main/kotlin",
    )
}

dependencies {
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.client.encoding)
    implementation(libs.ktor.serialization.json)
    implementation(libs.jsoup)
    // JVM stand-in for Android's Timber.
    implementation(project(":timber-jvm"))
}
