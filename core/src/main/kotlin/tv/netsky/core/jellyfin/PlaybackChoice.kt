package tv.netsky.core.jellyfin

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import tv.netsky.core.json.NetSkyJson
import tv.netsky.core.playback.DirectPlayAudio

data class RemoteSubtitle(
    val label: String,
    val language: String?,
    val url: String,
    val index: Int = -1,
)

data class SegmentMark(
    val type: String,
    val startMs: Long,
    val endMs: Long,
)

data class AudioChoice(
    val index: Int,
    val label: String,
    val language: String?,
    val channels: Int? = null,
)

data class ChapterMark(
    val name: String,
    val startMs: Long,
)

/**
 * What to play after asking Jellyfin the same question an Emby-style client asks:
 * PlaybackInfo, then direct play when the file allows it, otherwise the transcode URL.
 */
data class PlayChoice(
    val url: String,
    val direct: Boolean,
    val playSessionId: String,
    val mediaSourceId: String?,
    val subtitles: List<RemoteSubtitle>,
    val audio: List<AudioChoice>,
    val chapters: List<ChapterMark> = emptyList(),
    /** Seek the local player here. Zero when the server stream already starts at the resume point. */
    val startMs: Long,
    val container: String? = null,
    val audioStreamIndex: Int? = null,
    val alternateAudioStreamIndices: List<Int> = emptyList(),
)

object JellyfinPlayback {
    fun requestJson(userId: String, startMs: Long, maxBitrate: Int = 120_000_000): String {
        val ticks = startMs.coerceAtLeast(0) * 10_000
        val bitrate = maxBitrate.coerceAtLeast(40_000_000)
        return """{"UserId":${json(userId)},"MaxStreamingBitrate":$bitrate,"StartTimeTicks":$ticks,"AutoOpenLiveStream":false,"DeviceProfile":{"MaxStreamingBitrate":$bitrate,"MaxStaticBitrate":$bitrate,"DirectPlayProfiles":[{"Type":"Video","Container":"mp4,mkv,avi,ts,mpegts,m2ts,m4v,mov,webm,wtv,mpeg,mpg","VideoCodec":"h264,hevc,h265,vp9,av1,mpeg2video,mpeg4,mpeg4video,msmpeg4v3,vc1,wmv3,wmv","AudioCodec":"aac,mp3,ac3,eac3,opus,flac,vorbis,truehd,dts,dca,pcm,alac,mlp"}],"TranscodingProfiles":[{"Type":"Video","Container":"ts","Protocol":"hls","VideoCodec":"h264","AudioCodec":"aac","MaxAudioChannels":"6"}],"SubtitleProfiles":[{"Format":"vtt","Method":"External"},{"Format":"srt","Method":"External"},{"Format":"subrip","Method":"External"},{"Format":"ass","Method":"External"},{"Format":"ssa","Method":"External"},{"Format":"vtt","Method":"Embed"},{"Format":"srt","Method":"Embed"},{"Format":"subrip","Method":"Embed"},{"Format":"ass","Method":"Embed"},{"Format":"ssa","Method":"Embed"},{"Format":"pgssub","Method":"Embed"},{"Format":"dvdsub","Method":"Embed"},{"Format":"idx","Method":"Embed"}]}}"""
    }

    fun choose(raw: String, baseUrl: String, itemId: String, preferDirect: Boolean, startMs: Long): PlayChoice? {
        val root = try {
            NetSkyJson.json.parseToJsonElement(raw) as? JsonObject
        } catch (_: Exception) {
            return null
        } ?: return null
        val sources = root["MediaSources"] as? JsonArray ?: return null
        val source = pickMediaSource(sources) ?: return null
        val sourceId = text(source["Id"])
        val sessionId = text(root["PlaySessionId"]) ?: sourceId ?: "netsky"
        val container = text(source["Container"])
        val streams = source["MediaStreams"] as? JsonArray
        val audioOrder = DirectPlayAudio.orderedIndices(streams)
        val audioIndex = DirectPlayAudio.defaultIndex(audioOrder)
        val urlStartMs = if (preferDirect) 0L else startMs.coerceAtLeast(0)
        val builtDirect = directStreamUrl(
            baseUrl = baseUrl,
            itemId = itemId,
            mediaSourceId = sourceId,
            container = container,
            startMs = urlStartMs,
            audioStreamIndex = audioIndex,
        )
        val directUrl = absolute(baseUrl, text(source["DirectStreamUrl"]))?.withStaticDirectFlag() ?: builtDirect
        val transcodeUrl = absolute(baseUrl, text(source["TranscodingUrl"]))
        val canDirect = preferDirect && (directUrl != null || builtDirect != null)
        val url = when {
            canDirect -> directUrl ?: builtDirect!!
            transcodeUrl != null -> transcodeUrl
            directUrl != null -> directUrl
            builtDirect != null -> builtDirect
            else -> return null
        }
        val subtitles = subtitles(baseUrl, itemId, source, sourceId)
        return PlayChoice(
            url = url,
            direct = canDirect || transcodeUrl == null,
            playSessionId = sessionId,
            mediaSourceId = sourceId,
            subtitles = subtitles,
            audio = audio(source),
            chapters = chapters(source),
            startMs = if (canDirect || transcodeUrl == null) startMs.coerceAtLeast(0) else 0L,
            container = container,
            audioStreamIndex = audioIndex,
            alternateAudioStreamIndices = audioOrder.drop(1),
        )
    }

