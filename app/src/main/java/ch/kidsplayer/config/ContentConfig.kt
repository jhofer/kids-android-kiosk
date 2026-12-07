package ch.kidsplayer.config

import kotlinx.serialization.Serializable

/** Content list maintained by the parents (JSON, see docs/config.example.json). */
@Serializable
data class ContentConfig(
    val version: Int = 1,
    val items: List<ContentItem> = emptyList(),
    /**
     * Playlists (link like "https://open.spotify.com/playlist/…" or "spotify:playlist:…") whose albums
     * appear as tiles: every album with at least one song in the playlist.
     * Due to Web API rules, only for playlists of the signed-in Spotify account (or as a collaborator).
     */
    val playlistAlbums: List<String> = emptyList(),
)

@Serializable
data class ContentItem(
    val id: String,
    val title: String = "",
    val spotifyUri: String,
    val coverUrl: String? = null,
    /** Background color of the tile as "#RRGGBB" (optional). */
    val color: String? = null,
)
