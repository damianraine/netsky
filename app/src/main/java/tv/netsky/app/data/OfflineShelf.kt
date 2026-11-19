package tv.netsky.app.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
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

/** A copy of one of your own titles, kept on the device for later. */
class OfflineShelf(private val fallback: File, private val resolver: ContentResolver? = null) {
    constructor(context: android.content.Context) : this(File(context.filesDir, "offline"), context.contentResolver)

    @Volatile
    private var dir: File = fallback

    @Volatile
    private var tree: Uri? = null

    private val calls = ConcurrentHashMap<String, Call>()

    fun folder(): String = tree?.toString() ?: dir.absolutePath

    fun isDownloading(id: String): Boolean = calls.containsKey(id)

    /** Empty path returns to the app's private folder. A content:// tree is a folder the user picked. */
    fun tryDirectory(path: String): String? {
        val trimmed = path.trim()
        if (trimmed.startsWith("content://")) {
            val documents = resolver ?: return "This device cannot use that folder."
            val uri = Uri.parse(trimmed)
            val listed = runCatching { children(documents, uri) }.getOrNull()
                ?: return "NetSky cannot write in that folder. Pick it again with Browse."
            if (listed.isEmpty()) {
                val parent = parentOf(uri)
                val probe = runCatching {
                    DocumentsContract.createDocument(documents, parent, "text/plain", ".netsky-write")
                }.getOrNull() ?: return "That folder is not writable by NetSky."
                runCatching { DocumentsContract.deleteDocument(documents, probe) }
            }
            tree = uri
            return null
        }
        tree = null
        val next = trimmed.takeIf { it.isNotEmpty() }?.let { File(it) } ?: fallback
        val created = next.exists() || next.mkdirs()
        if (!created || !next.isDirectory) return "That folder could not be created."
        if (!next.canWrite()) return "That folder is not writable by NetSky."
        dir = next
        return null
    }

    fun cancel(id: String) {
        calls.remove(id)?.cancel()
        val picked = tree
        val documents = resolver
        if (picked != null && documents != null) {
            children(documents, picked).filter { it.first == safe(id) + ".part" }.forEach { pair ->
                runCatching { DocumentsContract.deleteDocument(documents, pair.second) }
            }
            return
        }
        File(dir, safe(id) + ".part").delete()
    }

    fun has(id: String): Boolean {
        val picked = tree
        val documents = resolver
        if (picked != null && documents != null) {
            val uri = children(documents, picked).firstOrNull { it.first == safe(id) + ".vid" }?.second ?: return false
            return runCatching { documents.openFileDescriptor(uri, "r")?.use { it.statSize > 1024 } ?: false }.getOrDefault(false)
        }
        return video(id).let { it.isFile && it.length() > 1024 }
    }

    fun video(id: String): File = File(dir, safe(id) + ".vid")

    /** A filesystem path, or a content:// address when the folder was picked with Browse. */
    fun location(id: String): String {
        val picked = tree
        val documents = resolver
        if (picked != null && documents != null) {
            return children(documents, picked).firstOrNull { it.first == safe(id) + ".vid" }?.second?.toString().orEmpty()
        }
        return video(id).absolutePath
    }

    fun saved(): List<MediaItem> {
        val picked = tree
        val documents = resolver
        if (picked != null && documents != null) {
            return children(documents, picked).filter { it.first.endsWith(".txt") }.mapNotNull { pair ->
                val text = runCatching { documents.openInputStream(pair.second)?.use { it.reader().readText() } }.getOrNull()
                    ?: return@mapNotNull null
                noteToItem(text)
            }
        }
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles { file -> file.extension == "txt" }.orEmpty().mapNotNull { note ->
            noteToItem(note.readText())
        }
    }

