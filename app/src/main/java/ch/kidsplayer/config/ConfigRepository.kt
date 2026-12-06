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

/** Liefert die Alben einer Playlist (Web API) – als Interface, damit Tests ohne Netz auskommen. */
fun interface PlaylistAlbumSource {
    /** Wirft [IOException] (u. a. bei fehlender Autorisierung oder HTTP-Fehlern). */
    @Throws(IOException::class)
    suspend fun albumsOf(playlistId: String): List<ContentItem>
}

/** Übersetzt Fehler beim Laden einer Playlist in einen Text für den Elternbereich. */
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
    /** Datei für die zuletzt erfolgreich geladenen Playlist-Alben (offline weiter nutzbar). */
    private val albumCacheFile: File? = null,
    private val albumSource: PlaylistAlbumSource? = null,
    private val errorText: PlaylistErrorText = PlaylistErrorText { id, e -> "Playlist $id: ${e.message}" },
) {
    private val _state = MutableStateFlow(ConfigState())
    val state: StateFlow<ConfigState> = _state.asStateFlow()
    private val mutex = Mutex()
    private val albumJson = Json { ignoreUnknownKeys = true }

    /** Zuletzt angezeigte Config (ohne Playlist-Alben), für [refreshPlaylists]. */
    private var current: ContentConfig? = null
    private var currentSource = ConfigSource.NONE
    private var albumCache: Map<String, List<ContentItem>>? = null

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
                        .onFailure { Log.w(TAG, "Cache schreiben fehlgeschlagen", it) }
                    val note = if (result.skipped > 0) "${result.skipped} ungültige Einträge übersprungen" else null
                    publish(result.config, ConfigSource.REMOTE, note)
                    resolvePlaylistsLocked(note)
                    true
                }
                is ConfigParser.Result.Error -> {
                    Log.w(TAG, result.reason)
                    _state.value = _state.value.copy(loading = false, lastError = result.reason)
                    // Playlists der bisherigen (lokalen) Config trotzdem aktualisieren.
                    resolvePlaylistsLocked(result.reason)
                    false
                }
            }
        }
    }

    /**
     * Alben der Playlists aus der aktuellen Config neu über die Web API laden
     * (z. B. nach der Spotify-Autorisierung). Ohne Playlists passiert nichts.
     */
    suspend fun refreshPlaylists() = withContext(Dispatchers.IO) {
        mutex.withLock { resolvePlaylistsLocked(note = null) }
    }

    private suspend fun publish(config: ContentConfig, source: ConfigSource, note: String?) {
        current = config
        currentSource = source
        val items = withAlbums(config, loadAlbumCache())
        _state.value = ConfigState(items, source, loading = false, lastError = note)
        // Cover im Hintergrund lokal ablegen, damit die App offline vollständig bleibt.
        // CoverCache.version löst danach die Neuzeichnung der Kacheln aus.
        coverCache.ensure(items.mapNotNull { it.coverUrl })
    }

    /** Feste Kacheln zuerst, danach die Playlist-Alben (ohne Doppelte). */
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
                Log.w(TAG, "Playlist $id nicht geladen", e)
                errors += errorText.describe(id, e) // bisherige Alben (Cache) bleiben
            }
        }
        // Nur Playlists behalten, die noch in der Config stehen.
        val kept = cache.filterKeys { it in config.playlistAlbums }
        albumCache = kept
        runCatching { writeAlbumCache(kept) }.onFailure { Log.w(TAG, "Album-Cache schreiben fehlgeschlagen", it) }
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
                .getOrElse { Log.w(TAG, "Album-Cache unlesbar", it); emptyMap() }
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
