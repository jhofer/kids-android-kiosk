package ch.kidsplayer.kiosk

data class KioskStatus(
    val isDeviceOwner: Boolean = false,
    val lockTaskActive: Boolean = false,
    val isDefaultLauncher: Boolean = false,
)
