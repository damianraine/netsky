package tv.netsky.core.playback

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Pick and fall back across Jellyfin audio stream indices for device direct play. */
object DirectPlayAudio {
    private val PREFERRED_CODEC_ORDER = listOf(
        "aac",
        "mp3",
        "opus",
        "ac3",
        "eac3",
        "flac",
        "dts",
        "dca",
        "truehd",
        "mlp",
        "pcm",
        "alac",
        "vorbis",
    )

    fun orderedIndices(mediaStreams: JsonArray?): List<Int> {
        if (mediaStreams == null) return emptyList()
        val tracks = mediaStreams.mapNotNull { node ->
            val stream = node as? JsonObject ?: return@mapNotNull null
            if (!text(stream["Type"]).equals("Audio", ignoreCase = true)) return@mapNotNull null
            val index = (stream["Index"] as? JsonPrimitive)?.content?.toIntOrNull() ?: return@mapNotNull null
            val codec = text(stream["Codec"]).orEmpty().lowercase()
            val channels = (stream["Channels"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 2
            val default = bool(stream["IsDefault"])
            AudioTrack(index, codec, channels, default)
        }
        if (tracks.isEmpty()) return emptyList()
        return tracks.sortedWith(
            compareBy<AudioTrack> { if (it.default) 0 else 1 }
                .thenBy { codecRank(it.codec) }
                .thenBy { if (it.channels <= 2) 0 else it.channels },
        ).map { it.index }
    }

    fun nextFallback(ordered: List<Int>, active: Int?): Int? {
        if (ordered.isEmpty()) return null
        if (active == null) return ordered.firstOrNull()
        val at = ordered.indexOf(active)
        if (at < 0) return ordered.firstOrNull()
        return ordered.getOrNull(at + 1)
    }

    fun defaultIndex(ordered: List<Int>): Int? = ordered.firstOrNull()

    private fun codecRank(codec: String): Int {
        val hit = PREFERRED_CODEC_ORDER.indexOfFirst { codec.contains(it) }
        return if (hit < 0) PREFERRED_CODEC_ORDER.size + 1 else hit
    }

    private fun text(node: kotlinx.serialization.json.JsonElement?): String? =
        (node as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun bool(node: kotlinx.serialization.json.JsonElement?): Boolean =
        (node as? JsonPrimitive)?.contentOrNull.equals("true", ignoreCase = true)

    private data class AudioTrack(
        val index: Int,
        val codec: String,
        val channels: Int,
        val default: Boolean,
    )
}