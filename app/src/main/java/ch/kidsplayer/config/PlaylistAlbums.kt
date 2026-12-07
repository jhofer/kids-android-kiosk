package ch.kidsplayer.config

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Parses pages of `GET /v1/playlists/{id}/items` (Spotify Web API) and turns the songs into
 * a list of album tiles. Pure functions so they can be tested without network.
 */
object PlaylistAlbums {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class Page(val albums: List<ContentItem>, val next: String?)

    /** First page of the playlist entries (max. 50 per page). */
    fun firstPageUrl(playlistId: String): String =
        "https://api.spotify.com/v1/playlists/$playlistId/items?limit=50&additional_types=track"

    fun parsePage(body: String): Page {
        val root = json.parseToJsonElement(body).jsonObject
        val entries = root["items"] as? JsonArray ?: JsonArray(emptyList())
        val albums = entries.mapNotNull { entry ->
            val e = entry as? JsonObject ?: return@mapNotNull null
            // Since Feb. 2026 the field is called "item", previously "track" – accept both.
            val track = (e["item"] as? JsonObject) ?: (e["track"] as? JsonObject) ?: return@mapNotNull null
            if (track.str("type") != null && track.str("type") != "track") return@mapNotNull null
            val album = track["album"] as? JsonObject ?: return@mapNotNull null
            albumItem(album)
        }
        return Page(albums, root.str("next"))
    }

    private fun albumItem(album: JsonObject): ContentItem? {
        val id = album.str("id") ?: return null // local files have no album ID
        val uri = album.str("uri") ?: "spotify:album:$id"
        if (!ConfigParser.isValidSpotifyUri(uri)) return null
        val images = (album["images"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        // Images come widest first; ~300 px is enough for the tiles and saves memory.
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

    /** Merges albums from all pages: order of first occurrence, without duplicates. */
    fun merge(pages: List<List<ContentItem>>): List<ContentItem> {
        val seen = HashSet<String>()
        return pages.flatten().filter { seen.add(it.spotifyUri) }
    }

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
}
