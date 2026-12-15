pluginManagement {
    repositories {
        // Maven Central mirror first, the same one dependencyResolutionManagement uses.
        // The Hilt plugin is only on Maven Central, and repo.maven.apache.org answers
        // some build hosts with HTTP 429 or blocks them. Gradle fails on that instead of
        // trying the next repository, so Maven Central is kept last, for fallback only.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        google()
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // Maven Central mirror first: some build hosts block repo.maven.apache.org.
        // Then Google Maven (AndroidX, Media3, WorkManager), which Maven Central does not
        // host. Maven Central is kept last: when a package is not there it answers HTTP
        // 429 instead of 404 under load, and Gradle fails the build instead of moving on.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        google()
        maven { url = uri("https://jitpack.io") }
        maven { url = uri("https://s01.oss.sonatype.org/content/repositories/snapshots/") }
        maven { url = uri("https://s01.oss.sonatype.org/content/repositories/releases/") }
        mavenCentral()
    }
}

rootProject.name = "AuraMusic"

include(":app")
include(":desktop")
include(":innertube-jvm")
include(":lyrics-jvm")
include(":timber-jvm")
include(":previewprobe")
include(":innertube")
include(":auravideo")
include(":kugou")
include(":lrclib")
include(":kizzy")
include(":lastfm")
include(":betterlyrics")
include(":simpmusic")
include(":shazamkit")
include(":rush")
include(":paxsenix")
include(":musixmatch")
