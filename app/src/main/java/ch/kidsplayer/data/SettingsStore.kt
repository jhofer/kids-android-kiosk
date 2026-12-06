package ch.kidsplayer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ch.kidsplayer.player.DailyUsage
import ch.kidsplayer.player.UsageStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kidsplayer_settings")

data class Settings(
    val configUrl: String = "",
    val pinHash: String? = null,
    val maxVolumePercent: Int = 60,
    val sleepTimerMinutes: Int = 0,
    val nightLockEnabled: Boolean = false,
    /** Minuten seit Mitternacht. */
    val nightStartMinutes: Int = 19 * 60 + 30,
    val nightEndMinutes: Int = 6 * 60 + 30,
    /** Maximale Hörzeit pro Tag in Minuten (0 = kein Limit). */
    val dailyLimitMinutes: Int = 90,
    /** Fokus-Modus: Lied gewählt → Bildschirm aus; Zapping → 5 min Sperre. */
    val focusMode: Boolean = true,
    /** Fokus-Modus: so lange muss ein gewähltes Lied laufen, bis der Bildschirm ausgeht. */
    val focusChooseSec: Int = 10,
    /** Fokus-Modus: so lange darf gezappt werden, bis die Sperre greift. */
    val focusZapSec: Int = 60,
    /** Handy schütteln stoppt die Musik. */
    val shakeToStop: Boolean = true,
) {
    val hasPin: Boolean get() = !pinHash.isNullOrEmpty()
}

class SettingsStore(private val context: Context, private val defaultConfigUrl: String) : UsageStore {

    private object Keys {
        val CONFIG_URL = stringPreferencesKey("config_url")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val MAX_VOLUME = intPreferencesKey("max_volume_percent")
        val SLEEP_TIMER = intPreferencesKey("sleep_timer_minutes")
        val NIGHT_ENABLED = booleanPreferencesKey("night_enabled")
        val NIGHT_START = intPreferencesKey("night_start")
        val NIGHT_END = intPreferencesKey("night_end")
        val DAILY_LIMIT = intPreferencesKey("daily_limit_minutes")
        val FOCUS_MODE = booleanPreferencesKey("focus_mode")
        val FOCUS_CHOOSE = intPreferencesKey("focus_choose_sec")
        val FOCUS_ZAP = intPreferencesKey("focus_zap_sec")
        val SHAKE_STOP = booleanPreferencesKey("shake_to_stop")
        val USAGE_DATE = stringPreferencesKey("usage_date")
        val USAGE_MS = longPreferencesKey("usage_ms")
        val USAGE_EXTRA = longPreferencesKey("usage_extra_ms")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        val d = Settings()
        Settings(
            configUrl = p[Keys.CONFIG_URL] ?: defaultConfigUrl,
            pinHash = p[Keys.PIN_HASH],
            maxVolumePercent = p[Keys.MAX_VOLUME] ?: d.maxVolumePercent,
            sleepTimerMinutes = p[Keys.SLEEP_TIMER] ?: d.sleepTimerMinutes,
            nightLockEnabled = p[Keys.NIGHT_ENABLED] ?: d.nightLockEnabled,
            nightStartMinutes = p[Keys.NIGHT_START] ?: d.nightStartMinutes,
            nightEndMinutes = p[Keys.NIGHT_END] ?: d.nightEndMinutes,
            dailyLimitMinutes = p[Keys.DAILY_LIMIT] ?: d.dailyLimitMinutes,
            focusMode = p[Keys.FOCUS_MODE] ?: d.focusMode,
            focusChooseSec = p[Keys.FOCUS_CHOOSE] ?: d.focusChooseSec,
            focusZapSec = p[Keys.FOCUS_ZAP] ?: d.focusZapSec,
            shakeToStop = p[Keys.SHAKE_STOP] ?: d.shakeToStop,
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun setConfigUrl(url: String) = context.dataStore.edit { it[Keys.CONFIG_URL] = url.trim() }
    suspend fun setPinHash(hash: String) = context.dataStore.edit { it[Keys.PIN_HASH] = hash }
    suspend fun setMaxVolume(percent: Int) = context.dataStore.edit { it[Keys.MAX_VOLUME] = percent.coerceIn(0, 100) }
    suspend fun setSleepTimer(minutes: Int) = context.dataStore.edit { it[Keys.SLEEP_TIMER] = minutes.coerceAtLeast(0) }
    suspend fun setFocusMode(enabled: Boolean) = context.dataStore.edit { it[Keys.FOCUS_MODE] = enabled }
    suspend fun setFocusChooseSec(sec: Int) = context.dataStore.edit { it[Keys.FOCUS_CHOOSE] = sec.coerceIn(3, 600) }
    suspend fun setFocusZapSec(sec: Int) = context.dataStore.edit { it[Keys.FOCUS_ZAP] = sec.coerceIn(10, 1_800) }
    suspend fun setShakeToStop(enabled: Boolean) = context.dataStore.edit { it[Keys.SHAKE_STOP] = enabled }
    suspend fun setDailyLimit(minutes: Int) = context.dataStore.edit { it[Keys.DAILY_LIMIT] = minutes.coerceAtLeast(0) }

    override suspend fun loadUsage(): DailyUsage = context.dataStore.data.first().let { p ->
        DailyUsage(p[Keys.USAGE_DATE].orEmpty(), p[Keys.USAGE_MS] ?: 0, p[Keys.USAGE_EXTRA] ?: 0)
    }

    override suspend fun saveUsage(usage: DailyUsage) {
        context.dataStore.edit {
            it[Keys.USAGE_DATE] = usage.date
            it[Keys.USAGE_MS] = usage.usedMs
            it[Keys.USAGE_EXTRA] = usage.extraMs
        }
    }

    suspend fun setNightLock(enabled: Boolean, startMinutes: Int, endMinutes: Int) = context.dataStore.edit {
        it[Keys.NIGHT_ENABLED] = enabled
        it[Keys.NIGHT_START] = startMinutes.mod(24 * 60)
        it[Keys.NIGHT_END] = endMinutes.mod(24 * 60)
    }
}
