package ch.kidsplayer.config

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Liest und validiert die Eltern-Konfiguration.
 * Ungültige Einträge werden verworfen statt die ganze Datei abzulehnen –
 * ein Tippfehler bei einem Album soll nicht die ganze App leer machen.
 */
object ConfigParser {

    const val SUPPORTED_VERSION = 1

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val spotifyUriRegex = Regex("^spotify:(album|playlist|track|artist|show|episode):[A-Za-z0-9]+$")
    private val colorRegex = Regex("^#[0-9A-Fa-f]{6}$")

    sealed interface Result {
        data class Ok(val config: ContentConfig, val skipped: Int) : Result
        data class Error(val reason: String) : Result
    }

    fun parse(text: String): Result {
        val raw = try {
            json.decodeFromString(ContentConfig.serializer(), text)
        } catch (e: SerializationException) {
            return Result.Error("Ungültiges JSON: ${e.message}")
        } catch (e: IllegalArgumentException) {
            return Result.Error("Ungültiges JSON: ${e.message}")
        }
        if (raw.version > SUPPORTED_VERSION) {
            return Result.Error("Config-Version ${raw.version} wird nicht unterstützt (max. $SUPPORTED_VERSION)")
        }
        val seen = HashSet<String>()
        val valid = raw.items.mapNotNull { normalize(it) }.filter { seen.add(it.id) }
        // Playlist-Links auf die kanonische URI bringen; ungültige zählen als übersprungen.
        val playlists = raw.playlistAlbums.mapNotNull { SpotifyLinks.playlistId(it) }
            .map { "spotify:playlist:$it" }.distinct()
        val skipped = raw.items.size - valid.size + raw.playlistAlbums.count { SpotifyLinks.playlistId(it) == null }
        return Result.Ok(raw.copy(items = valid, playlistAlbums = playlists), skipped = skipped)
    }

    fun isValidSpotifyUri(uri: String): Boolean = spotifyUriRegex.matches(uri.trim())

    private fun normalize(item: ContentItem): ContentItem? {
        val id = item.id.trim()
        val uri = item.spotifyUri.trim()
        if (id.isEmpty() || !isValidSpotifyUri(uri)) return null
        val cover = item.coverUrl?.trim()?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
        val color = item.color?.trim()?.takeIf { colorRegex.matches(it) }
        return item.copy(id = id, title = item.title.trim(), spotifyUri = uri, coverUrl = cover, color = color)
    }

    fun encode(config: ContentConfig): String = json.encodeToString(ContentConfig.serializer(), config)
}
