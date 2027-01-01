package tv.netsky.core.whatsnew

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import tv.netsky.core.json.NetSkyJson

enum class RequestMediaType { MOVIE, TV }

data class MediaRequestResult(
    val ok: Boolean,
    val statusLabel: String?,
    val message: String? = null,
)

object Jellyseerr {
    fun requestUrl(baseUrl: String): String =
        "${baseUrl.trimEnd('/')}/api/v1/request"

    fun statusUrl(baseUrl: String, tmdbId: Int, movie: Boolean): String {
        val type = if (movie) "movie" else "tv"
        return "${baseUrl.trimEnd('/')}/api/v1/$type/$tmdbId"
    }

    fun buildRequestBody(movie: Boolean, tmdbId: Int, seasonNumbers: List<Int> = emptyList()): String {
        if (movie) return """{"mediaType":"movie","mediaId":$tmdbId}"""
        if (seasonNumbers.isEmpty()) return """{"mediaType":"tv","mediaId":$tmdbId}"""
        val joined = seasonNumbers.joinToString(",")
        return """{"mediaType":"tv","mediaId":$tmdbId,"seasons":[$joined]}"""
    }

    fun parseRequestResponse(raw: String): MediaRequestResult {
        val obj = try {
            NetSkyJson.json.parseToJsonElement(raw) as? JsonObject
        } catch (_: Exception) {
            null
        }
        if (obj != null) {
            val status = (obj["status"] as? JsonPrimitive)?.contentOrNull
            if (status != null) return MediaRequestResult(true, statusLabel = status)
        }
        return MediaRequestResult(true, statusLabel = "Requested")
    }

    fun parseMediaStatus(raw: String): String? {
        val obj = try {
            NetSkyJson.json.parseToJsonElement(raw) as? JsonObject
        } catch (_: Exception) {
            null
        } ?: return null
        val mediaInfo = obj["mediaInfo"] as? JsonObject
        val status = mediaInfo?.let { (it["status"] as? JsonPrimitive)?.contentOrNull }
        if (!status.isNullOrBlank()) return status
        val requests = mediaInfo?.get("requests") as? JsonArray
        val first = requests?.firstOrNull() as? JsonObject
        return (first?.get("status") as? JsonPrimitive)?.contentOrNull
    }
}