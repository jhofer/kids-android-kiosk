package ch.kidsplayer.player

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** Position eines Titels im Album, z. B. 3 von 22. */
data class TrackPosition(val number: Int, val total: Int) {
    override fun toString() = "$number/$total"
}

/** Titelliste eines Albums (Web API) – reine Funktionen, ohne Netz testbar. */
object AlbumTracks {
    data class Entry(val uri: String, val name: String)
    data class Page(val entries: List<Entry>, val next: String?)

    private val json = Json { ignoreUnknownKeys = true }

    fun albumId(uri: String?): String? =
        uri?.removePrefix("spotify:album:")?.takeIf { uri.startsWith("spotify:album:") && it.isNotBlank() }

    fun firstPageUrl(albumId: String) = "https://api.spotify.com/v1/albums/$albumId/tracks?limit=50"

    fun parsePage(body: String): Page {
        val o = json.parseToJsonElement(body).jsonObject
        val entries = o["items"]?.jsonArray.orEmpty().mapNotNull { el ->
            val t = el as? JsonObject ?: return@mapNotNull null
            val uri = (t["uri"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            Entry(uri, (t["name"] as? JsonPrimitive)?.contentOrNull.orEmpty())
        }
        return Page(entries, (o["next"] as? JsonPrimitive)?.contentOrNull)
    }

    /**
     * Sucht den Titel per URI; fällt auf den Namen zurück (Spotify ersetzt Titel je nach Land
     * manchmal durch eine andere Version mit anderer URI).
     */
    fun positionOf(entries: List<Entry>, trackUri: String?, trackName: String?): TrackPosition? {
        if (entries.isEmpty()) return null
        var i = entries.indexOfFirst { it.uri == trackUri }
        if (i < 0 && !trackName.isNullOrBlank()) i = entries.indexOfFirst { it.name.equals(trackName, ignoreCase = true) }
        return if (i < 0) null else TrackPosition(i + 1, entries.size)
    }
}

/** Lädt Titellisten über die Web API und merkt sie sich (pro App-Lauf). */
class AlbumTrackIndex(private val api: SpotifyWebApi) {
    private val cache = HashMap<String, List<AlbumTracks.Entry>>()

    suspend fun position(albumUri: String?, trackUri: String?, trackName: String?): TrackPosition? {
        val id = AlbumTracks.albumId(albumUri) ?: return null
        val entries = cache[id] ?: load(id).also { cache[id] = it }
        return AlbumTracks.positionOf(entries, trackUri, trackName)
    }

    private suspend fun load(id: String): List<AlbumTracks.Entry> {
        val all = ArrayList<AlbumTracks.Entry>()
        var url: String? = AlbumTracks.firstPageUrl(id)
        var pages = 0
        while (url != null && pages++ < 20) {
            val page = AlbumTracks.parsePage(api.get(url))
            all += page.entries
            url = page.next
        }
        return all
    }
}
