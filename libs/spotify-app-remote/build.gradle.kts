/*
 * Stubs für das Spotify App Remote SDK.
 *
 * Das echte SDK gibt es NICHT auf Maven Central, sondern nur als AAR in den GitHub-Releases:
 *   https://github.com/spotify/android-sdk/releases  →  spotify-app-remote-release-<version>.aar
 * Es liegt in DIESEM Ordner und wird von app/build.gradle.kts direkt eingebunden
 * (AGP 9 erlaubt lokale AARs nur in App-Modulen, nicht in Libraries, die als AAR gebündelt werden).
 *
 * Dieses Modul enthält nur kleine API-Stubs (src/stub) und wird nur verwendet, wenn das AAR fehlt –
 * die App zeigt dann dauerhaft "Musik schläft".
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
