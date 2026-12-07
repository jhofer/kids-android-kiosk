import java.net.URI
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Secrets / device-specific values come from local.properties (not checked in).
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

// Order: -PKEY=… (e.g. for the public release without a client ID), local.properties, environment.
fun localProp(key: String, default: String = ""): String =
    (findProperty(key) as String? ?: localProps.getProperty(key) ?: System.getenv(key) ?: default).trim()

val spotifyClientId = localProp("SPOTIFY_CLIENT_ID")
val spotifyRedirectUri = localProp("SPOTIFY_REDIRECT_URI", "kidsplayer://callback")
val redirect = URI(spotifyRedirectUri)

// Spotify App Remote SDK: include the AAR from libs/spotify-app-remote/ directly in the app.
// (AGP 9 forbids local AARs in library modules as soon as those are bundled as an AAR themselves.)
// If it is missing, the build compiles against the stubs in module :libs:spotify-app-remote.
val spotifyRemoteAar: File? = rootProject.file("libs/spotify-app-remote")
    .listFiles { f -> f.name.startsWith("spotify-app-remote") && f.name.endsWith(".aar") }
    ?.maxByOrNull { it.name }
if (spotifyRemoteAar == null) {
    logger.warn(
        "WARNING: Spotify App Remote AAR missing in libs/spotify-app-remote/ – building against stubs. " +
            "The app CANNOT play music this way. See README, section 'Spotify SDK (App Remote)'.",
    )
} else {
    logger.lifecycle("Spotify App Remote SDK: ${spotifyRemoteAar.name}")
}

android {
    namespace = "ch.kidsplayer"
    compileSdk {
        // Compose 1.13 requires at least API 37.1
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

        // For the intent filter of the Spotify redirect activity (browser fallback of the auth lib)
        manifestPlaceholders["redirectScheme"] = redirect.scheme ?: "kidsplayer"
        manifestPlaceholders["redirectHost"] = redirect.host ?: "callback"
    }

    // Release signing: own keystore from local.properties/environment, otherwise the debug keystore.
    // Important: updates in the kiosk only work with the same key (see README, "Updates via USB").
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

    // Spotify: App Remote SDK (local AAR, otherwise stubs) + Auth Library (Maven Central)
    if (spotifyRemoteAar != null) {
        implementation(files(spotifyRemoteAar))
        // The App Remote SDK needs Gson at runtime (see Spotify docs).
        implementation(libs.gson)
    } else {
        implementation(project(":libs:spotify-app-remote"))
    }
    implementation(libs.spotify.auth)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
