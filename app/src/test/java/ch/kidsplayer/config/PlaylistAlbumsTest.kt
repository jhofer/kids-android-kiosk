package ch.kidsplayer.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistAlbumsTest {

    @Test
    fun `extracts playlist id from shared links and uris`() {
        val id = "3pizv2RqLqvEpse8ycJV8t"
        listOf(
            "https://open.spotify.com/playlist/3pizv2RqLqvEpse8ycJV8t?si=PDnEHZ3VQzizeZ-xxgL9kQ&utm_source=copy-link&pi=ZVxlk-eJRNKbw&sci=spotify%3Acard-config%3A78Lfz4VkloIiA7m2t6tE7l",
            "https://open.spotify.com/intl-de/playlist/3pizv2RqLqvEpse8ycJV8t",
            "http://open.spotify.com/playlist/3pizv2RqLqvEpse8ycJV8t/",
            "  spotify:playlist:3pizv2RqLqvEpse8ycJV8t ",
        ).forEach { assertEquals(it, id, SpotifyLinks.playlistId(it)) }
    }

    @Test
    fun `rejects non-playlist links`() {
        listOf(
            "https://open.spotify.com/album/3pizv2RqLqvEpse8ycJV8t",
            "https://example.com/playlist/3pizv2RqLqvEpse8ycJV8t",
            "spotify:album:3pizv2RqLqvEpse8ycJV8t",
            "https://open.spotify.com/playlist/",
            "",
        ).forEach { assertNull(it, SpotifyLinks.playlistId(it)) }
    }

    @Test
    fun `config parser normalizes playlist links and counts invalid ones`() {
        val r = ConfigParser.parse(
            """
            { "version": 1, "items": [],
              "playlistAlbums": [
                "https://open.spotify.com/playlist/3pizv2RqLqvEpse8ycJV8t?si=abc",
                "spotify:playlist:3pizv2RqLqvEpse8ycJV8t",
                "kaputt"
              ] }
            """.trimIndent(),
        ) as ConfigParser.Result.Ok
        assertEquals(listOf("spotify:playlist:3pizv2RqLqvEpse8ycJV8t"), r.config.playlistAlbums)
        assertEquals(1, r.skipped)
    }

    private fun entry(field: String, albumId: String?, name: String, type: String = "track") = """
        { "$field": { "type": "$type", "name": "Lied",
          "album": { "id": ${albumId?.let { "\"$it\"" } ?: "null"}, "name": "$name",
                     ${albumId?.let { "\"uri\": \"spotify:album:$it\"," } ?: ""}
                     "images": [
                       { "url": "https://i.scdn.co/640-$name", "width": 640, "height": 640 },
                       { "url": "https://i.scdn.co/300-$name", "width": 300, "height": 300 },
                       { "url": "https://i.scdn.co/64-$name", "width": 64, "height": 64 } ] } } }
    """.trimIndent()

    @Test
    fun `parses page with new item field and old track field`() {
        val body = """
            { "items": [
                ${entry("item", "AlbumAAAAAAAAAAAAAAAAA", "A")},
                ${entry("track", "AlbumBBBBBBBBBBBBBBBBB", "B")},
                ${entry("item", null, "Lokal")},
                ${entry("item", "EpisodeAAAAAAAAAAAAAAA", "Podcast", type = "episode")},
                { "item": null }
              ],
              "next": "https://api.spotify.com/v1/playlists/x/items?offset=50&limit=50" }
        """.trimIndent()
        val page = PlaylistAlbums.parsePage(body)
        assertEquals(listOf("spotify:album:AlbumAAAAAAAAAAAAAAAAA", "spotify:album:AlbumBBBBBBBBBBBBBBBBB"), page.albums.map { it.spotifyUri })
        assertEquals("A", page.albums[0].title)
        assertEquals("album-AlbumAAAAAAAAAAAAAAAAA", page.albums[0].id)
        assertEquals("https://i.scdn.co/300-A", page.albums[0].coverUrl)
        assertEquals("https://api.spotify.com/v1/playlists/x/items?offset=50&limit=50", page.next)
    }

    @Test
    fun `last page has no next`() {
        assertNull(PlaylistAlbums.parsePage("""{ "items": [], "next": null }""").next)
    }

    @Test
    fun `merge keeps first occurrence order and removes duplicates`() {
        fun a(id: String) = ContentItem(id = "album-$id", title = id, spotifyUri = "spotify:album:$id")
        val merged = PlaylistAlbums.merge(listOf(listOf(a("x"), a("y"), a("x")), listOf(a("z"), a("y"))))
        assertEquals(listOf("x", "y", "z"), merged.map { it.title })
    }
}
