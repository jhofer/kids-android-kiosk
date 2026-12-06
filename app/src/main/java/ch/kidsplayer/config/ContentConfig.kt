package ch.kidsplayer.config

import kotlinx.serialization.Serializable

/** Von den Eltern gepflegte Inhaltsliste (JSON, siehe docs/config.example.json). */
@Serializable
data class ContentConfig(
    val version: Int = 1,
    val items: List<ContentItem> = emptyList(),
    /**
     * Playlists (Link wie "https://open.spotify.com/playlist/…" oder "spotify:playlist:…"), deren Alben
     * als Kacheln erscheinen: jedes Album, aus dem mindestens ein Lied in der Playlist ist.
     * Wegen der Web-API-Regeln nur für Playlists des angemeldeten Spotify-Kontos (oder als Mitbearbeiter).
     */
    val playlistAlbums: List<String> = emptyList(),
)

@Serializable
data class ContentItem(
    val id: String,
    val title: String = "",
    val spotifyUri: String,
    val coverUrl: String? = null,
    /** Hintergrundfarbe der Kachel als "#RRGGBB" (optional). */
    val color: String? = null,
)
