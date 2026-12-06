package ch.kidsplayer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    // Wenige Iterationen, damit die Tests schnell sind – die Logik ist identisch.
    private fun hash(pin: String) = PinHasher.hash(pin, iterations = 1_000)

    @Test
    fun `correct pin verifies`() {
        assertTrue(PinHasher.verify("1234", hash("1234")))
        assertTrue(PinHasher.verify("98765432", hash("98765432")))
    }

    @Test
    fun `wrong pin fails`() {
        val h = hash("1234")
        assertFalse(PinHasher.verify("1235", h))
        assertFalse(PinHasher.verify("12345", h))
        assertFalse(PinHasher.verify("", h))
    }

    @Test
    fun `hash never contains the pin and is salted`() {
        val a = hash("4711")
        val b = hash("4711")
        assertFalse(a.contains("4711"))
        assertNotEquals("gleiche PIN muss verschiedene Hashes ergeben (Salt)", a, b)
        assertTrue(PinHasher.verify("4711", a))
        assertTrue(PinHasher.verify("4711", b))
    }

    @Test
    fun `hash format`() {
        val parts = hash("0000").split("$")
        assertEquals(4, parts.size)
        assertEquals("pbkdf2-sha256", parts[0])
        assertEquals("1000", parts[1])
    }

    @Test
    fun `default iterations are strong`() {
        val parts = PinHasher.hash("1234").split("$")
        assertTrue(parts[1].toInt() >= 100_000)
    }

    @Test
    fun `pin validation`() {
        assertTrue(PinHasher.isValidPin("0000"))
        assertTrue(PinHasher.isValidPin("12345678"))
        assertFalse(PinHasher.isValidPin("123"))
        assertFalse(PinHasher.isValidPin("123456789"))
        assertFalse(PinHasher.isValidPin("12a4"))
        assertFalse(PinHasher.isValidPin("12 4"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `hashing invalid pin throws`() {
        PinHasher.hash("12")
    }

    @Test
    fun `corrupt or missing stored hash never verifies`() {
        assertFalse(PinHasher.verify("1234", null))
        assertFalse(PinHasher.verify("1234", ""))
        assertFalse(PinHasher.verify("1234", "1234"))
        assertFalse(PinHasher.verify("1234", "pbkdf2-sha256\$abc\$xx\$yy"))
        assertFalse(PinHasher.verify("1234", "md5\$1000\$AAAA\$BBBB"))
        assertFalse(PinHasher.verify("1234", "pbkdf2-sha256\$1000\$!!!\$???"))
    }

    @Test
    fun `attempt limiter locks after five failures with growing duration`() {
        var now = 0L
        val limiter = PinAttemptLimiter(clock = { now })
        repeat(4) { limiter.onFailure() }
        assertFalse(limiter.isLocked())
        limiter.onFailure()
        assertTrue(limiter.isLocked())
        assertEquals(30_000, limiter.remainingLockMs())
        now += 30_000
        assertFalse(limiter.isLocked())
        limiter.onFailure()
        assertEquals(60_000, limiter.remainingLockMs())
        now += 60_000
        repeat(10) { limiter.onFailure() }
        assertEquals(15 * 60_000L, limiter.remainingLockMs())
    }

    @Test
    fun `attempt limiter resets on success`() {
        var now = 0L
        val limiter = PinAttemptLimiter(clock = { now })
        repeat(5) { limiter.onFailure() }
        assertTrue(limiter.isLocked())
        limiter.onSuccess()
        assertFalse(limiter.isLocked())
        repeat(4) { limiter.onFailure() }
        assertFalse(limiter.isLocked())
    }
}
