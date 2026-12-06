package ch.kidsplayer.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VolumeLimitTest {

    @Test
    fun `allowed index is percentage of max, rounded down`() {
        assertEquals(15, VolumeLimit.allowedMaxIndex(15, 100))
        assertEquals(9, VolumeLimit.allowedMaxIndex(15, 60))   // 9.0
        assertEquals(7, VolumeLimit.allowedMaxIndex(15, 50))   // 7.5 → 7
        assertEquals(12, VolumeLimit.allowedMaxIndex(25, 50))  // 12.5 → 12
    }

    @Test
    fun `small percentage still allows level one, zero means mute`() {
        assertEquals(1, VolumeLimit.allowedMaxIndex(15, 5))
        assertEquals(0, VolumeLimit.allowedMaxIndex(15, 0))
    }

    @Test
    fun `out of range input is clamped`() {
        assertEquals(15, VolumeLimit.allowedMaxIndex(15, 150))
        assertEquals(0, VolumeLimit.allowedMaxIndex(15, -10))
        assertEquals(0, VolumeLimit.allowedMaxIndex(0, 50))
    }

    @Test
    fun `clamp only when too loud`() {
        assertEquals(9, VolumeLimit.clampOrNull(current = 15, maxIndex = 15, percent = 60))
        assertEquals(9, VolumeLimit.clampOrNull(current = 10, maxIndex = 15, percent = 60))
        assertNull(VolumeLimit.clampOrNull(current = 9, maxIndex = 15, percent = 60))
        assertNull(VolumeLimit.clampOrNull(current = 0, maxIndex = 15, percent = 60))
        assertNull(VolumeLimit.clampOrNull(current = 15, maxIndex = 15, percent = 100))
    }
}
