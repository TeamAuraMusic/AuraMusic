import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.tasks.Copy
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.util.zip.ZipFile

plugins {
    kotlin("jvm")
    alias(libs.plugins.compose.desktop)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

// Same version and build number as the Android app; see gradle.properties.
val desktopVersionName = (findProperty("auramusic.versionName") as? String)?.takeIf { it.isNotBlank() } ?: "3.2.0"
val desktopVersionCode = (findProperty("auramusic.versionCode") as? String)?.toIntOrNull() ?: 29

// ── Installer version ─────────────────────────────────────────────────────────
// Windows Installer refuses to install a package whose ProductVersion is not
// newer than the installed one, so a rebuild of the *same* app version could
// never replace the previous install. The installer gets a monotonically
// increasing build number while the app version (DesktopBuildInfo) stays the
// same. CI supplies GITHUB_RUN_NUMBER; local builds fall back to the git
// commit count. This makes every build installable over the previous one
// without uninstalling first.
val installerBuildNumber: Int =
    providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.toIntOrNull()
        ?: providers.environmentVariable("BUILD_NUMBER").orNull?.toIntOrNull()
        ?: runCatching {
            val proc = ProcessBuilder("git", "rev-list", "--count", "HEAD")
                .directory(project.projectDir)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText().trim()
            proc.waitFor()
            out.toIntOrNull()
        }.getOrNull()
        ?: 0

fun installerPackageVersion(appVersion: String): String {
    val parts = appVersion.split('.').mapNotNull { it.toIntOrNull() }
    val major = parts.getOrElse(0) { 1 }
    val minor = parts.getOrElse(1) { 0 }
    // MSI/EXE product versions allow three numeric fields, each below 65536.
    val build = (parts.getOrElse(2) { 0 } + installerBuildNumber).coerceIn(1, 65_535)
    return "$major.$minor.$build"
}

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

// ── Bundled libmpv ────────────────────────────────────────────────────────────
// libmpv is a single self-contained native library (demuxers, decoders, HLS and
// DASH compiled in). The official Windows build is pinned so installers are
// reproducible; CI downloads it once and Gradle caches the archive under
// ~/.gradle/caches. The extracted files are added to the application resources
// and unpacked to the user's home on first launch by MpvRuntime.
//
// Override for a local build:
//   gradlew :desktop:syncMpvRuntime -Pauramusic.mpvLib="D:\path\to\libmpv-2.dll"
// On non-Windows hosts the task is skipped and the system libmpv is used.
val mpvVersion = "0.42.0"
val mpvArchiveName = "libmpv-v$mpvVersion-x86_64-w64-mingw32-gpl.zip"
val mpvArchiveUrl =
    "https://github.com/mpv-player/mpv/releases/download/v$mpvVersion/$mpvArchiveName"
val mpvReleaseApi = "https://api.github.com/repos/mpv-player/mpv/releases/latest"

fun mpvHttpConnection(url: String): HttpURLConnection =
    (URI(url).toURL().openConnection() as HttpURLConnection).apply {
        connectTimeout = 30_000
        readTimeout = 300_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "AuraMusic-desktop-build")
    }

fun downloadMpvArchive(url: String, destination: File) {
    val connection = mpvHttpConnection(url)
    connection.setRequestProperty("Accept", "application/octet-stream")
    try {
        val code = connection.responseCode
        if (code !in 200..299) {
            throw IOException("HTTP $code while downloading $url")
        }
        destination.parentFile?.mkdirs()
        connection.inputStream.use { input ->
            destination.outputStream().use { output -> input.copyTo(output) }
        }
    } finally {
        connection.disconnect()
    }
}

