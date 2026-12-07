/*
 * Stubs for the Spotify App Remote SDK.
 *
 * The real SDK is NOT on Maven Central, only available as an AAR in the GitHub releases:
 *   https://github.com/spotify/android-sdk/releases  →  spotify-app-remote-release-<version>.aar
 * It lives in THIS folder and is included directly by app/build.gradle.kts
 * (AGP 9 allows local AARs only in app modules, not in libraries that are bundled as an AAR).
 *
 * This module only contains small API stubs (src/stub) and is only used when the AAR is missing –
 * the app then permanently shows "music is sleeping".
 */
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "ch.kidsplayer.spotifyremote"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets["main"].java.directories.add("src/stub/java")
}
