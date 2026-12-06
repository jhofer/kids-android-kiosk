package ch.kidsplayer.player

import android.util.Log
import ch.kidsplayer.config.ContentItem
import ch.kidsplayer.config.PlaylistAlbumSource
import ch.kidsplayer.config.PlaylistAlbums
import ch.kidsplayer.data.SpotifyTokenStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** HTTP-Fehler der Web API (401 nach Refresh, 403, 404, 429 …). */
class WebApiException(val status: Int, message: String) : IOException(message)

/** Kein (gültiges) Login vorhanden – Eltern müssen Spotify im Elternbereich autorisieren. */
class NotAuthorizedException : IOException("Spotify nicht autorisiert")

/**
 * Minimaler Client für die Spotify Web API. Das Access-Token stammt aus dem PKCE-Login
 * ([SpotifyAuth]); abgelaufene Tokens werden mit dem Refresh-Token ohne Client-Secret erneuert.
 */
class SpotifyWebApi(
    private val tokens: SpotifyTokenStore,
    private val clientId: () -> String,
) : PlaylistAlbumSource {

    private val json = Json { ignoreUnknownKeys = true }
    private val refreshMutex = Mutex()

    override suspend fun albumsOf(playlistId: String): List<ContentItem> {
        val pages = ArrayList<List<ContentItem>>()
        var url: String? = PlaylistAlbums.firstPageUrl(playlistId)
        // Obergrenze gegen Endlosschleifen: 40 Seiten à 50 = 2000 Lieder.
        while (url != null && pages.size < 40) {
            val page = PlaylistAlbums.parsePage(get(url))
            pages += page.albums
            url = page.next
        }
        return PlaylistAlbums.merge(pages)
    }

    suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val first = request(url, accessToken(forceRefresh = false))
        if (first.first != 401) return@withContext first.unwrap()
        // Token serverseitig ungültig (z. B. widerrufen) → einmal erneuern und wiederholen.
        request(url, accessToken(forceRefresh = true)).unwrap()
    }

    private fun Pair<Int, String>.unwrap(): String {
        if (first in 200..299) return second
        throw WebApiException(first, "HTTP $first")
    }

    private fun request(url: String, token: String): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Accept", "application/json")
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            return code to (stream?.bufferedReader()?.use { it.readText() } ?: "")
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun accessToken(forceRefresh: Boolean): String = refreshMutex.withLock {
        val t = tokens.current()
        val fresh = t.accessToken != null && System.currentTimeMillis() < t.expiresAtMs - 60_000
        if (fresh && !forceRefresh) return t.accessToken!!
        val refresh = t.refreshToken ?: throw NotAuthorizedException()
        refreshWith(refresh)
    }

    private suspend fun refreshWith(refreshToken: String): String {
        val body = "grant_type=refresh_token" +
            "&refresh_token=" + URLEncoder.encode(refreshToken, "UTF-8") +
            "&client_id=" + URLEncoder.encode(clientId(), "UTF-8")
        val conn = URL(TOKEN_URL).openConnection() as HttpURLConnection
        val (code, text) = try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.outputStream.use { it.write(body.toByteArray()) }
            val c = conn.responseCode
            c to ((if (c in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: "")
        } finally {
            conn.disconnect()
        }
        if (code == 400 || code == 401) {
            // Refresh-Token ungültig/widerrufen → neu autorisieren nötig.
            Log.w(TAG, "Token-Refresh abgelehnt: $text")
            tokens.clear()
            throw NotAuthorizedException()
        }
        if (code !in 200..299) throw WebApiException(code, "Token-Refresh HTTP $code")
        val o = json.parseToJsonElement(text).jsonObject
        val access = (o["access_token"] as? JsonPrimitive)?.contentOrNull ?: throw IOException("Antwort ohne access_token")
        val expires = (o["expires_in"] as? JsonPrimitive)?.intOrNull ?: 3600
        tokens.save(access, expires, (o["refresh_token"] as? JsonPrimitive)?.contentOrNull)
        return access
    }

    private companion object {
        const val TAG = "SpotifyWebApi"
        const val TOKEN_URL = "https://accounts.spotify.com/api/token"
    }
}
