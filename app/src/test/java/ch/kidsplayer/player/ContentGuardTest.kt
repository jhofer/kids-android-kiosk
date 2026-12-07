package ch.kidsplayer.player

import ch.kidsplayer.player.ContentGuard.Action
import org.junit.Assert.assertEquals
import org.junit.Test

class ContentGuardTest {
    private val album = "spotify:album:AAA"
    private val other = "spotify:album:ZZZ"
    private val playlist = "spotify:playlist:PPP"

    @Test
    fun `tracks of the chosen album are fine`() {
        val g = ContentGuard()
        g.onPlay(album, 0)
        assertEquals(Action.NONE, g.onState(10_000, album, album, false))
    }

    @Test
    fun `foreign track after the album means the album is finished`() {
        val g = ContentGuard()
        g.onPlay(album, 0)
        assertEquals(Action.FINISHED, g.onState(600_000, other, "spotify:station:x", false))
    }

    @Test
    fun `old events right after a new choice are ignored`() {
        val g = ContentGuard()
        g.onPlay(album, 0)
        g.onPlay(other, 100_000)
        assertEquals(Action.NONE, g.onState(100_500, album, album, false))
        assertEquals(Action.NONE, g.onState(105_000, other, other, false))
    }

    @Test
    fun `only one action per foreign track`() {
        val g = ContentGuard()
        g.onPlay(album, 0)
        assertEquals(Action.FINISHED, g.onState(600_000, other, null, false))
        assertEquals(Action.NONE, g.onState(600_500, other, null, false))
    }

    @Test
    fun `playlists are checked by the player context`() {
        val g = ContentGuard()
        g.onPlay(playlist, 0)
        assertEquals(Action.NONE, g.onState(10_000, other, "spotify:user:spotify:playlist:PPP", false))
        assertEquals(Action.FINISHED, g.onState(300_000, other, "spotify:station:xyz", false))
    }

    @Test
    fun `playlist autoplay keeps the same uri but is detected by its type`() {
        val g = ContentGuard()
        g.onPlay(playlist, 0)
        assertEquals(Action.NONE, g.onState(10_000, other, playlist, false, autoplay = false))
        assertEquals(Action.FINISHED, g.onState(300_000, other, playlist, false, autoplay = true))
    }

    @Test
    fun `paused states are ignored`() {
        val g = ContentGuard()
        g.onPlay(album, 0)
        assertEquals(Action.NONE, g.onState(300_000, other, null, true))
    }

    @Test
    fun `short pause does not release the guard`() {
        val g = ContentGuard()
        g.onPlay(album, 0)
        g.onState(10_000, album, album, true)
        assertEquals(Action.FINISHED, g.onState(15_000, other, "spotify:station:x", false))
        assertEquals(false, g.released)
    }

    @Test
    fun `music started elsewhere after a long pause is left alone`() {
        val g = ContentGuard()
        g.onPlay(album, 0)
        g.onState(10_000, album, album, true)
        assertEquals(Action.NONE, g.onState(10_000 + 60_000, other, "spotify:playlist:PARENT", false))
        assertEquals(true, g.released)
        assertEquals(Action.NONE, g.onState(200_000, "spotify:album:Q", "spotify:album:Q", false))
    }

    @Test
    fun `resume from the app takes over again`() {
        val g = ContentGuard()
        g.onPlay(album, 0)
        g.onState(10_000, album, album, true)
        g.onResume(300_000)
        assertEquals(Action.NONE, g.onState(305_000, album, album, false))
        assertEquals(false, g.released)
        assertEquals(Action.FINISHED, g.onState(900_000, other, "spotify:station:x", false))
    }

    @Test
    fun `a new tile takes over again`() {
        val g = ContentGuard()
        g.onPlay(album, 0)
        g.onState(10_000, album, album, true)
        g.onState(100_000, other, null, false)
        assertEquals(true, g.released)
        g.onPlay(playlist, 200_000)
        assertEquals(false, g.released)
    }

    @Test
    fun `next tile follows, after the last tile the first`() {
        val list = listOf("a", "b", "c")
        assertEquals("b", ContentGuard.nextInList(list, "a"))
        assertEquals("a", ContentGuard.nextInList(list, "c"))
        assertEquals("x", ContentGuard.nextInList(list, "x"))
        assertEquals("a", ContentGuard.nextInList(listOf("a"), "a"))
    }
}
