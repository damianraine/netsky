package tv.netsky.app.data

import android.content.Context
import tv.netsky.core.json.NetSkyJson
import tv.netsky.core.model.SeriesBundle
import java.io.File

class SeriesStore(context: Context) {
    private val dir = File(context.filesDir, "series").apply { mkdirs() }
    private val memory = linkedMapOf<String, SeriesBundle>()

    fun peek(seriesId: String): SeriesBundle? {
        if (seriesId.isBlank()) return null
        memory[seriesId]?.let { return it }
        val file = File(dir, fileName(seriesId))
        if (!file.exists() || file.length() == 0L) return null
        val bundle = try {
            NetSkyJson.json.decodeFromString(SeriesBundle.serializer(), file.readText())
        } catch (_: Exception) {
            null
        } ?: return null
        memory[seriesId] = bundle
        return bundle
    }

    fun save(bundle: SeriesBundle) {
        if (bundle.seriesId.isBlank() || bundle.episodes.isEmpty()) return
        memory[bundle.seriesId] = bundle
        try {
            File(dir, fileName(bundle.seriesId)).writeText(
                NetSkyJson.json.encodeToString(SeriesBundle.serializer(), bundle),
            )
        } catch (_: Exception) {
            // The screen still has the copy in memory.
        }
    }

    private fun fileName(seriesId: String): String {
        val safe = seriesId.filter { it.isLetterOrDigit() || it == '-' }
        return "${safe.ifBlank { seriesId.hashCode().toUInt().toString() }}.json"
    }
}
