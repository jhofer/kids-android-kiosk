package ch.kidsplayer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
) {
    val hasPin: Boolean get() = !pinHash.isNullOrEmpty()
}

class SettingsStore(private val context: Context, private val defaultConfigUrl: String) {

    private object Keys {
        val CONFIG_URL = stringPreferencesKey("config_url")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val MAX_VOLUME = intPreferencesKey("max_volume_percent")
        val SLEEP_TIMER = intPreferencesKey("sleep_timer_minutes")
        val NIGHT_ENABLED = booleanPreferencesKey("night_enabled")
        val NIGHT_START = intPreferencesKey("night_start")
        val NIGHT_END = intPreferencesKey("night_end")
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
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun setConfigUrl(url: String) = context.dataStore.edit { it[Keys.CONFIG_URL] = url.trim() }
    suspend fun setPinHash(hash: String) = context.dataStore.edit { it[Keys.PIN_HASH] = hash }
    suspend fun setMaxVolume(percent: Int) = context.dataStore.edit { it[Keys.MAX_VOLUME] = percent.coerceIn(0, 100) }
    suspend fun setSleepTimer(minutes: Int) = context.dataStore.edit { it[Keys.SLEEP_TIMER] = minutes.coerceAtLeast(0) }
    suspend fun setNightLock(enabled: Boolean, startMinutes: Int, endMinutes: Int) = context.dataStore.edit {
        it[Keys.NIGHT_ENABLED] = enabled
        it[Keys.NIGHT_START] = startMinutes.mod(24 * 60)
        it[Keys.NIGHT_END] = endMinutes.mod(24 * 60)
    }
}
