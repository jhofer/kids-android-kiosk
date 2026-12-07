package ch.kidsplayer.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Client ID of the Spotify app from the Developer Dashboard. Configurable in the parent area so that
 * a prebuilt APK (GitHub release) works with your own Spotify app. Without an entry, the value from
 * the build applies (`SPOTIFY_CLIENT_ID` in local.properties).
 *
 * SharedPreferences instead of DataStore: Spotify connects right at process start and needs
 * the value synchronously.
 */
class SpotifyClientIdStore(context: Context, private val buildDefault: String) {
    private val prefs = context.getSharedPreferences("spotify_client", Context.MODE_PRIVATE)
    private val _value = MutableStateFlow(read())
    val value: StateFlow<String> = _value.asStateFlow()

    fun get(): String = _value.value

    /** Empty → back to the value from the build (if any). */
    fun set(clientId: String) {
        val id = clientId.trim()
        prefs.edit(commit = true) { if (id.isEmpty()) remove(KEY) else putString(KEY, id) }
        _value.value = read()
    }

    /**
     * The build value is persisted on first read so that a later update to an APK without a
     * built-in client ID (GitHub release) still connects.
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
