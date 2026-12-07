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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Fetches text from a URL – an interface so tests work without network. */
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

/** Provides the albums of a playlist (Web API) – an interface so tests work without network. */
fun interface PlaylistAlbumSource {
    /** Throws [IOException] (e.g. on missing authorization or HTTP errors). */
    @Throws(IOException::class)
    suspend fun albumsOf(playlistId: String): List<ContentItem>
}

/** Turns errors while loading a playlist into a text for the parent area. */
fun interface PlaylistErrorText {
    fun describe(playlistId: String, error: Throwable): String
}

@Serializable
private data class AlbumCacheFile(val playlists: Map<String, List<ContentItem>> = emptyMap())

enum class ConfigSource { NONE, BUNDLED, CACHE, REMOTE }

data class ConfigState(
    val items: List<ContentItem> = emptyList(),
    val source: ConfigSource = ConfigSource.NONE,
    val loading: Boolean = false,
    /** Last loading error (only for the parent area). */
    val lastError: String? = null,
)

/**
 * Load order: remote URL → local cache (last successful remote version) → assets/default-config.json.
 * On startup the cache/asset is shown immediately; the remote version follows in the background.
 */
class ConfigRepository(
    private val cacheFile: File,
    private val readBundled: () -> String,
    private val coverCache: CoverCache,
    private val fetcher: TextFetcher = HttpTextFetcher,
    /** File for the last successfully loaded playlist albums (still usable offline). */
    private val albumCacheFile: File? = null,
    private val albumSource: PlaylistAlbumSource? = null,
    private val errorText: PlaylistErrorText = PlaylistErrorText { id, e -> "Playlist $id: ${e.message}" },
) {
    private val _state = MutableStateFlow(ConfigState())
    val state: StateFlow<ConfigState> = _state.asStateFlow()
    private val mutex = Mutex()
    private val albumJson = Json { ignoreUnknownKeys = true }

    /** Last displayed config (without playlist albums), for [refreshPlaylists]. */
    private var current: ContentConfig? = null
    private var currentSource = ConfigSource.NONE
    private var albumCache: Map<String, List<ContentItem>>? = null

    /** Loads local sources (fast, offline). */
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

    /** Loads from remote. On errors the previous state is kept. Returns true on success. */
    suspend fun refresh(url: String?): Boolean = withContext(Dispatchers.IO) {
        if (url.isNullOrBlank()) {
            if (_state.value.source == ConfigSource.NONE) loadLocal()
            refreshPlaylists()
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
                        .onFailure { Log.w(TAG, "Writing cache failed", it) }
                    val note = if (result.skipped > 0) "${result.skipped} ungültige Einträge übersprungen" else null
                    publish(result.config, ConfigSource.REMOTE, note)
                    resolvePlaylistsLocked(note)
                    true
                }
                is ConfigParser.Result.Error -> {
                    Log.w(TAG, result.reason)
                    _state.value = _state.value.copy(loading = false, lastError = result.reason)
                    // Still update the playlists of the previous (local) config.
                    resolvePlaylistsLocked(result.reason)
                    false
                }
            }
        }
    }

    /**
     * Reloads the albums of the playlists in the current config via the Web API
     * (e.g. after Spotify authorization). Does nothing without playlists.
     */
    suspend fun refreshPlaylists() = withContext(Dispatchers.IO) {
        mutex.withLock { resolvePlaylistsLocked(note = null) }
    }

    private suspend fun publish(config: ContentConfig, source: ConfigSource, note: String?) {
        current = config
        currentSource = source
        val items = withAlbums(config, loadAlbumCache())
        _state.value = ConfigState(items, source, loading = false, lastError = note)
        // Store covers locally in the background so the app stays complete offline.
        // CoverCache.version then triggers a redraw of the tiles.
        coverCache.ensure(items.mapNotNull { it.coverUrl })
    }

    /** Fixed tiles first, then the playlist albums (without duplicates). */
    private fun withAlbums(config: ContentConfig, albums: Map<String, List<ContentItem>>): List<ContentItem> {
        val seen = config.items.mapTo(HashSet()) { it.spotifyUri }
        val ids = config.items.mapTo(HashSet()) { it.id }
        val fromPlaylists = config.playlistAlbums.flatMap { albums[it].orEmpty() }
            .filter { seen.add(it.spotifyUri) && ids.add(it.id) }
        return config.items + fromPlaylists
    }

    private suspend fun resolvePlaylistsLocked(note: String?) {
        val config = current ?: return
        val source = albumSource ?: return
        if (config.playlistAlbums.isEmpty()) return
        _state.value = _state.value.copy(loading = true)
        val cache = loadAlbumCache().toMutableMap()
        val errors = ArrayList<String>()
        for (uri in config.playlistAlbums) {
            val id = uri.removePrefix("spotify:playlist:")
            try {
                cache[uri] = source.albumsOf(id)
            } catch (e: IOException) {
                Log.w(TAG, "Playlist $id not loaded", e)
                errors += errorText.describe(id, e) // previous albums (cache) are kept
            }
        }
        // Keep only playlists that are still in the config.
        val kept = cache.filterKeys { it in config.playlistAlbums }
        albumCache = kept
        runCatching { writeAlbumCache(kept) }.onFailure { Log.w(TAG, "Writing album cache failed", it) }
        val items = withAlbums(config, kept)
        val message = (listOfNotNull(note) + errors).joinToString("\n").ifEmpty { null }
        _state.value = ConfigState(items, currentSource, loading = false, lastError = message)
        coverCache.ensure(items.mapNotNull { it.coverUrl })
    }

    private fun loadAlbumCache(): Map<String, List<ContentItem>> {
        albumCache?.let { return it }
        val file = albumCacheFile
        val loaded = if (file != null && file.exists()) {
            runCatching { albumJson.decodeFromString(AlbumCacheFile.serializer(), file.readText()).playlists }
                .getOrElse { Log.w(TAG, "Album cache unreadable", it); emptyMap() }
        } else {
            emptyMap()
        }
        albumCache = loaded
        return loaded
    }

    private fun writeAlbumCache(albums: Map<String, List<ContentItem>>) {
        val file = albumCacheFile ?: return
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(albumJson.encodeToString(AlbumCacheFile.serializer(), AlbumCacheFile(albums)))
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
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
