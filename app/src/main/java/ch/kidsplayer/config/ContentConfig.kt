package ch.kidsplayer.config

import kotlinx.serialization.Serializable

/** Von den Eltern gepflegte Inhaltsliste (JSON, siehe docs/config.example.json). */
@Serializable
data class ContentConfig(
    val version: Int = 1,
    val items: List<ContentItem> = emptyList(),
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
