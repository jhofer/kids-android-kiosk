package ch.kidsplayer.config

import android.util.Log
import ch.kidsplayer.data.CoverCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Holt Text von einer URL – als Interface, damit Tests ohne Netz auskommen. */
fun interface TextFetcher {
    @Throws(IOException::class)
    fun fetch(url: String): String
}

object HttpTextFetcher : TextFetcher {
    override fun fetch(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.useCaches = false
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Cache-Control", "no-cache")
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}

enum class ConfigSource { NONE, BUNDLED, CACHE, REMOTE }

data class ConfigState(
    val items: List<ContentItem> = emptyList(),
    val source: ConfigSource = ConfigSource.NONE,
    val loading: Boolean = false,
    /** Letzter Fehler beim Laden (nur für den Elternbereich). */
    val lastError: String? = null,
)

/**
 * Lade-Reihenfolge: Remote-URL → lokaler Cache (letzte erfolgreiche Remote-Version) → assets/default-config.json.
 * Beim Start wird sofort Cache/Asset angezeigt, die Remote-Version kommt im Hintergrund dazu.
 */
class ConfigRepository(
    private val cacheFile: File,
    private val readBundled: () -> String,
    private val coverCache: CoverCache,
    private val fetcher: TextFetcher = HttpTextFetcher,
) {
    private val _state = MutableStateFlow(ConfigState())
    val state: StateFlow<ConfigState> = _state.asStateFlow()
    private val mutex = Mutex()

    /** Lokale Quellen laden (schnell, offline). */
    suspend fun loadLocal() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val fromCache = cacheFile.takeIf { it.exists() }?.let { parseOrNull(it.readText()) }
            if (fromCache != null) {
                publish(fromCache, ConfigSource.CACHE, null)
                return@withLock
            }
            val bundled = runCatching { parseOrNull(readBundled()) }.getOrNull()
            publish(bundled ?: ContentConfig(), ConfigSource.BUNDLED, null)
        }
    }

    /** Remote laden. Bei Fehlern bleibt der bisherige Stand erhalten. Gibt true bei Erfolg zurück. */
    suspend fun refresh(url: String?): Boolean = withContext(Dispatchers.IO) {
        if (url.isNullOrBlank()) {
            if (_state.value.source == ConfigSource.NONE) loadLocal()
            return@withContext false
        }
        mutex.withLock {
            _state.value = _state.value.copy(loading = true)
            val result = try {
                ConfigParser.parse(fetcher.fetch(url.trim()))
            } catch (e: IOException) {
                ConfigParser.Result.Error("Download fehlgeschlagen: ${e.message}")
            } catch (e: IllegalArgumentException) {
                ConfigParser.Result.Error("Ungültige URL: ${e.message}")
            }
            when (result) {
                is ConfigParser.Result.Ok -> {
                    runCatching { writeCache(result.config) }
                        .onFailure { Log.w(TAG, "Cache schreiben fehlgeschlagen", it) }
                    val note = if (result.skipped > 0) "${result.skipped} ungültige Einträge übersprungen" else null
                    publish(result.config, ConfigSource.REMOTE, note)
                    true
                }
                is ConfigParser.Result.Error -> {
                    Log.w(TAG, result.reason)
                    _state.value = _state.value.copy(loading = false, lastError = result.reason)
                    false
                }
            }
        }
    }

    private suspend fun publish(config: ContentConfig, source: ConfigSource, note: String?) {
        _state.value = ConfigState(config.items, source, loading = false, lastError = note)
        // Cover im Hintergrund lokal ablegen, damit die App offline vollständig bleibt.
        // CoverCache.version löst danach die Neuzeichnung der Kacheln aus.
        coverCache.ensure(config.items.mapNotNull { it.coverUrl })
    }

    private fun writeCache(config: ContentConfig) {
        val tmp = File(cacheFile.parentFile, cacheFile.name + ".tmp")
        tmp.writeText(ConfigParser.encode(config))
        if (!tmp.renameTo(cacheFile)) {
            cacheFile.delete()
            tmp.renameTo(cacheFile)
        }
    }

    private fun parseOrNull(text: String): ContentConfig? =
        (ConfigParser.parse(text) as? ConfigParser.Result.Ok)?.config

    private companion object {
        const val TAG = "ConfigRepository"
    }
}
