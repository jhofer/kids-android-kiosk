package ch.kidsplayer.config

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Wertet Seiten von `GET /v1/playlists/{id}/items` (Spotify Web API) aus und macht aus den Liedern
 * eine Liste von Album-Kacheln. Reine Funktionen, damit sie ohne Netz testbar sind.
 */
object PlaylistAlbums {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class Page(val albums: List<ContentItem>, val next: String?)

    /** Erste Seite der Playlist-Einträge (max. 50 pro Seite). */
    fun firstPageUrl(playlistId: String): String =
        "https://api.spotify.com/v1/playlists/$playlistId/items?limit=50&additional_types=track"

    fun parsePage(body: String): Page {
        val root = json.parseToJsonElement(body).jsonObject
        val entries = root["items"] as? JsonArray ?: JsonArray(emptyList())
        val albums = entries.mapNotNull { entry ->
            val e = entry as? JsonObject ?: return@mapNotNull null
            // Seit Feb. 2026 heisst das Feld "item", früher "track" – beides akzeptieren.
            val track = (e["item"] as? JsonObject) ?: (e["track"] as? JsonObject) ?: return@mapNotNull null
            if (track.str("type") != null && track.str("type") != "track") return@mapNotNull null
            val album = track["album"] as? JsonObject ?: return@mapNotNull null
            albumItem(album)
        }
        return Page(albums, root.str("next"))
    }

    private fun albumItem(album: JsonObject): ContentItem? {
        val id = album.str("id") ?: return null // lokale Dateien haben keine Album-ID
        val uri = album.str("uri") ?: "spotify:album:$id"
        if (!ConfigParser.isValidSpotifyUri(uri)) return null
        val images = (album["images"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        // Bilder kommen breiteste zuerst; ~300 px reicht für die Kacheln und spart Speicher.
        val cover = images.filter { it.str("url") != null }
            .minByOrNull { kotlin.math.abs(((it["width"] as? JsonPrimitive)?.intOrNull ?: 640) - 300) }
            ?.str("url")
        return ContentItem(
            id = "album-$id",
            title = album.str("name").orEmpty(),
            spotifyUri = uri,
            coverUrl = cover,
        )
    }

    /** Alben aus allen Seiten zusammenführen: Reihenfolge des ersten Auftretens, ohne Duplikate. */
    fun merge(pages: List<List<ContentItem>>): List<ContentItem> {
        val seen = HashSet<String>()
        return pages.flatten().filter { seen.add(it.spotifyUri) }
    }

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
}
