package ch.kidsplayer.player

/** Time listened today. [date] = ISO date (yyyy-MM-dd); on a new day counting starts at 0. */
data class DailyUsage(val date: String = "", val usedMs: Long = 0, val extraMs: Long = 0) {
    fun forDay(today: String): DailyUsage = if (date == today) this else DailyUsage(today)

    fun plus(today: String, deltaMs: Long): DailyUsage =
        forDay(today).let { it.copy(usedMs = it.usedMs + deltaMs.coerceAtLeast(0)) }

    /** Parents grant extra time for today (expires at midnight). */
    fun withExtra(today: String, minutes: Int): DailyUsage =
        forDay(today).let { it.copy(extraMs = it.extraMs + minutes * 60_000L) }

    fun usedMinutes(today: String): Int = (forDay(today).usedMs / 60_000).toInt()

    /** [limitMinutes] = 0 means: no limit. */
    fun limitReached(today: String, limitMinutes: Int): Boolean =
        limitMinutes > 0 && forDay(today).let { it.usedMs >= limitMinutes * 60_000L + it.extraMs }

    /** Fraction of today's limit (incl. extra time) already listened; `null` = no limit. */
    fun limitFraction(today: String, limitMinutes: Int): Float? {
        if (limitMinutes <= 0) return null
        val d = forDay(today)
        return (d.usedMs.toFloat() / (limitMinutes * 60_000L + d.extraMs)).coerceIn(0f, 1f)
    }

    fun extraMinutes(today: String): Int = (forDay(today).extraMs / 60_000).toInt()
}

/** Stores the daily usage (survives app and device restarts). */
interface UsageStore {
    suspend fun loadUsage(): DailyUsage
    suspend fun saveUsage(usage: DailyUsage)
}
