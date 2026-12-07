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

// Reihenfolge: -PKEY=… (z. B. für das öffentliche Release ohne Client-ID), local.properties, Umgebung.
fun localProp(key: String, default: String = ""): String =
    (findProperty(key) as String? ?: localProps.getProperty(key) ?: System.getenv(key) ?: default).trim()

val spotifyClientId = localProp("SPOTIFY_CLIENT_ID")
val spotifyRedirectUri = localProp("SPOTIFY_REDIRECT_URI", "kidsplayer://callback")
val redirect = URI(spotifyRedirectUri)

// Spotify App Remote SDK: das AAR aus libs/spotify-app-remote/ direkt in die App einbinden.
// (AGP 9 verbietet lokale AARs in Library-Modulen, sobald diese selbst als AAR gebündelt werden.)
// Fehlt es, wird gegen die Stubs im Modul :libs:spotify-app-remote kompiliert.
val spotifyRemoteAar: File? = rootProject.file("libs/spotify-app-remote")
    .listFiles { f -> f.name.startsWith("spotify-app-remote") && f.name.endsWith(".aar") }
    ?.maxByOrNull { it.name }
if (spotifyRemoteAar == null) {
    logger.warn(
        "WARNUNG: Spotify App Remote AAR fehlt in libs/spotify-app-remote/ – es wird gegen Stubs gebaut. " +
            "Die App kann so KEINE Musik abspielen. Siehe README, Abschnitt 'Spotify SDK'.",
    )
} else {
    logger.lifecycle("Spotify App Remote SDK: ${spotifyRemoteAar.name}")
}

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
        versionCode = 2
        versionName = "1.1.0"

        buildConfigField("String", "SPOTIFY_CLIENT_ID", "\"$spotifyClientId\"")
        buildConfigField("String", "SPOTIFY_REDIRECT_URI", "\"$spotifyRedirectUri\"")
        buildConfigField("String", "DEFAULT_CONFIG_URL", "\"${localProp("KIDSPLAYER_CONFIG_URL")}\"")

        // Für den Intent-Filter der Spotify-Redirect-Activity (Browser-Fallback der Auth-Lib)
        manifestPlaceholders["redirectScheme"] = redirect.scheme ?: "kidsplayer"
        manifestPlaceholders["redirectHost"] = redirect.host ?: "callback"
    }

    // Release-Signatur: eigener Keystore aus local.properties/Umgebung, sonst der Debug-Keystore.
    // Wichtig: Updates im Kiosk gehen nur mit demselben Schlüssel (siehe README, "Updates via USB").
    val releaseStore = localProp("RELEASE_STORE_FILE")
    signingConfigs {
        if (releaseStore.isNotEmpty()) {
            create("release") {
                storeFile = file(releaseStore)
                storePassword = localProp("RELEASE_STORE_PASSWORD")
                keyAlias = localProp("RELEASE_KEY_ALIAS")
                keyPassword = localProp("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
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

    // Spotify: App Remote SDK (lokales AAR, sonst Stubs) + Auth Library (Maven Central)
    if (spotifyRemoteAar != null) {
        implementation(files(spotifyRemoteAar))
        // Das App Remote SDK braucht Gson zur Laufzeit (siehe Spotify-Doku).
        implementation(libs.gson)
    } else {
        implementation(project(":libs:spotify-app-remote"))
    }
    implementation(libs.spotify.auth)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
