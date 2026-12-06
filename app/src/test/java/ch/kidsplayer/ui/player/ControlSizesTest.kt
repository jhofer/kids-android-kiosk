package ch.kidsplayer.ui.player

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlSizesTest {
    @Test
    fun `wide screens get ideal sizes`() {
        assertEquals(100.dp to 140.dp, controlSizes(400.dp))
    }

    @Test
    fun `narrow phone fits without clipping and keeps minimum`() {
        val (side, center) = controlSizes(312.dp)
        assertTrue(side * 2 + center + 16.dp <= 312.dp)
        assertTrue(side >= 96.dp && center >= 96.dp)
    }
}
