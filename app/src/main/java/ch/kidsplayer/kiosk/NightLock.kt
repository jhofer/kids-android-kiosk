package ch.kidsplayer.kiosk

import java.time.LocalTime

/**
 * Zeitfenster für die Nachtsperre in Minuten seit Mitternacht.
 * Fenster über Mitternacht (z. B. 19:30–06:30) werden unterstützt; Start == Ende bedeutet "aus".
 * Start ist inklusive, Ende exklusive.
 */
data class NightWindow(val startMinutes: Int, val endMinutes: Int) {
    init {
        require(startMinutes in 0 until DAY && endMinutes in 0 until DAY) { "Minuten müssen in 0..1439 liegen" }
    }

    fun isActive(minuteOfDay: Int): Boolean {
        val m = minuteOfDay.mod(DAY)
        return when {
            startMinutes == endMinutes -> false
            startMinutes < endMinutes -> m in startMinutes until endMinutes
            else -> m >= startMinutes || m < endMinutes
        }
    }

    fun isActive(time: LocalTime): Boolean = isActive(time.hour * 60 + time.minute)

    /** Minuten bis zum nächsten Wechsel (aktiv ↔ inaktiv) – für effizientes Neuprüfen. */
    fun minutesUntilChange(minuteOfDay: Int): Int {
        if (startMinutes == endMinutes) return DAY
        val m = minuteOfDay.mod(DAY)
        val target = if (isActive(m)) endMinutes else startMinutes
        return (target - m).mod(DAY).let { if (it == 0) DAY else it }
    }

    companion object {
        const val DAY = 24 * 60

        fun format(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

        /** "HH:MM" → Minuten, null bei ungültiger Eingabe. */
        fun parse(text: String): Int? {
            val m = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(text.trim()) ?: return null
            val h = m.groupValues[1].toInt()
            val min = m.groupValues[2].toInt()
            if (h !in 0..23 || min !in 0..59) return null
            return h * 60 + min
        }
    }
}