/** Resolve the current Windows x86_64 libmpv asset from the latest release. */
fun currentMpvAssetUrl(): String {
    val connection = mpvHttpConnection(mpvReleaseApi)
    connection.setRequestProperty("Accept", "application/vnd.github+json")
    System.getenv("GITHUB_TOKEN")
        ?.takeIf { it.isNotBlank() }
        ?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
    val body = try {
        val code = connection.responseCode
        if (code !in 200..299) throw IOException("GitHub API returned HTTP $code")
        connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
    return Regex("\"browser_download_url\"\\s*:\\s*\"([^\"]*libmpv-[^\"]*-x86_64-w64-mingw32-[^\"]*\\.zip)\"")
        .find(body)?.groupValues?.get(1)
        ?: throw IOException("No x86_64 libmpv asset found in the latest mpv release")
}

val mpvSource = providers.gradleProperty("auramusic.mpvLib")
val mpvResourceRoot = layout.buildDirectory.dir("generated/mpv-resources")
val mpvResourceDir = mpvResourceRoot.map { it.dir("mpv") }

sourceSets["main"].resources.srcDir(mpvResourceRoot)

val syncMpvRuntime = tasks.register("syncMpvRuntime") {
    group = "auramusic"
    description = "Bundles libmpv into the desktop app resources."
    inputs.property("mpvVersion", mpvVersion)
    inputs.property("mpvLib", mpvSource.orElse(""))
    outputs.dir(mpvResourceRoot)

    doLast {
        val out = mpvResourceDir.get().asFile
        out.deleteRecursively()
        out.mkdirs()

        val custom = mpvSource.orNull?.takeIf { it.isNotBlank() }?.let(::File)
        val isWindows = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)
        val copied = mutableListOf<String>()
        var bundledVersion = mpvVersion

        if (custom != null) {
            require(custom.isFile) { "auramusic.mpvLib does not point at a file: $custom" }
            val name = if (isWindows) "libmpv-2.dll" else custom.name
            custom.copyTo(File(out, name), overwrite = true)
            copied.add(name)
        } else if (isWindows) {
            val cacheRoot = File(gradle.gradleUserHomeDir, "caches/auramusic-mpv")

            fun archivePath(name: String): File =
                File(File(cacheRoot, name.removeSuffix(".zip")), name)

            fun usableArchive(file: File): Boolean =
                file.isFile && file.length() >= 1_000_000L &&
                    runCatching {
                        ZipFile(file).use { zip ->
                            zip.getEntry("libmpv-2.dll") != null ||
                                zip.getEntry("LICENSE.GPL") != null
                        }
                    }.getOrDefault(false)

            fun ensureArchive(url: String, name: String): File {
                val file = archivePath(name)
                if (usableArchive(file)) return file
                file.delete()
                file.parentFile.mkdirs()
                println("syncMpvRuntime: downloading $url")
                downloadMpvArchive(url, file)
                if (!usableArchive(file)) {
                    file.delete()
                    throw IOException("Downloaded libmpv archive is invalid: $url")
                }
                return file
            }

            var selectedName = mpvArchiveName
            val archive = try {
                ensureArchive(mpvArchiveUrl, selectedName)
            } catch (primary: Exception) {
                logger.warn(
                    "syncMpvRuntime: pinned libmpv archive unavailable " +
                        "(${primary.message}); resolving the latest release",
                )
                val fallbackUrl = try {
                    currentMpvAssetUrl()
                } catch (lookup: Exception) {
                    throw GradleException(
                        "Could not download pinned libmpv or resolve a replacement",
                        lookup,
                    )
                }
                selectedName = fallbackUrl.substringAfterLast('/')
                ensureArchive(fallbackUrl, selectedName)
            }

            bundledVersion = Regex(
                "libmpv-v(.+?)-\\d+-x86_64-w64-mingw32-[^/]*\\.zip",
            ).find(selectedName)?.groupValues?.get(1) ?: mpvVersion

            ZipFile(archive).use { zip ->
                for (entryName in listOf("libmpv-2.dll", "LICENSE.GPL")) {
                    val entry = zip.getEntry(entryName) ?: continue
                    zip.getInputStream(entry).use { input ->
                        File(out, entryName).outputStream().use { output -> input.copyTo(output) }
                    }
                    copied.add(entryName)
                }
            }
            if (copied.none { it.endsWith(".dll") }) {
                throw GradleException("$archive did not contain libmpv-2.dll")
            }
        } else {
            logger.lifecycle(
                "syncMpvRuntime: skipped on non-Windows host (system libmpv is used for " +
                    "development). Pass -Pauramusic.mpvLib=/path/to/libmpv.so to bundle one.",
            )
            return@doLast
        }

        val dll = copied.firstOrNull { it.endsWith(".dll") || it.contains(".so") || it.endsWith(".dylib") }
        val version = if (dll != null) "$bundledVersion:${File(out, dll).length()}" else bundledVersion
        File(out, "VERSION.txt").writeText(version)
        File(out, "FILES.txt").writeText(copied.sorted().joinToString("\n"))
        val mb = copied.sumOf { File(out, it).length() } / (1024.0 * 1024.0)
        println(
            "syncMpvRuntime: bundled ${copied.size} files (${"%.1f".format(mb)} MB) " +
                "into resources/mpv",
        )
    }
}

// Ensure the native library is in place before resources are packaged.
tasks.named("processResources") { dependsOn(syncMpvRuntime) }

// Platform resource folders are merged into one app-resources directory.
tasks.matching { it.name == "prepareAppResources" }.configureEach {
    (this as? Copy)?.duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

dependencies {
    implementation(project(":innertube-jvm"))
    // NewPipe types appear in stream-resolution code
    implementation(libs.newpipeextractor)

    // ── Lyrics providers (same sources as the mobile app, JVM build) ──────────
    implementation(project(":lyrics-jvm"))

    // ── Compose Desktop ───────────────────────────────────────────────────────
    implementation(compose.desktop.currentOs)
    implementation(compose.foundation)
    implementation(compose.material3)
    // Material icons — extended set needed for all icons used in the UI
    implementation(compose.materialIconsExtended)
    // Animation support (AnimatedContent, AnimatedVisibility, slideIn/Out)
    implementation(compose.animation)

    // ── Dynamic colour schemes from artwork seed colours ─────────────────────
    implementation(libs.materialKolor)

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
            // A newer installer build number on every build lets a rebuild of the
            // same app version replace the previous install instead of being
            // rejected as "the same version".
            msiPackageVersion = installerPackageVersion(desktopVersionName)
            exePackageVersion = installerPackageVersion(desktopVersionName)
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
