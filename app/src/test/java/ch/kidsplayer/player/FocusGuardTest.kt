package ch.kidsplayer.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusGuardTest {
    private fun playing(uri: String, pos: Long = 0, at: Long = 0) = PlaybackSnapshot(uri, true, pos, at)

    /** Simuliert Sekundentakt von [from] bis [to] (inklusive). */
    private fun FocusGuard.run(from: Long, to: Long, snap: (Long) -> PlaybackSnapshot): FocusState {
        var t = from
        var s: FocusState = state
        while (t <= to) { s = update(t, snap(t)); t += 1_000 }
        return s
    }

    @Test
    fun `same song for 10 s is chosen`() {
        val g = FocusGuard()
        g.onKidAction(0)
        assertEquals(FocusState.Free, g.run(0, 9_000) { playing("a") })
        assertEquals(FocusState.Chosen("a"), g.update(10_000, playing("a")))
    }

    @Test
    fun `next song of the album plays on without locking again`() {
        val g = FocusGuard()
        g.onKidAction(0)
        g.run(0, 10_000) { playing("a") }
        assertEquals(FocusState.Free, g.update(200_000, playing("b", 0, 200_000)))
        assertEquals(FocusState.Free, g.run(201_000, 260_000) { playing("b", 0, 200_000) })
        assertEquals(FocusState.Free, g.run(261_000, 300_000) { playing("c", 0, 261_000) })
    }

    @Test
    fun `new choice by the kid after the song locks again`() {
        val g = FocusGuard()
        g.onKidAction(0)
        g.run(0, 10_000) { playing("a") }
        g.update(200_000, playing("b", 0, 200_000))
        g.onKidAction(205_000)
        assertEquals(FocusState.Free, g.update(205_000, playing("c", 0, 205_000)))
        assertEquals(FocusState.Chosen("c"), g.run(206_000, 215_000) { playing("c", 0, 205_000) })
    }

    @Test
    fun `music that was not started by the kid is never locked`() {
        val g = FocusGuard()
        assertEquals(FocusState.Free, g.run(0, 60_000) { playing("a") })
    }

    @Test
    fun `repeat of the same song counts as song end`() {
        val g = FocusGuard()
        g.onKidAction(0)
        g.run(0, 10_000) { playing("a", 0, 0) }
        g.update(150_000, playing("a", 0, 0)) // läuft, Schätzung 150 s
        assertEquals(FocusState.Free, g.update(151_000, playing("a", 0, 151_000))) // neu gestartet
    }

    @Test
    fun `stopping or pausing for 3 s ends the song`() {
        val g = FocusGuard()
        g.onKidAction(0)
        g.run(0, 10_000) { playing("a") }
        g.update(11_000, PlaybackSnapshot("a", false))
        assertTrue(g.update(13_000, PlaybackSnapshot("a", false)) is FocusState.Chosen)
        assertEquals(FocusState.Free, g.update(14_000, PlaybackSnapshot("a", false)))
    }

    @Test
    fun `zapping for 60 s leads to a 5 minute penalty`() {
        val g = FocusGuard()
        var t = 0L
        var uri = 0
        while (t < 60_000) {
            if (t % 5_000 == 0L) { g.onKidAction(t); uri++ } // alle 5 s etwas Neues
            g.update(t, playing("t$uri"))
            t += 1_000
        }
        val s = g.update(60_000, playing("t$uri"))
        assertEquals(FocusState.Penalty(360_000), s)
        assertTrue(g.update(359_000, PlaybackSnapshot(null, false)) is FocusState.Penalty)
        assertEquals(FocusState.Free, g.update(360_000, PlaybackSnapshot(null, false)))
    }

    @Test
    fun `a few quick changes and then listening is fine`() {
        val g = FocusGuard()
        g.onKidAction(0); g.update(0, playing("a"))
        g.onKidAction(3_000); g.update(3_000, playing("b"))
        assertEquals(FocusState.Chosen("b"), g.run(4_000, 13_000) { playing("b") })
    }

    @Test
    fun `long break between taps starts a new zapping phase`() {
        val g = FocusGuard()
        g.onKidAction(0)
        g.update(0, PlaybackSnapshot(null, false))
        g.update(40_000, PlaybackSnapshot(null, false)) // 40 s nichts angetippt
        g.onKidAction(50_000)
        assertEquals(FocusState.Free, g.update(70_000, PlaybackSnapshot(null, false)))
    }

    @Test
    fun `after the song the minute only starts when the kid navigates`() {
        val g = FocusGuard()
        g.onKidAction(0)
        g.run(0, 10_000) { playing("a") }
        // Lied zu Ende, Album läuft 10 min von selbst weiter: keine Sperre, keine Zeit verbraucht.
        assertEquals(FocusState.Free, g.run(200_000, 800_000) { playing("b", 0, 200_000) })
        // Jetzt navigiert das Kind: 59 s lang alle 5 s etwas anderes → noch frei.
        var t = 800_000L
        var n = 0
        while (t < 859_000) {
            if ((t - 800_000) % 5_000 == 0L) { g.onKidAction(t); n++ }
            assertEquals(FocusState.Free, g.update(t, playing("z$n", 0, t)))
            t += 1_000
        }
        // Nach 1 min Zapping: Sperre.
        g.onKidAction(860_000)
        assertTrue(g.update(860_000, playing("z99", 0, 860_000)) is FocusState.Penalty)
    }

    @Test
    fun `choosing a song within the minute locks the screen again`() {
        val g = FocusGuard()
        g.onKidAction(0)
        g.run(0, 10_000) { playing("a") }
        g.update(200_000, playing("b", 0, 200_000))
        g.onKidAction(300_000)
        g.onKidAction(320_000)
        g.update(320_000, playing("c", 0, 320_000))
        assertEquals(FocusState.Chosen("c"), g.run(321_000, 330_000) { playing("c", 0, 320_000) })
    }

    @Test
    fun `parents can release`() {
        val g = FocusGuard()
        g.onKidAction(0)
        g.run(0, 10_000) { playing("a") }
        g.release()
        assertEquals(FocusState.Free, g.state)
    }

    @Test
    fun `progress shows how close the locks are`() {
        val g = FocusGuard()
        assertEquals(FocusProgress(), g.progress(0))
        g.onKidAction(0)
        g.run(0, 5_000) { playing("a") }
        assertEquals(FocusProgress(choose = 0.5f, zap = 5_000f / 60_000), g.progress(5_000))
        g.update(10_000, playing("a"))
        // Gesperrt: keine Balken.
        assertEquals(FocusProgress(), g.progress(10_000))
    }

    @Test
    fun `no bars for music the kid did not start and after a long break`() {
        val g = FocusGuard()
        g.run(0, 5_000) { playing("a") }
        assertEquals(FocusProgress(), g.progress(5_000))
        g.onKidAction(6_000)
        g.update(6_000, PlaybackSnapshot("a", false))
        assertEquals(null, g.progress(6_000).choose)
        assertEquals(null, g.progress(40_000).zap)
    }
}
