package ch.kidsplayer.kiosk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class NightWindowTest {

    private fun m(h: Int, min: Int = 0) = h * 60 + min

    @Test
    fun `window over midnight`() {
        val w = NightWindow(m(19, 30), m(6, 30))
        assertFalse(w.isActive(m(19, 29)))
        assertTrue(w.isActive(m(19, 30)))   // start inclusive
        assertTrue(w.isActive(m(23, 59)))
        assertTrue(w.isActive(m(0, 0)))
        assertTrue(w.isActive(m(6, 29)))
        assertFalse(w.isActive(m(6, 30)))   // end exclusive
        assertFalse(w.isActive(m(12)))
    }

    @Test
    fun `window within same day`() {
        val w = NightWindow(m(13), m(15))   // afternoon nap
        assertFalse(w.isActive(m(12, 59)))
        assertTrue(w.isActive(m(13)))
        assertTrue(w.isActive(m(14, 59)))
        assertFalse(w.isActive(m(15)))
        assertFalse(w.isActive(m(2)))
    }

    @Test
    fun `equal start and end means disabled`() {
        val w = NightWindow(m(20), m(20))
        assertFalse(w.isActive(m(20)))
        assertFalse(w.isActive(m(3)))
    }

    @Test
    fun `window starting at midnight`() {
        val w = NightWindow(0, m(7))
        assertTrue(w.isActive(0))
        assertFalse(w.isActive(m(23, 59)))
    }

    @Test
    fun `LocalTime overload`() {
        val w = NightWindow(m(19, 30), m(6, 30))
        assertTrue(w.isActive(LocalTime.of(21, 15, 42)))
        assertFalse(w.isActive(LocalTime.of(10, 0)))
    }

    @Test
    fun `minutes until change`() {
        val w = NightWindow(m(19, 30), m(6, 30))
        assertEquals(30, w.minutesUntilChange(m(19)))       // until start
        assertEquals(m(11), w.minutesUntilChange(m(19, 30))) // until end (06:30)
        assertEquals(m(6, 30), w.minutesUntilChange(0))
        assertEquals(NightWindow.DAY, NightWindow(5, 5).minutesUntilChange(100))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid minutes rejected`() {
        NightWindow(0, 24 * 60)
    }

    @Test
    fun `parse and format`() {
        assertEquals(m(19, 30), NightWindow.parse("19:30"))
        assertEquals(m(6, 5), NightWindow.parse(" 6:05 "))
        assertNull(NightWindow.parse("24:00"))
        assertNull(NightWindow.parse("12:60"))
        assertNull(NightWindow.parse("1930"))
        assertEquals("06:05", NightWindow.format(m(6, 5)))
    }
}
