package ch.kidsplayer.config

/** Liest Spotify-IDs aus geteilten Links ("Link kopieren") oder URIs. */
object SpotifyLinks {

    private val idRegex = Regex("^[A-Za-z0-9]{10,40}$")
    private val uriRegex = Regex("^spotify:playlist:([A-Za-z0-9]+)$")

    /**
     * Akzeptiert z. B.
     *  - https://open.spotify.com/playlist/3pizv2RqLqvEpse8ycJV8t?si=…&utm_source=copy-link
     *  - https://open.spotify.com/intl-de/playlist/3pizv2RqLqvEpse8ycJV8t
     *  - spotify:playlist:3pizv2RqLqvEpse8ycJV8t
     * Gibt die Playlist-ID zurück oder null.
     */
    fun playlistId(link: String): String? {
        val s = link.trim()
        uriRegex.matchEntire(s)?.let { return it.groupValues[1].takeIf(idRegex::matches) }
        val noScheme = s.removePrefix("https://").removePrefix("http://")
        if (!noScheme.startsWith("open.spotify.com/")) return null
        val path = noScheme.substringBefore('?').substringBefore('#').split('/').filter { it.isNotEmpty() }
        val idx = path.indexOf("playlist")
        if (idx < 0 || idx + 1 >= path.size) return null
        return path[idx + 1].takeIf(idRegex::matches)
    }
}
