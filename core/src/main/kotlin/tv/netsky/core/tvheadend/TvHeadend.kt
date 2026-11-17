package tv.netsky.core.tvheadend

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import tv.netsky.core.json.NetSkyJson
import tv.netsky.core.model.Airing
import tv.netsky.core.model.DiscoveredServer
import tv.netsky.core.model.LiveChannel
import tv.netsky.core.model.ServerKind
import tv.netsky.core.net.FormEncoding
import tv.netsky.core.net.ServerAddress

@Serializable
data class TvhServerInfoDto(
    val sw_version: String? = null,
    val api_version: JsonElement? = null,
    val name: String? = null,
)

@Serializable
data class TvhChannelDto(
    val uuid: String? = null,
    val name: String? = null,
    val number: JsonElement? = null,
    val icon_public_url: String? = null,
    val icon: String? = null,
    val enabled: Boolean = true,
)

@Serializable
data class TvhEventDto(
    val eventId: JsonElement? = null,
    val channelUuid: String? = null,
    val channelName: String? = null,
    val start: Long? = null,
    val stop: Long? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val description: String? = null,
    val summary: String? = null,
    val genre: JsonElement? = null,
    val image: String? = null,
)

data class TvhServerInfo(
    val name: String,
    val version: String,
)

data class TvhGridPage(
    val entries: List<JsonElement>,
    val total: Int,
)

object TvHeadendParsing {
    fun parseServerInfo(raw: String, fallbackName: String): TvhServerInfo? {
        val dto = try {
            NetSkyJson.json.decodeFromString(TvhServerInfoDto.serializer(), raw)
        } catch (_: Exception) {
            return null
        }
        return TvhServerInfo(
            name = dto.name?.takeIf { it.isNotBlank() } ?: fallbackName,
            version = dto.sw_version.orEmpty(),
        )
    }

    fun parseChannels(raw: String): List<LiveChannel> = channelsFrom(entries(raw))

    fun channelsFrom(nodes: List<JsonElement>): List<LiveChannel> {
        return nodes.mapNotNull { node ->
            val obj = node as? JsonObject
            val dto = try {
                NetSkyJson.json.decodeFromJsonElement(TvhChannelDto.serializer(), node)
            } catch (_: Exception) {
                null
            }
            val id = dto?.uuid?.takeIf { it.isNotBlank() }
                ?: primitiveText(obj?.get("key"))?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            if (dto != null && !dto.enabled) return@mapNotNull null
            val (label, sort) = channelNumber(dto?.number)
            val name = dto?.name?.takeIf { it.isNotBlank() }
                ?: primitiveText(obj?.get("val"))?.takeIf { it.isNotBlank() }
                ?: "Channel"
            LiveChannel(
                id = id,
                numberLabel = label,
                sortNumber = sort,
                name = name,
                logoPath = usableChannelIcon(dto?.icon_public_url, dto?.icon),
                bouquets = tagIds(obj),
            )
        }
    }

    fun parseGrid(raw: String): TvhGridPage {
        val element = try {
            NetSkyJson.json.parseToJsonElement(raw)
        } catch (_: Exception) {
            return TvhGridPage(emptyList(), 0)
        }
        if (element is JsonArray) return TvhGridPage(element.toList(), element.size)
        val obj = element as? JsonObject ?: return TvhGridPage(emptyList(), 0)
        val list = (obj["entries"] as? JsonArray)?.toList().orEmpty()
        val total = primitiveText(obj["totalCount"])?.toIntOrNull()
            ?: primitiveText(obj["total"])?.toIntOrNull()
            ?: list.size
        return TvhGridPage(list, total)
    }

