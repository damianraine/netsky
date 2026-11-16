package tv.netsky.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import java.io.File

/** A copy of one of your own Jellyfin titles, kept on the device for the train home. */
class OfflineShelf(private val dir: File) {
    constructor(context: android.content.Context) : this(File(context.filesDir, "offline"))

    fun has(id: String): Boolean = video(id).let { it.isFile && it.length() > 1024 }

    fun video(id: String): File = File(dir, safe(id) + ".vid")

    fun saved(): List<MediaItem> {
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles { file -> file.extension == "txt" }.orEmpty().mapNotNull { note ->
            val lines = note.readLines()
            val title = lines.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val id = lines.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            if (!has(id)) return@mapNotNull null
            MediaItem(id = id, title = title, type = MediaType.MOVIE, artworkSeed = title.hashCode())
        }
    }

    suspend fun download(
        id: String,
        title: String,
        url: String,
        headers: Map<String, String>,
        client: OkHttpClient,
        onProgress: (Float) -> Unit,
    ) = withContext(Dispatchers.IO) {
        dir.mkdirs()
        val partial = File(dir, safe(id) + ".part")
        val request = Request.Builder().url(url).get()
        headers.forEach { (name, value) -> request.header(name, value) }
        client.newCall(request.build()).execute().use { response ->
            if (!response.isSuccessful) throw FriendlyException("The download was refused.")
            val total = response.body.contentLength()
            response.body.byteStream().use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var readTotal = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        readTotal += count
                        if (total > 0) onProgress(readTotal.toFloat() / total.toFloat())
                    }
                }
            }
        }
        val target = video(id)
        if (target.exists()) target.delete()
        if (!partial.renameTo(target)) {
            partial.copyTo(target, overwrite = true)
            partial.delete()
        }
        File(dir, safe(id) + ".txt").writeText(title + "\n" + id)
        onProgress(1f)
    }

    private fun safe(id: String): String = id.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "title" }
}
