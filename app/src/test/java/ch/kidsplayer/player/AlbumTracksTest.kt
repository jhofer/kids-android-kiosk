package ch.kidsplayer.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumTracksTest {
    private val body = """
        { "items": [
            { "uri": "spotify:track:a", "name": "Eins", "track_number": 1 },
            { "uri": "spotify:track:b", "name": "Zwei", "track_number": 2 },
            { "uri": "spotify:track:c", "name": "Drei", "track_number": 1, "disc_number": 2 }
          ], "next": "https://api.spotify.com/v1/albums/x/tracks?offset=50", "total": 3 }
    """.trimIndent()

    @Test
    fun `parses entries and next page`() {
        val p = AlbumTracks.parsePage(body)
        assertEquals(listOf("spotify:track:a", "spotify:track:b", "spotify:track:c"), p.entries.map { it.uri })
        assertEquals("https://api.spotify.com/v1/albums/x/tracks?offset=50", p.next)
        assertNull(AlbumTracks.parsePage("""{ "items": [], "next": null }""").next)
    }

    @Test
    fun `position counts across discs and falls back to name`() {
        val e = AlbumTracks.parsePage(body).entries
        assertEquals(TrackPosition(3, 3), AlbumTracks.positionOf(e, "spotify:track:c", null))
        assertEquals(TrackPosition(2, 3), AlbumTracks.positionOf(e, "spotify:track:relinked", "zwei"))
        assertNull(AlbumTracks.positionOf(e, "spotify:track:x", "Unbekannt"))
        assertEquals("3/3", TrackPosition(3, 3).toString())
    }

    @Test
    fun `album id only for album uris`() {
        assertEquals("abc", AlbumTracks.albumId("spotify:album:abc"))
        assertNull(AlbumTracks.albumId("spotify:playlist:abc"))
        assertNull(AlbumTracks.albumId(null))
    }
}