    /** TVHeadend's M3U export. Many servers answer this when the JSON grid returns HTTP 400. */
    fun parsePlaylist(raw: String): List<LiveChannel> {
        if (!raw.contains("#EXTINF", ignoreCase = true)) return emptyList()
        val channels = mutableListOf<LiveChannel>()
        var info: String? = null
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            when {
                trimmed.startsWith("#EXTINF", ignoreCase = true) -> info = trimmed
                info != null && trimmed.isNotEmpty() && !trimmed.startsWith("#") -> {
                    val title = info.substringAfterLast(",", "Channel").trim().ifBlank { "Channel" }
                    val number = Regex("""tvg-chno="([^"]+)"""").find(info)?.groupValues?.getOrNull(1)
                    val logo = Regex("""tvg-logo="([^"]+)"""").find(info)?.groupValues?.getOrNull(1)
                    val group = Regex("""group-title="([^"]+)"""").find(info)?.groupValues?.getOrNull(1)
                    val id = trimmed.substringBefore("?").trimEnd('/').substringAfterLast('/').ifBlank { "ch${channels.size}" }
                    val sort = number?.toDoubleOrNull() ?: (channels.size + 1).toDouble()
                    channels += LiveChannel(
                        id = id,
                        numberLabel = number ?: (channels.size + 1).toString(),
                        sortNumber = sort,
                        name = title,
                        logoPath = logo,
                        bouquets = listOfNotNull(group?.takeIf { it.isNotBlank() }),
                    )
                    info = null
                }
            }
        }
        return channels
    }

    fun parseEvents(raw: String): List<Airing> = eventsFrom(entries(raw))

    fun tagNames(nodes: List<JsonElement>): Map<String, String> {
        return nodes.mapNotNull { node ->
            val obj = node as? JsonObject ?: return@mapNotNull null
            val id = primitiveText(obj["uuid"]) ?: primitiveText(obj["key"]) ?: return@mapNotNull null
            val name = primitiveText(obj["name"]) ?: primitiveText(obj["val"]) ?: return@mapNotNull null
            if (name.isBlank()) return@mapNotNull null
            val enabled = primitiveText(obj["enabled"])
            if (enabled.equals("false", ignoreCase = true)) return@mapNotNull null
            id to name.trim()
        }.toMap()
    }

    fun applyBouquetNames(channels: List<LiveChannel>, names: Map<String, String>): List<LiveChannel> {
        if (names.isEmpty()) return channels
        return channels.map { channel ->
            channel.copy(
                bouquets = channel.bouquets.mapNotNull { token ->
                    names[token] ?: token.takeUnless { it.length >= 32 && !it.contains(' ') }
                }.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            )
        }
    }

    fun eventsFrom(nodes: List<JsonElement>): List<Airing> {
        return nodes.mapNotNull { node ->
            val dto = try {
                NetSkyJson.json.decodeFromJsonElement(TvhEventDto.serializer(), node)
            } catch (_: Exception) {
                return@mapNotNull null
            }
            val channelId = dto.channelUuid?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val start = dto.start ?: return@mapNotNull null
            val stop = dto.stop ?: return@mapNotNull null
            if (stop <= start) return@mapNotNull null
            val title = dto.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val id = primitiveText(dto.eventId) ?: "$channelId:$start"
            Airing(
                id = id,
                channelId = channelId,
                title = title,
                subtitle = dto.subtitle?.takeIf { it.isNotBlank() },
                description = dto.description?.takeIf { it.isNotBlank() } ?: dto.summary?.takeIf { it.isNotBlank() },
                startEpochSec = start,
                endEpochSec = stop,
                genre = genreName(dto.genre),
                channelName = dto.channelName?.takeIf { it.isNotBlank() },
                imagePath = programmeImage(node, dto.image),
            )
        }
    }

    fun discovered(info: TvhServerInfo, baseUrl: String, needsPassword: Boolean): DiscoveredServer {
        val base = ServerAddress.normalizeBaseUrl(baseUrl) ?: baseUrl.trimEnd('/')
        return DiscoveredServer(
            kind = ServerKind.TVHEADEND,
            id = "tvh:$base",
            name = info.name,
            baseUrl = base,
            version = info.version.ifBlank { null },
            needsPassword = needsPassword,
        )
    }

    private fun entries(raw: String): List<JsonElement> {
        val element = try {
            NetSkyJson.json.parseToJsonElement(raw)
        } catch (_: Exception) {
            return emptyList()
        }
        val array = when (element) {
            is JsonArray -> element
            is JsonObject -> element["entries"] as? JsonArray ?: return emptyList()
            else -> return emptyList()
        }
        return array
    }
}

object TvHeadendUrls {
    fun serverInfo(baseUrl: String): String = "${baseUrl.trimEnd('/')}/api/serverinfo"

    fun channels(baseUrl: String): String = "${baseUrl.trimEnd('/')}/api/channel/grid?limit=500"

    /** A one-row call that actually requires a user who can see channels. serverinfo is often public. */
    fun channelProbe(baseUrl: String): String = "${baseUrl.trimEnd('/')}/api/channel/grid?limit=1"

    fun events(baseUrl: String, limit: Int): String =
        "${baseUrl.trimEnd('/')}/api/epg/events/grid?limit=$limit"

    /** TVHeadend's own XMLTV export. Used when the JSON guide call is rejected. */
    fun xmltv(baseUrl: String): String = "${baseUrl.trimEnd('/')}/xmltv"

    fun icon(baseUrl: String, logoPath: String?): String? {
        val raw = logoPath?.takeIf { it.isNotBlank() } ?: return null
        if (raw.startsWith("http://") || raw.startsWith("https://")) return raw
        return "${baseUrl.trimEnd('/')}/${raw.trimStart('/')}"
    }

    fun stream(baseUrl: String, channelId: String, profile: String?): String {
        val root = baseUrl.trimEnd('/')
        val id = FormEncoding.encode(channelId).replace("+", "%20")
        val profileQuery = profile?.takeIf { it.isNotBlank() }?.let {
            "?profile=${FormEncoding.encode(it)}"
        }.orEmpty()
        return "$root/stream/channel/$id$profileQuery"
    }
}

internal fun tagIds(obj: JsonObject?): List<String> {
    val tags = obj?.get("tags") as? JsonArray ?: return emptyList()
    return tags.mapNotNull { primitiveText(it)?.takeIf { id -> id.isNotBlank() } }.distinct()
}

internal fun usableChannelIcon(iconPublic: String?, icon: String?): String? {
    iconPublic?.takeIf { it.isNotBlank() }?.let { return it }
    val raw = icon?.takeIf { it.isNotBlank() } ?: return null
    val lower = raw.lowercase()
    if (lower.startsWith("file:") || raw.startsWith("/") || raw.startsWith("\\\\")) return null
    if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("imagecache/")) return raw
    return null
}

internal fun programmeImage(node: JsonElement, dtoImage: String?): String? {
    dtoImage?.takeIf { it.isNotBlank() }?.let { return it }
    val objectNode = node as? JsonObject ?: return null
    val keys = listOf("image", "icon", "thumbnail", "preview", "fanart", "image_url")
    return keys.firstNotNullOfOrNull { key ->
        val value = (objectNode[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        value?.takeUnless { it.startsWith("file:") || it.startsWith("/") }
    }
}

internal fun channelNumber(element: JsonElement?): Pair<String, Double> {
    val text = primitiveText(element)?.takeIf { it.isNotBlank() } ?: return "" to Double.MAX_VALUE
    val sort = text.toDoubleOrNull() ?: Double.MAX_VALUE
    return text to sort
}

internal fun primitiveText(element: JsonElement?): String? = when (element) {
    null, is JsonNull -> null
    is JsonPrimitive -> element.contentOrNull
    else -> null
}

internal fun genreName(element: JsonElement?): String? {
    val codes = when (element) {
        null, is JsonNull -> emptyList()
        is JsonArray -> element.jsonArray.mapNotNull { node ->
            (node as? JsonPrimitive)?.intOrNull ?: node.jsonPrimitive.contentOrNull?.toIntOrNull()
        }
        is JsonPrimitive -> listOfNotNull(element.intOrNull ?: element.contentOrNull?.toIntOrNull())
        else -> emptyList()
    }
    val code = codes.firstOrNull() ?: return null
    val high = if (code in 0..15) code else (code shr 4) and 0xF
    return when (high) {
        1 -> "Drama"
        2 -> "News"
        3 -> "Show"
        4 -> "Sport"
        5 -> "Kids"
        6 -> "Music"
        7 -> "Arts"
        8 -> "Society"
        9 -> "Education"
        10 -> "Leisure"
        11 -> "Special"
        else -> null
    }
}
