import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.tasks.Copy
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    alias(libs.plugins.compose.desktop)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

// Same version and build number as the Android app; see gradle.properties.
val desktopVersionName = (findProperty("auramusic.versionName") as? String)?.takeIf { it.isNotBlank() } ?: "3.2.0"
val desktopVersionCode = (findProperty("auramusic.versionCode") as? String)?.toIntOrNull() ?: 29

kotlin {
    jvmToolchain(21)
}

val generateDesktopBuildInfo by tasks.registering {
    val outputDir = layout.buildDirectory.dir("generated/sources/desktopBuildInfo")
    outputs.dir(outputDir)
    doLast {
        val packageDir = outputDir.get().asFile.resolve("com/auramusic/desktop")
        packageDir.mkdirs()
        packageDir.resolve("DesktopBuildInfo.kt").writeText(
            """
            package com.auramusic.desktop

            object DesktopBuildInfo {
                const val VERSION_NAME = "$desktopVersionName"
                const val VERSION_CODE = $desktopVersionCode
                const val VERSION_LABEL = "$desktopVersionName ($desktopVersionCode)"
            }
            """.trimIndent(),
        )
    }
}

kotlin.sourceSets.main {
    kotlin.srcDir(generateDesktopBuildInfo.map { it.outputs.files.singleFile })
}
tasks.named("compileKotlin") {
    dependsOn(generateDesktopBuildInfo)
}

// Platform resource folders are merged into one app-resources directory.
tasks.matching { it.name == "prepareAppResources" }.configureEach {
    (this as? Copy)?.duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

dependencies {
    implementation(project(":innertube-jvm"))
    // NewPipe types appear in stream-resolution code
    implementation(libs.newpipeextractor)

    // ── Compose Desktop ───────────────────────────────────────────────────────
    implementation(compose.desktop.currentOs)
    implementation(compose.foundation)
    implementation(compose.material3)
    // Material icons — extended set needed for all icons used in the UI
    implementation(compose.materialIconsExtended)
    // Animation support (AnimatedContent, AnimatedVisibility, slideIn/Out)
    implementation(compose.animation)

    // ── Coroutines ────────────────────────────────────────────────────────────
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)

    // ── Serialization (settings persistence) ─────────────────────────────────
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // ── Coil 3 for JVM (artwork image loading) ────────────────────────────────
    // coil-compose targets both Android and JVM when using the multiplatform artifact
    implementation("io.coil-kt.coil3:coil-compose:3.0.4")
    implementation("io.coil-kt.coil3:coil-network-ktor3:3.0.4")

    // ── JNA (libmpv binding) ──────────────────────────────────────────────────
    implementation(libs.jna)
}

compose.desktop.application {
    mainClass = "com.auramusic.desktop.MainKt"

    nativeDistributions {
        // Drop mpv-2.dll into desktop/resources/windows/ before packaging.
        appResourcesRootDir.set(layout.projectDirectory.dir("resources"))
        targetFormats(TargetFormat.Exe, TargetFormat.Msi)
        packageName    = "AuraMusic Desktop"
        packageVersion = desktopVersionName
        vendor         = "AuraMusic"
        copyright      = "GPL-3.0"
        // App icon shown on the desktop shortcut, Start menu and in the installer.
        // Each platform gets its own pre-rendered icon (see resources/aura_icon.*).

        windows {
            menu        = true
            shortcut    = true
            dirChooser  = true
            upgradeUuid = "6B5A84F0-6A3C-4D2E-9E11-6A6B4E2A1F7C"
            // Icon used by the .exe, Start-menu entry, desktop shortcut and MSI installer.
            iconFile.set(layout.projectDirectory.file("resources/aura_icon.ico"))
        }

        macOS {
            iconFile.set(layout.projectDirectory.file("resources/aura_icon.icns"))
        }

        linux {
            iconFile.set(layout.projectDirectory.file("resources/aura_icon.png"))
        }
    }

    buildTypes.release.proguard {
        isEnabled = false
    }
}
