import java.net.URI
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Geheimnisse / gerätespezifische Werte kommen aus local.properties (nicht eingecheckt).
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun localProp(key: String, default: String = ""): String =
    (localProps.getProperty(key) ?: System.getenv(key) ?: default).trim()

val spotifyClientId = localProp("SPOTIFY_CLIENT_ID")
val spotifyRedirectUri = localProp("SPOTIFY_REDIRECT_URI", "kidsplayer://callback")
val redirect = URI(spotifyRedirectUri)

android {
    namespace = "ch.kidsplayer"
    compileSdk {
        // Compose 1.13 verlangt mindestens API 37.1
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "ch.kidsplayer"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField("String", "SPOTIFY_CLIENT_ID", "\"$spotifyClientId\"")
        buildConfigField("String", "SPOTIFY_REDIRECT_URI", "\"$spotifyRedirectUri\"")
        buildConfigField("String", "DEFAULT_CONFIG_URL", "\"${localProp("KIDSPLAYER_CONFIG_URL")}\"")

        // Für den Intent-Filter der Spotify-Redirect-Activity (Browser-Fallback der Auth-Lib)
        manifestPlaceholders["redirectScheme"] = redirect.scheme ?: "kidsplayer"
        manifestPlaceholders["redirectHost"] = redirect.host ?: "callback"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.datastore.preferences)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // Spotify: App Remote SDK (lokales AAR-Modul) + Auth Library (Maven Central)
    implementation(project(":libs:spotify-app-remote"))
    implementation(libs.spotify.auth)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
