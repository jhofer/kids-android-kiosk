package ch.kidsplayer.player

import android.bluetooth.BluetoothClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BluetoothKindTest {
    private val av = BluetoothClass.Device.Major.AUDIO_VIDEO

    @Test
    fun `headphones and headsets map to headphones`() {
        assertEquals(AudioDeviceKind.HEADPHONES, audioKindFor(av, BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES))
        assertEquals(AudioDeviceKind.HEADPHONES, audioKindFor(av, BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET))
    }

    @Test
    fun `speakers map to speaker`() {
        assertEquals(AudioDeviceKind.SPEAKER, audioKindFor(av, BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER))
        assertEquals(AudioDeviceKind.SPEAKER, audioKindFor(av, BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO))
    }

    @Test
    fun `non audio devices are hidden, unknown class is offered`() {
        assertNull(audioKindFor(BluetoothClass.Device.Major.PHONE, BluetoothClass.Device.PHONE_SMART))
        assertEquals(AudioDeviceKind.OTHER, audioKindFor(null, null))
        assertEquals(AudioDeviceKind.OTHER, audioKindFor(av, BluetoothClass.Device.AUDIO_VIDEO_UNCATEGORIZED))
        assertEquals(AudioDeviceKind.OTHER, audioKindFor(BluetoothClass.Device.Major.UNCATEGORIZED, 0x1F00, hasAudioSink = true))
    }
}
