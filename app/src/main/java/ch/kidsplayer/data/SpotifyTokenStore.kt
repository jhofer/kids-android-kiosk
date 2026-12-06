package ch.kidsplayer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.tokenStore: DataStore<Preferences> by preferencesDataStore(name = "spotify_tokens")

/** Zugangsdaten für die Spotify Web API (aus dem PKCE-Login der Auth Library). */
data class SpotifyTokens(
    val accessToken: String?,
    /** System.currentTimeMillis(), ab dem das Access-Token als abgelaufen gilt. */
    val expiresAtMs: Long,
    val refreshToken: String?,
)

class SpotifyTokenStore(private val context: Context) {

    private object Keys {
        val ACCESS = stringPreferencesKey("access_token")
        val EXPIRES_AT = longPreferencesKey("expires_at_ms")
        val REFRESH = stringPreferencesKey("refresh_token")
    }

    suspend fun current(): SpotifyTokens = context.tokenStore.data.first().let {
        SpotifyTokens(it[Keys.ACCESS], it[Keys.EXPIRES_AT] ?: 0L, it[Keys.REFRESH])
    }

    /** Neues Access-Token speichern; ein neues Refresh-Token nur, wenn Spotify eines mitschickt. */
    suspend fun save(accessToken: String, expiresInSec: Int, refreshToken: String?) = context.tokenStore.edit {
        it[Keys.ACCESS] = accessToken
        it[Keys.EXPIRES_AT] = System.currentTimeMillis() + expiresInSec * 1000L
        if (!refreshToken.isNullOrBlank()) it[Keys.REFRESH] = refreshToken
    }

    suspend fun clear() = context.tokenStore.edit { it.clear() }
}
