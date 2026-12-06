package ch.kidsplayer.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigParserTest {

    private fun ok(json: String) = ConfigParser.parse(json) as ConfigParser.Result.Ok

    @Test
    fun `parses valid config`() {
        val r = ok(
            """
            { "version": 1, "items": [
              { "id": "a", "title": "Tiere", "spotifyUri": "spotify:album:4aawyAB9vmqN3uQ7FjRGTy",
                "coverUrl": "https://example.com/a.jpg", "color": "#FFAA00" },
              { "id": "b", "title": "Schlaf", "spotifyUri": "spotify:playlist:37i9dQZF1DX0Yxoavh5qJV" },
              { "id": "c", "title": "Song", "spotifyUri": "spotify:track:11dFghVXANMlKmJXsNCbNl" }
            ] }
            """.trimIndent(),
        )
        assertEquals(1, r.config.version)
        assertEquals(listOf("a", "b", "c"), r.config.items.map { it.id })
        assertEquals("#FFAA00", r.config.items[0].color)
        assertEquals("https://example.com/a.jpg", r.config.items[0].coverUrl)
        assertNull(r.config.items[1].coverUrl)
        assertEquals(0, r.skipped)
    }

    @Test
    fun `ignores unknown keys and missing optional fields`() {
        val r = ok("""{ "version": 1, "extra": true, "items": [ { "id": "x", "spotifyUri": "spotify:album:abc123", "foo": 1 } ] }""")
        assertEquals(1, r.config.items.size)
        assertEquals("", r.config.items[0].title)
    }

    @Test
    fun `skips invalid items but keeps valid ones`() {
        val r = ok(
            """
            { "version": 1, "items": [
              { "id": "ok", "spotifyUri": "spotify:album:abc" },
              { "id": "bad-uri", "spotifyUri": "https://open.spotify.com/album/abc" },
              { "id": "", "spotifyUri": "spotify:album:abc" },
              { "id": "ok", "spotifyUri": "spotify:album:duplicate" }
            ] }
            """.trimIndent(),
        )
        assertEquals(listOf("ok"), r.config.items.map { it.id })
        assertEquals(3, r.skipped)
    }

    @Test
    fun `invalid color and cover are dropped, item kept`() {
        val r = ok("""{ "items": [ { "id": "a", "spotifyUri": "spotify:track:abc", "color": "red", "coverUrl": "ftp://x" } ] }""")
        assertNull(r.config.items[0].color)
        assertNull(r.config.items[0].coverUrl)
    }

    @Test
    fun `trims whitespace`() {
        val r = ok("""{ "items": [ { "id": " a ", "title": " T ", "spotifyUri": " spotify:album:abc " } ] }""")
        assertEquals("a", r.config.items[0].id)
        assertEquals("T", r.config.items[0].title)
        assertEquals("spotify:album:abc", r.config.items[0].spotifyUri)
    }

    @Test
    fun `rejects broken json`() {
        assertTrue(ConfigParser.parse("{ not json") is ConfigParser.Result.Error)
        assertTrue(ConfigParser.parse("""{ "items": [ { "title": "no id" } ] }""") is ConfigParser.Result.Error)
    }

    @Test
    fun `rejects newer schema version`() {
        assertTrue(ConfigParser.parse("""{ "version": 99, "items": [] }""") is ConfigParser.Result.Error)
    }

    @Test
    fun `empty config is ok`() {
        assertTrue(ok("""{ "version": 1, "items": [] }""").config.items.isEmpty())
        assertTrue(ok("{}").config.items.isEmpty())
    }

    @Test
    fun `roundtrip encode and parse`() {
        val cfg = ContentConfig(1, listOf(ContentItem("a", "A", "spotify:album:abc", "https://x/y.png", "#112233")))
        assertEquals(cfg, ok(ConfigParser.encode(cfg)).config)
    }

    @Test
    fun `spotify uri validation`() {
        assertTrue(ConfigParser.isValidSpotifyUri("spotify:playlist:37i9dQZF1DX0Yxoavh5qJV"))
        assertFalse(ConfigParser.isValidSpotifyUri("spotify:user:foo:playlist:bar"))
        assertFalse(ConfigParser.isValidSpotifyUri("spotify:album:"))
    }

    @Test
    fun `bundled default and docs example parse`() {
        for (path in listOf("src/main/assets/default-config.json", "../docs/config.example.json")) {
            val r = ok(java.io.File(path).readText())
            assertTrue(path, r.config.items.isNotEmpty() || r.config.playlistAlbums.isNotEmpty())
            assertEquals(path, 0, r.skipped)
        }
    }
}