    fun directStreamUrl(
        baseUrl: String,
        itemId: String,
        mediaSourceId: String?,
        container: String?,
        startMs: Long,
        audioStreamIndex: Int?,
        maxBitrate: Int = 120_000_000,
    ): String? {
        if (itemId.isBlank()) return null
        return JellyfinUrls.stream(
            StreamRequest(
                baseUrl = baseUrl,
                itemId = itemId,
                mediaSourceId = mediaSourceId,
                startMs = startMs,
                compatible = false,
                maxBitrate = maxBitrate,
                container = container,
                audioStreamIndex = audioStreamIndex,
            ),
        )
    }

    fun retuneAudioStream(
        baseUrl: String,
        itemId: String,
        choice: PlayChoice,
        audioStreamIndex: Int,
        startMs: Long = 0,
    ): String = directStreamUrl(
        baseUrl = baseUrl,
        itemId = itemId,
        mediaSourceId = choice.mediaSourceId,
        container = choice.container,
        startMs = startMs,
        audioStreamIndex = audioStreamIndex,
    ) ?: choice.url

    private fun pickMediaSource(sources: JsonArray): JsonObject? {
        val objs = sources.mapNotNull { it as? JsonObject }
        if (objs.isEmpty()) return null
        return objs.firstOrNull { bool(it["IsDefault"]) }
            ?: objs.firstOrNull { text(it["Type"]).equals("Default", ignoreCase = true) }
            ?: objs.firstOrNull { bool(it["SupportsDirectStream"]) || bool(it["SupportsDirectPlay"]) }
            ?: objs.firstOrNull()
    }

    private fun String.withStaticDirectFlag(): String {
        if (contains("Static=true", ignoreCase = true)) return this
        val joiner = if (contains('?')) "&" else "?"
        return this + joiner + "Static=true"
    }

    private fun audio(source: JsonObject): List<AudioChoice> {
        val streams = source["MediaStreams"] as? JsonArray ?: return emptyList()
        return streams.mapNotNull { node ->
            val stream = node as? JsonObject ?: return@mapNotNull null
            if (!text(stream["Type"]).equals("Audio", ignoreCase = true)) return@mapNotNull null
            val index = (stream["Index"] as? JsonPrimitive)?.content?.toIntOrNull() ?: return@mapNotNull null
            val language = text(stream["Language"])
            val channels = (stream["Channels"] as? JsonPrimitive)?.content?.toIntOrNull()
            val title = text(stream["DisplayTitle"]) ?: text(stream["Title"])
            val label = title ?: listOfNotNull(language, channels?.let { "${it}ch" }).joinToString(" ").ifBlank { "Audio ${index + 1}" }
            AudioChoice(index, label, language, channels)
        }
    }

    private fun chapters(source: JsonObject): List<ChapterMark> {
        val marks = source["Chapters"] as? JsonArray ?: return emptyList()
        return marks.mapNotNull { node ->
            val chapter = node as? JsonObject ?: return@mapNotNull null
            val ticks = (chapter["StartPositionTicks"] as? JsonPrimitive)?.content?.toLongOrNull() ?: return@mapNotNull null
            val name = text(chapter["Name"]) ?: "Chapter"
            ChapterMark(name, ticks / 10_000)
        }
    }

    private fun subtitles(baseUrl: String, itemId: String, source: JsonObject, sourceId: String?): List<RemoteSubtitle> {
        val streams = source["MediaStreams"] as? JsonArray ?: return emptyList()
        return streams.mapNotNull { node ->
            val stream = node as? JsonObject ?: return@mapNotNull null
            if (!text(stream["Type"]).equals("Subtitle", ignoreCase = true)) return@mapNotNull null
            val codec = text(stream["Codec"]).orEmpty().lowercase()
            val textStream = bool(stream["IsTextSubtitleStream"]) || codec in TEXT_CODECS
            if (!textStream) return@mapNotNull null
            val index = (stream["Index"] as? JsonPrimitive)?.content?.toIntOrNull() ?: return@mapNotNull null
            val delivery = absolute(baseUrl, text(stream["DeliveryUrl"]))
            val built = if (itemId.isNotBlank() && sourceId != null) {
                "${baseUrl.trimEnd('/')}/Videos/$itemId/$sourceId/Subtitles/$index/Stream.vtt"
            } else {
                null
            }
            val url = delivery ?: built ?: return@mapNotNull null
            val language = text(stream["Language"])
            val label = text(stream["DisplayTitle"]) ?: language ?: "Subtitles"
            RemoteSubtitle(label, language, url, index)
        }
    }

    private fun absolute(baseUrl: String, path: String?): String? {
        val value = path?.takeIf { it.isNotBlank() } ?: return null
        if (value.startsWith("http://") || value.startsWith("https://")) return value
        return baseUrl.trimEnd('/') + "/" + value.trimStart('/')
    }

    private fun text(node: kotlinx.serialization.json.JsonElement?): String? =
        (node as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun bool(node: kotlinx.serialization.json.JsonElement?): Boolean =
        (node as? JsonPrimitive)?.contentOrNull.equals("true", ignoreCase = true)

    private fun json(value: String): String = buildString {
        append('"')
        value.forEach { character ->
            when (character) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                else -> append(character)
            }
        }
        append('"')
    }

    private val TEXT_CODECS = setOf("srt", "subrip", "vtt", "webvtt", "ass", "ssa", "ttml", "mov_text")
}
