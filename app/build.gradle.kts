import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.gradle.jvm.toolchain.JavaLanguageVersion
import java.util.Properties

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}

// One version for every AuraMusic app (Android mobile/TV and Desktop).
val sharedVersionName = (findProperty("auramusic.versionName") as? String)?.takeIf { it.isNotBlank() } ?: "3.3.0"
val sharedVersionCode = (findProperty("auramusic.versionCode") as? String)?.toIntOrNull() ?: 30
plugins {
    id("com.android.application")
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.ksp)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}


android {
    namespace = "com.auramusic.app"
    compileSdk = 36
    ndkVersion = "27.0.12077973"

    defaultConfig {
        applicationId = "com.auramusic.app"
        minSdk = 23
        targetSdk = 36
        versionCode = sharedVersionCode
        versionName = sharedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true

        // Last.fm API key/secret: public, hardcoded constants (extractable from the
        // published APK). They must live in source so F-Droid's rebuild produces the
        // identical APK for reproducible-build verification (Binaries:).
        val lastFmKey = "ee37f3931db0c91b74aa7da3591b46b8"
        val lastFmSecret = "dc50957a1702d0e4907f0ae603de882d"

        buildConfigField("String", "LASTFM_API_KEY", "\"$lastFmKey\"")
        buildConfigField("String", "LASTFM_SECRET", "\"$lastFmSecret\"")

        // BetterLyrics API key: intentionally empty in source (the v3.2.0 release APK
        // shipped with "", and the provider works without a key -- see BetterLyrics.kt).
        // Hardcoding "" keeps every build deterministic and reproducible.
        val betterLyricsKey = ""
        buildConfigField("String", "BETTERLYRICS_API_KEY", "\"$betterLyricsKey\"")

        // Discord application ID used for OAuth2 login and Rich Presence
        buildConfigField("Long", "DISCORD_APP_ID", "1450052823617372160L")
    }
    
    externalNativeBuild {
        cmake {
            path("src/main/cpp/vibrafp/lib/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    flavorDimensions += listOf("variant", "ui", "abi")
    productFlavors {
        // FOSS variant (default) - F-Droid compatible, no Google Play Services
        create("foss") {
            dimension = "variant"
            isDefault = true
            buildConfigField("Boolean", "CAST_AVAILABLE", "false")
        }
        
        // GMS variant - with Google Cast support (requires Google Play Services)
        create("gms") {
            dimension = "variant"
            buildConfigField("Boolean", "CAST_AVAILABLE", "true")
        }

        // Architecture-specific release APKs. These intentionally use neither the FOSS nor
        // GMS flavor name; they share the non-Cast implementation without branding as FOSS.
        create("standalone") {
            dimension = "variant"
            buildConfigField("Boolean", "CAST_AVAILABLE", "false")
        }
        
        create("universal") {
            dimension = "abi"
            ndk {
                abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
            }
            buildConfigField("String", "ARCHITECTURE", "\"universal\"")
        }
        create("arm64") {
            dimension = "abi"
            ndk { abiFilters += "arm64-v8a" }
            buildConfigField("String", "ARCHITECTURE", "\"arm64\"")
        }
        create("armeabi") {
            dimension = "abi"
            ndk { abiFilters += "armeabi-v7a" }
            buildConfigField("String", "ARCHITECTURE", "\"armeabi\"")
        }
        create("x86") {
            dimension = "abi"
            ndk { abiFilters += "x86" }
            buildConfigField("String", "ARCHITECTURE", "\"x86\"")
        }
        create("x86_64") {
            dimension = "abi"
            ndk { abiFilters += "x86_64" }
            buildConfigField("String", "ARCHITECTURE", "\"x86_64\"")
        }

        create("mobile") {
            dimension = "ui"
            isDefault = true
        }

        create("tv") {
            dimension = "ui"
        }
    }

    sourceSets {
        getByName("main") {
            kotlin.srcDir("src/main/kotlin")
        }
        getByName("foss") {
            kotlin.srcDirs("src/foss/kotlin")
        }
        getByName("gms") {
            kotlin.srcDirs("src/gms/kotlin")
        }
        getByName("standalone") {
            kotlin.srcDirs("src/foss/kotlin")
            manifest.srcFile("src/foss/AndroidManifest.xml")
        }
        getByName("tv") {
            kotlin.srcDirs("src/tv/kotlin")
            res.srcDirs("src/tv/res")
        }
    }

    signingConfigs {
        // Load from local.properties for persistent debug and release builds
        create("persistentDebug") {
            val storeFilePath = localProperties.getProperty("debug.persistent.storeFile", "")
            if (storeFilePath.isNotEmpty()) {
                storeFile = file(storeFilePath)
            }
            storePassword = localProperties.getProperty("debug.persistent.storePassword", "android")
            keyAlias = localProperties.getProperty("debug.persistent.keyAlias", "androiddebugkey")
            keyPassword = localProperties.getProperty("debug.persistent.keyPassword", "android")
        }
        
        create("release") {
            val storeFilePath = localProperties.getProperty("release.storeFile", "")
            if (storeFilePath.isNotEmpty()) {
                storeFile = file(storeFilePath)
            }
            storePassword = localProperties.getProperty("release.storePassword", "")
            keyAlias = localProperties.getProperty("release.keyAlias", "")
            keyPassword = localProperties.getProperty("release.keyPassword", "")
        }
        
        getByName("debug") {
            val storeFilePath = localProperties.getProperty("debug.storeFile", "")
            if (storeFilePath.isNotEmpty()) {
                storeFile = file(storeFilePath)
            }
            storePassword = localProperties.getProperty("debug.storePassword", "android")
            keyAlias = localProperties.getProperty("debug.keyAlias", "auramusicdebug")
            keyPassword = localProperties.getProperty("debug.keyPassword", "android")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isCrunchPngs = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
            externalNativeBuild {
                cmake {
                    arguments += listOf(
                        "-DENABLE_LTO=ON",
                        "-DCMAKE_BUILD_TYPE=Release"
                    )
                }
            }
            ndk {
                debugSymbolLevel = "NONE"
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            externalNativeBuild {
                cmake {
                    arguments += listOf(
                        "-DENABLE_LTO=OFF",
                        "-DCMAKE_BUILD_TYPE=Debug"
                    )
                }
            }
            ndk {
                debugSymbolLevel = "FULL"
            }
        }
    }

    // Custom APK naming for TV builds
    tasks.register("renameTvApk") {
        doLast {
            val apkDir = layout.buildDirectory.dir("outputs/apk").get().asFile
            apkDir.walkTopDown().filter {
                it.isFile && it.name.endsWith(".apk") &&
                it.name.contains("tv", ignoreCase = true) &&
                it.name.contains("release", ignoreCase = true)
            }.forEach { apkFile ->
                val newName = "AuraMusic-Tv.apk"
                val newFile = apkFile.parentFile.resolve(newName)
                apkFile.renameTo(newFile)
                println("Renamed TV APK: ${apkFile.name} -> $newName")
            }
        }
    }

    afterEvaluate {
        tasks.named("assembleFossTvUniversalRelease").configure {
            finalizedBy("renameTvApk")
        }
        tasks.named("assembleGmsTvUniversalRelease").configure {
            finalizedBy("renameTvApk")
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_25
        targetCompatibility = JavaVersion.VERSION_25
    }

    kotlin {
        jvmToolchain(25)
        compilerOptions {
            freeCompilerArgs.add("-Xannotation-default-target=param-property")
            jvmTarget.set(JvmTarget.JVM_25)
        }
    }

    java {
        toolchain {
            languageVersion = JavaLanguageVersion.of(25)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    lint {
        lintConfig = file("lint.xml")
        warningsAsErrors = false
        abortOnError = false
        checkDependencies = false
    }

    androidResources {
        generateLocaleConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
            keepDebugSymbols += listOf(
                "**/libandroidx.graphics.path.so",
                "**/libdatastore_shared_counter.so"
            )
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/NOTICE.md"
            excludes += "META-INF/CONTRIBUTORS.md"
            excludes += "META-INF/LICENSE.md"
            excludes += "META-INF/INDEX.LIST"
            excludes += "META-INF/io.netty.versions.properties"
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=kotlin.RequiresOptIn"
        )
        suppressWarnings.set(false)
    }
}

dependencies {
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)

    implementation(libs.guava)
    implementation(libs.coroutines.guava)
    implementation(libs.concurrent.futures)

    implementation(libs.activity)
    implementation(libs.hilt.navigation)
    implementation(libs.datastore)

    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.util)
    implementation(libs.compose.ui.tooling)
    implementation(libs.compose.animation)
    implementation(libs.compose.reorderable)

    implementation(libs.viewmodel)
    implementation(libs.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    implementation(libs.material3)
    implementation("androidx.compose.material:material-icons-extended:1.6.8")
    implementation(libs.palette)
    implementation(libs.materialKolor)

    implementation(libs.appcompat)

    implementation(libs.coil)
    implementation(libs.coil.network.okhttp)

    implementation(libs.ucrop)

    implementation(libs.shimmer)

    implementation(libs.media3)
    implementation(libs.media3.ui)
    implementation(libs.media3.session)
    implementation(libs.media3.okhttp)
    "tvImplementation"(libs.media3.transformer)
    "tvImplementation"(libs.media3.effect)
    "tvImplementation"(libs.media3.muxer)
    "tvImplementation"("com.squareup:gifencoder:0.10.1")

    // Google Cast - only included in GMS flavor (not available in F-Droid/FOSS builds)
    "gmsImplementation"(libs.media3.cast)
    "gmsImplementation"(libs.mediarouter)
    "gmsImplementation"(libs.cast.framework)

    implementation(libs.room.runtime)
    implementation(libs.kuromoji.ipadic)
    implementation(libs.tinypinyin)
    ksp(libs.room.compiler)
    implementation(libs.room.ktx)

    "tvImplementation"(libs.work.runtime)

    implementation(libs.apache.lang3)

    implementation(libs.hilt)
    implementation(libs.jsoup)
    ksp(libs.hilt.compiler)

    // Ktor for networking
    implementation(libs.browser)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.json)

    // VOSK offline speech recognition (wake word detection)
    implementation("com.alphacephei:vosk-android:0.3.75") {
        exclude(group = "net.java.dev.jna")
    }
    // Force latest JNA to fix Android 16 (SDK 36) UnsatisfiedLinkError
    // in com.sun.jna.Pointer peer field resolution
    implementation("net.java.dev.jna:jna:5.19.1@aar")

    implementation(project(":innertube"))
    implementation(project(":auravideo"))
    implementation(project(":kugou"))
    implementation(project(":lrclib"))
    implementation(project(":lastfm"))
    implementation(project(":betterlyrics"))
    implementation(project(":musixmatch"))
    implementation(project(":simpmusic"))
    implementation(project(":shazamkit"))
    implementation(project(":rush"))
    implementation(project(":paxsenix"))

    // Protobuf for message serialization (lite version for Android)
    implementation(libs.protobuf.javalite)
    implementation(libs.protobuf.kotlin.lite)

    coreLibraryDesugaring(libs.desugaring)

    implementation(libs.timber)

    // Android TV support
    implementation("androidx.leanback:leanback:1.2.0-alpha04")
    implementation("androidx.leanback:leanback-preference:1.2.0-alpha04")
    implementation("androidx.tv:tv-material:1.0.0-beta01")
    implementation("androidx.tv:tv-foundation:1.0.0-beta01")
    implementation("androidx.tvprovider:tvprovider:1.0.0")
}
