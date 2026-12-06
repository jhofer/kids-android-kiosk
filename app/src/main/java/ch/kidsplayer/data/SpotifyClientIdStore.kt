package ch.kidsplayer.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Client-ID der Spotify-App aus dem Developer Dashboard. Im Elternbereich einstellbar, damit ein
 * fertiges APK (GitHub-Release) mit der eigenen Spotify-App funktioniert. Ohne Eintrag gilt der
 * Wert aus dem Build (`SPOTIFY_CLIENT_ID` in local.properties).
 *
 * SharedPreferences statt DataStore: Spotify verbindet sich gleich beim Prozessstart und braucht
 * den Wert synchron.
 */
class SpotifyClientIdStore(context: Context, private val buildDefault: String) {
    private val prefs = context.getSharedPreferences("spotify_client", Context.MODE_PRIVATE)
    private val _value = MutableStateFlow(read())
    val value: StateFlow<String> = _value.asStateFlow()

    fun get(): String = _value.value

    /** Leer → wieder der Wert aus dem Build (falls vorhanden). */
    fun set(clientId: String) {
        val id = clientId.trim()
        prefs.edit(commit = true) { if (id.isEmpty()) remove(KEY) else putString(KEY, id) }
        _value.value = read()
    }

    /**
     * Der Build-Wert wird beim ersten Lesen übernommen, damit ein späteres Update auf ein APK ohne
     * eingebaute Client-ID (GitHub-Release) weiter verbindet.
     */
    private fun read(): String {
        prefs.getString(KEY, null)?.takeIf { it.isNotBlank() }?.let { return it }
        if (buildDefault.isNotBlank()) prefs.edit(commit = true) { putString(KEY, buildDefault) }
        return buildDefault
    }

    private companion object {
        const val KEY = "client_id"
    }
}