    suspend fun download(
        id: String,
        title: String,
        url: String,
        headers: Map<String, String>,
        client: OkHttpClient,
        type: MediaType = MediaType.MOVIE,
        overview: String? = null,
        year: Int? = null,
        runtimeMs: Long? = null,
        seriesName: String? = null,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
        onProgress: (Float) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val picked = tree
        if (picked != null && resolver != null) {
            downloadTree(picked, resolver, id, title, url, headers, client, type, overview, year, runtimeMs, seriesName, seasonNumber, episodeNumber, onProgress)
            return@withContext
        }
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
                        copyStream(input, output, total, onProgress)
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
            File(dir, safe(id) + ".txt").writeText(noteText(title, id, type, overview, year, runtimeMs, seriesName, seasonNumber, episodeNumber))
            onProgress(1f)
        } catch (error: IOException) {
            partial.delete()
            if (call.isCanceled()) throw FriendlyException("Download cancelled.")
            throw FriendlyException("The download stopped. ${error.message?.take(120).orEmpty()}".trim())
        } finally {
            calls.remove(id)
        }
    }

    private suspend fun downloadTree(
        picked: Uri,
        documents: ContentResolver,
        id: String,
        title: String,
        url: String,
        headers: Map<String, String>,
        client: OkHttpClient,
        type: MediaType,
        overview: String?,
        year: Int?,
        runtimeMs: Long?,
        seriesName: String?,
        seasonNumber: Int?,
        episodeNumber: Int?,
        onProgress: (Float) -> Unit,
    ) {
        val parent = parentOf(picked)
        val videoName = safe(id) + ".vid"
        val noteName = safe(id) + ".txt"
        children(documents, picked).filter { it.first == videoName || it.first == noteName }.forEach { pair ->
            runCatching { DocumentsContract.deleteDocument(documents, pair.second) }
        }
        val created = DocumentsContract.createDocument(documents, parent, "video/mp4", videoName)
            ?: throw FriendlyException("That folder would not take the file.")
        val request = Request.Builder().url(url).get()
        headers.forEach { (name, value) -> request.header(name, value) }
        val call = client.newCall(request.build())
        calls[id] = call
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) throw FriendlyException("The download was refused.")
                val length = response.body.contentLength()
                documents.openOutputStream(created)?.use { output ->
                    response.body.byteStream().use { input -> copyStream(input, output, length, onProgress) }
                } ?: throw FriendlyException("That folder would not take the file.")
            }
            if (!coroutineContext.isActive || call.isCanceled()) {
                runCatching { DocumentsContract.deleteDocument(documents, created) }
                throw FriendlyException("Download cancelled.")
            }
            val note = DocumentsContract.createDocument(documents, parent, "text/plain", noteName)
                ?: throw FriendlyException("The film saved, but the note beside it did not.")
            documents.openOutputStream(note)?.use {
                it.write(noteText(title, id, type, overview, year, runtimeMs, seriesName, seasonNumber, episodeNumber).toByteArray())
            }
            onProgress(1f)
        } catch (error: IOException) {
            runCatching { DocumentsContract.deleteDocument(documents, created) }
            if (call.isCanceled()) throw FriendlyException("Download cancelled.")
            throw FriendlyException("The download stopped. ${error.message?.take(120).orEmpty()}".trim())
        } finally {
            calls.remove(id)
        }
    }

    private suspend fun copyStream(
        input: java.io.InputStream,
        output: java.io.OutputStream,
        total: Long,
        onProgress: (Float) -> Unit,
    ) {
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

    private fun noteText(
        title: String,
        id: String,
        type: MediaType,
        overview: String?,
        year: Int?,
        runtimeMs: Long?,
        seriesName: String?,
        seasonNumber: Int?,
        episodeNumber: Int?,
    ): String = listOf(
        title.replace("\n", " "),
        id,
        type.name,
        overview?.replace("\n", " ")?.take(900).orEmpty(),
        year?.toString().orEmpty(),
        runtimeMs?.toString().orEmpty(),
        seriesName?.replace("\n", " ").orEmpty(),
        seasonNumber?.toString().orEmpty(),
        episodeNumber?.toString().orEmpty(),
    ).joinToString("\n")

    private fun noteToItem(raw: String): MediaItem? {
        val lines = raw.lines()
        val title = lines.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return null
        val id = lines.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
        if (!has(id)) return null
        val type = lines.getOrNull(2)?.let { runCatching { MediaType.valueOf(it) }.getOrNull() } ?: MediaType.MOVIE
        return MediaItem(
            id = id,
            title = title,
            type = type,
            overview = lines.getOrNull(3)?.takeIf { it.isNotBlank() },
            year = lines.getOrNull(4)?.toIntOrNull(),
            runtimeMs = lines.getOrNull(5)?.toLongOrNull(),
            seriesName = lines.getOrNull(6)?.takeIf { it.isNotBlank() },
            seasonNumber = lines.getOrNull(7)?.toIntOrNull(),
            episodeNumber = lines.getOrNull(8)?.toIntOrNull(),
            artworkSeed = title.hashCode(),
        )
    }

    private fun parentOf(treeUri: Uri): Uri =
        DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))

    private fun children(documents: ContentResolver, treeUri: Uri): List<Pair<String, Uri>> {
        val root = DocumentsContract.getTreeDocumentId(treeUri)
        val cursor = documents.query(
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, root),
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        ) ?: return emptyList()
        return cursor.use { rows ->
            val idCol = rows.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = rows.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            buildList {
                while (rows.moveToNext()) {
                    val doc = rows.getString(idCol) ?: continue
                    val name = rows.getString(nameCol) ?: continue
                    add(name to DocumentsContract.buildDocumentUriUsingTree(treeUri, doc))
                }
            }
        }
    }

    private fun safe(id: String): String = id.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "title" }
}
