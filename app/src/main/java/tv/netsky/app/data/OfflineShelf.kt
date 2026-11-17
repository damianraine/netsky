package tv.netsky.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

/** A copy of one of your own Jellyfin titles, kept on the device for later. */
class OfflineShelf(private val fallback: File) {
    constructor(context: android.content.Context) : this(File(context.filesDir, "offline"))

    @Volatile
    private var dir: File = fallback
    private val calls = ConcurrentHashMap<String, Call>()

    fun folder(): String = dir.absolutePath

    fun isDownloading(id: String): Boolean = calls.containsKey(id)

    /** Empty path returns to the app's private folder. Returns an error sentence, or null when the folder is usable. */
    fun tryDirectory(path: String): String? {
        val next = path.trim().takeIf { it.isNotEmpty() }?.let { File(it) } ?: fallback
        val created = next.exists() || next.mkdirs()
        if (!created || !next.isDirectory) return "That folder could not be created."
        if (!next.canWrite()) return "That folder is not writable by NetSky."
        dir = next
        return null
    }

    fun cancel(id: String) {
        calls.remove(id)?.cancel()
        File(dir, safe(id) + ".part").delete()
    }

    fun has(id: String): Boolean = video(id).let { it.isFile && it.length() > 1024 }

    fun video(id: String): File = File(dir, safe(id) + ".vid")

    fun saved(): List<MediaItem> {
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles { file -> file.extension == "txt" }.orEmpty().mapNotNull { note ->
            val lines = note.readLines()
            val title = lines.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val id = lines.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            if (!has(id)) return@mapNotNull null
            val type = lines.getOrNull(2)?.let { runCatching { MediaType.valueOf(it) }.getOrNull() } ?: MediaType.MOVIE
            MediaItem(id = id, title = title, type = type, artworkSeed = title.hashCode())
        }
    }

    suspend fun download(
        id: String,
        title: String,
        url: String,
        headers: Map<String, String>,
        client: OkHttpClient,
        type: MediaType = MediaType.MOVIE,
        onProgress: (Float) -> Unit,
    ) = withContext(Dispatchers.IO) {
        dir.mkdirs()
        val partial = File(dir, safe(id) + ".part")
        val request = Request.Builder().url(url).get()
        headers.forEach { (name, value) -> request.header(name, value) }
        val call = client.newCall(request.build())
        calls[id] = call
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) throw FriendlyException("The download was refused.")
                val total = response.body.contentLength()
                response.body.byteStream().use { input ->
                    partial.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var readTotal = 0L
                        while (coroutineContext.isActive) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            readTotal += count
                            if (total > 0) onProgress(readTotal.toFloat() / total.toFloat())
                        }
                    }
                }
            }
            if (!coroutineContext.isActive || call.isCanceled()) {
                partial.delete()
                throw FriendlyException("Download cancelled.")
            }
            val target = video(id)
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
                partial.delete()
            }
            File(dir, safe(id) + ".txt").writeText(title + "\n" + id + "\n" + type.name)
            onProgress(1f)
        } catch (error: IOException) {
            partial.delete()
            if (call.isCanceled()) throw FriendlyException("Download cancelled.")
            throw FriendlyException("The download stopped. ${error.message?.take(120).orEmpty()}".trim())
        } finally {
            calls.remove(id)
        }
    }

    private fun safe(id: String): String = id.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "title" }
}
