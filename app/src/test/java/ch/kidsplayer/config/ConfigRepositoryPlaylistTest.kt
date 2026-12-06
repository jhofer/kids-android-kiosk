package ch.kidsplayer.config

import ch.kidsplayer.data.CoverCache
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class ConfigRepositoryPlaylistTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun album(id: String) = ContentItem(id = "album-$id", title = id, spotifyUri = "spotify:album:$id")

    private val bundled = """
        { "version": 1,
          "items": [ { "id": "fix", "spotifyUri": "spotify:album:Bbbbbbbbbb" } ],
          "playlistAlbums": [ "https://open.spotify.com/playlist/Pl1aaaaaaaaaaa?si=x" ] }
    """.trimIndent()

    private fun repo(source: PlaylistAlbumSource) = ConfigRepository(
        cacheFile = tmp.root.resolve("config-cache.json"),
        readBundled = { bundled },
        coverCache = CoverCache(tmp.root.resolve("covers")),
        fetcher = { throw IOException("offline") },
        albumCacheFile = tmp.root.resolve("albums.json"),
        albumSource = source,
    )

    @Test
    fun `playlist albums are appended after fixed items without duplicates`() = runTest {
        val r = repo { id ->
            assertEquals("Pl1aaaaaaaaaaa", id)
            listOf(album("Aaaaaaaaaa"), album("Bbbbbbbbbb"), album("Cccccccccc"))
        }
        r.loadLocal()
        r.refreshPlaylists()
        val s = r.state.value
        assertEquals(listOf("fix", "album-Aaaaaaaaaa", "album-Cccccccccc"), s.items.map { it.id })
        assertNull(s.lastError)
    }

    @Test
    fun `cached albums survive a failing refresh and are reported`() = runTest {
        repo { listOf(album("Aaaaaaaaaa")) }.apply { loadLocal(); refreshPlaylists() }

        // Neuer Prozess: Album-Cache von Platte, Web API schlägt fehl.
        val r = repo { throw IOException("HTTP 403") }
        r.loadLocal()
        assertEquals(listOf("fix", "album-Aaaaaaaaaa"), r.state.value.items.map { it.id })
        r.refreshPlaylists()
        assertEquals(listOf("fix", "album-Aaaaaaaaaa"), r.state.value.items.map { it.id })
        assertTrue(r.state.value.lastError!!.contains("Pl1aaaaaaaaaaa"))
    }

    @Test
    fun `failing remote config still resolves playlists of local config`() = runTest {
        val r = repo { listOf(album("Aaaaaaaaaa")) }
        r.loadLocal()
        r.refresh("https://example.com/config.json")
        assertEquals(listOf("fix", "album-Aaaaaaaaaa"), r.state.value.items.map { it.id })
        assertTrue(r.state.value.lastError!!.startsWith("Download fehlgeschlagen"))
    }
}
