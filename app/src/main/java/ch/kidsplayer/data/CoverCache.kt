package ch.kidsplayer.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Speichert Cover-Bilder dauerhaft im App-Speicher (nicht im löschbaren Cache-Verzeichnis),
 * damit die Übersicht auch ohne WLAN vollständig ist.
 */
class CoverCache(private val dir: File) {

    /** Zählt hoch, wenn neue Dateien da sind – die UI kann darauf reagieren. */
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    init {
        dir.mkdirs()
    }

    fun fileFor(url: String): File = File(dir, sha1(url) + ".img")

    /** Lokale Datei, falls vorhanden – sonst die URL (Coil lädt dann aus dem Netz). */
    fun modelFor(url: String?): Any? {
        if (url == null) return null
        val f = fileFor(url)
        return if (f.exists() && f.length() > 0) f else url
    }

    suspend fun ensure(urls: List<String>) = withContext(Dispatchers.IO) {
        var changed = false
        for (url in urls.distinct()) {
            val target = fileFor(url)
            if (target.exists() && target.length() > 0) continue
            try {
                download(url, target)
                changed = true
            } catch (e: IOException) {
                Log.w("CoverCache", "Cover nicht geladen: $url", e)
            }
        }
        // Alte Cover entfernen, die in der aktuellen Config nicht mehr vorkommen.
        val keep = urls.map { fileFor(it).name }.toSet()
        dir.listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
        if (changed) _version.value++
    }

    private fun download(url: String, target: File) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            conn.instanceFollowRedirects = true
            if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
            val tmp = File(dir, target.name + ".part")
            conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            if (!tmp.renameTo(target)) throw IOException("rename fehlgeschlagen")
        } finally {
            conn.disconnect()
        }
    }

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
