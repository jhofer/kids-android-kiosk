/*
 * Lokales Modul für das Spotify App Remote SDK.
 *
 * Das SDK gibt es NICHT auf Maven Central, sondern nur als AAR in den GitHub-Releases:
 *   https://github.com/spotify/android-sdk/releases  →  spotify-app-remote-release-<version>.aar
 * Die Datei einfach in DIESEN Ordner legen (libs/spotify-app-remote/). Sie wird automatisch erkannt.
 *
 * Fehlt das AAR, wird gegen kleine API-Stubs (src/stub) kompiliert, damit das Projekt trotzdem
 * baut. Die App zeigt dann dauerhaft "Musik schläft" – für echte Wiedergabe ist das AAR Pflicht.
 */
plugins {
    alias(libs.plugins.android.library)
}

val remoteAar: File? = projectDir.listFiles { f -> f.name.startsWith("spotify-app-remote") && f.name.endsWith(".aar") }
    ?.maxByOrNull { it.name }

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
    if (remoteAar == null) {
        sourceSets["main"].java.directories.add("src/stub/java")
    }
}

dependencies {
    if (remoteAar != null) {
        // Lokale AAR-Abhängigkeit in einem Library-Modul ist erlaubt, solange dieses Modul
        // nicht selbst als AAR veröffentlicht wird (wir bauen nur die App).
        api(files(remoteAar))
        // Das App Remote SDK braucht Gson zur Laufzeit (siehe Spotify-Doku).
        api(libs.gson)
    }
}

if (remoteAar == null) {
    logger.warn(
        "WARNUNG: Spotify App Remote AAR fehlt in libs/spotify-app-remote/ – es wird gegen Stubs gebaut. " +
            "Die App kann so KEINE Musik abspielen. Siehe README, Abschnitt 'Spotify SDK'.",
    )
} else {
    logger.lifecycle("Spotify App Remote SDK: ${remoteAar.name}")
}
