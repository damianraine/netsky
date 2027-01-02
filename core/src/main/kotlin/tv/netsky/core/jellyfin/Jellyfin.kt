package tv.netsky.core.jellyfin

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import tv.netsky.core.NetSkyInfo
import tv.netsky.core.json.NetSkyJson
import tv.netsky.core.model.CollectionKind
import tv.netsky.core.model.Credit
import tv.netsky.core.model.DiscoveredServer
import tv.netsky.core.model.Library
import tv.netsky.core.model.LibraryPage
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.model.PersonProfile
import tv.netsky.core.model.ServerKind
import tv.netsky.core.net.FormEncoding
import tv.netsky.core.net.ServerAddress

@Serializable
data class JellyfinDiscoveryDto(
    @SerialName("Address") val address: String? = null,
    @SerialName("Id") val id: String? = null,
    @SerialName("Name") val name: String? = null,
)

@Serializable
data class JellyfinPublicInfoDto(
    @SerialName("ServerName") val serverName: String = "Jellyfin",
    @SerialName("Version") val version: String = "",
    @SerialName("Id") val id: String = "",
)

@Serializable
data class JellyfinUserDto(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
)

@Serializable
data class JellyfinAuthDto(
    @SerialName("AccessToken") val accessToken: String? = null,
    @SerialName("ServerId") val serverId: String? = null,
    @SerialName("User") val user: JellyfinUserDto? = null,
)

@Serializable
data class JellyfinUserDataDto(
    @SerialName("PlaybackPositionTicks") val playbackPositionTicks: Long = 0,
    @SerialName("PlayedPercentage") val playedPercentage: Double? = null,
    @SerialName("Played") val played: Boolean = false,
    @SerialName("IsFavorite") val isFavorite: Boolean = false,
    @SerialName("LastPlayedDate") val lastPlayedDate: String? = null,
)

@Serializable
data class JellyfinStreamDto(
    @SerialName("Type") val type: String = "",
    @SerialName("Codec") val codec: String? = null,
    @SerialName("Language") val language: String? = null,
    @SerialName("DisplayTitle") val displayTitle: String? = null,
    @SerialName("Height") val height: Int? = null,
)

@Serializable
data class JellyfinPersonDto(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("Role") val role: String? = null,
    @SerialName("Type") val type: String? = null,
    @SerialName("PrimaryImageTag") val primaryImageTag: String? = null,
)

@Serializable
private data class JellyfinPersonItemDto(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("Overview") val overview: String? = null,
    @SerialName("PremiereDate") val premiereDate: String? = null,
    @SerialName("EndDate") val endDate: String? = null,
    @SerialName("ProductionLocations") val productionLocations: List<String> = emptyList(),
    @SerialName("PrimaryImageTag") val primaryImageTag: String? = null,
    @SerialName("ImageTags") val imageTags: Map<String, String> = emptyMap(),
)

@Serializable
data class JellyfinMediaSourceDto(
    @SerialName("Id") val id: String? = null,
    @SerialName("MediaStreams") val mediaStreams: List<JellyfinStreamDto> = emptyList(),
)

@Serializable
data class JellyfinItemDto(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("Type") val type: String = "",
    @SerialName("Overview") val overview: String? = null,
    @SerialName("ProductionYear") val productionYear: Int? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("CommunityRating") val communityRating: Double? = null,
    @SerialName("OfficialRating") val officialRating: String? = null,
    @SerialName("Genres") val genres: List<String> = emptyList(),
    @SerialName("ImageTags") val imageTags: Map<String, String> = emptyMap(),
    @SerialName("BackdropImageTags") val backdropImageTags: List<String> = emptyList(),
    @SerialName("SeriesName") val seriesName: String? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("SeriesPrimaryImageTag") val seriesPrimaryImageTag: String? = null,
    @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
    @SerialName("IndexNumber") val indexNumber: Int? = null,
    @SerialName("ParentId") val parentId: String? = null,
    @SerialName("ChildCount") val childCount: Int? = null,
    @SerialName("UserData") val userData: JellyfinUserDataDto? = null,
    @SerialName("CollectionType") val collectionType: String? = null,
    @SerialName("MediaSources") val mediaSources: List<JellyfinMediaSourceDto> = emptyList(),
    @SerialName("PremiereDate") val premiereDate: String? = null,
    @SerialName("Status") val status: String? = null,
    @SerialName("People") val people: List<JellyfinPersonDto> = emptyList(),
    @SerialName("ProviderIds") val providerIds: Map<String, String> = emptyMap(),
)

data class JellyfinServerInfo(
    val name: String,
    val version: String,
    val id: String,
)

data class JellyfinLogin(
    val accessToken: String,
    val userId: String,
    val username: String,
    val serverId: String,
)

data class ParsedItems(
    val items: List<MediaItem>,
    val total: Int,
)

data class ParsedNames(
    val names: List<String>,
    val total: Int,
)

enum class ImageKind { PRIMARY, BACKDROP, THUMB, LOGO, BANNER }

data class StreamRequest(
    val baseUrl: String,
    val itemId: String,
    val mediaSourceId: String?,
    val startMs: Long = 0,
    val compatible: Boolean = false,
    val maxBitrate: Int = 120_000_000,
    val container: String? = null,
    val audioStreamIndex: Int? = null,
)

object JellyfinAuthHeader {
    fun build(deviceId: String, version: String = NetSkyInfo.VERSION, token: String? = null): String {
        val safeDevice = deviceId.replace("\"", "").ifBlank { "netsky" }
        val base = "MediaBrowser Client=\"${NetSkyInfo.CLIENT}\", Device=\"${NetSkyInfo.DEVICE}\", " +
            "DeviceId=\"$safeDevice\", Version=\"$version\""
        return if (token.isNullOrBlank()) base else "$base, Token=\"$token\""
    }
}

object JellyfinDiscovery {
    const val MESSAGE = "who is JellyfinServer?"
    const val MESSAGE_CAPITALISED = "Who is JellyfinServer?"
    const val PORT = 7359

    fun parse(raw: String): DiscoveredServer? {
        val dto = try {
            NetSkyJson.json.decodeFromString<JellyfinDiscoveryDto>(raw)
        } catch (_: Exception) {
            return null
        }
        val address = dto.address?.takeIf { it.isNotBlank() } ?: return null
        val base = ServerAddress.normalizeBaseUrl(address) ?: return null
        val id = dto.id?.takeIf { it.isNotBlank() } ?: base
        val name = dto.name?.takeIf { it.isNotBlank() } ?: "Jellyfin"
        return DiscoveredServer(
            kind = ServerKind.JELLYFIN,
            id = id,
            name = name,
            baseUrl = base,
            needsPassword = true,
        )
    }
}

object JellyfinParsing {
    fun parsePublicInfo(raw: String): JellyfinServerInfo? {
        val dto = decode<JellyfinPublicInfoDto>(raw) ?: return null
        if (dto.id.isBlank() && dto.serverName.isBlank()) return null
        return JellyfinServerInfo(
            name = dto.serverName.ifBlank { "Jellyfin" },
            version = dto.version,
            id = dto.id.ifBlank { dto.serverName },
        )
    }

    fun parseLogin(raw: String): JellyfinLogin? {
        val dto = decode<JellyfinAuthDto>(raw) ?: return null
        val token = dto.accessToken?.takeIf { it.isNotBlank() } ?: return null
        val user = dto.user ?: return null
        if (user.id.isBlank()) return null
        return JellyfinLogin(
            accessToken = token,
            userId = user.id,
            username = user.name,
            serverId = dto.serverId.orEmpty(),
        )
    }

    fun parseItems(raw: String): ParsedItems {
        val element = try {
            NetSkyJson.json.parseToJsonElement(raw)
        } catch (_: Exception) {
            return ParsedItems(emptyList(), 0)
        }
        val array: JsonArray
        val total: Int
        when (element) {
            is JsonArray -> {
                array = element
                total = element.size
            }
            is JsonObject -> {
                array = element["Items"] as? JsonArray ?: JsonArray(emptyList())
                total = (element["TotalRecordCount"] as? kotlinx.serialization.json.JsonPrimitive)
                    ?.content
                    ?.toIntOrNull()
                    ?: array.size
            }
            else -> return ParsedItems(emptyList(), 0)
        }
        val items = array.mapNotNull { node ->
            try {
                NetSkyJson.json.decodeFromJsonElement(JellyfinItemDto.serializer(), node).toMedia()
            } catch (_: Exception) {
                null
            }
        }.filter { it.id.isNotBlank() }
        return ParsedItems(items, total)
    }

    fun parseLibraries(raw: String): List<Library> = librariesFromRaw(raw)

    fun parseNames(raw: String): List<String> = parseNameList(raw).names

    fun parseNameList(raw: String): ParsedNames {
        val element = try {
            NetSkyJson.json.parseToJsonElement(raw)
        } catch (_: Exception) {
            return ParsedNames(emptyList(), 0)
        }
        val array = when (element) {
            is kotlinx.serialization.json.JsonArray -> element
            is kotlinx.serialization.json.JsonObject -> element["Items"] as? kotlinx.serialization.json.JsonArray
                ?: return ParsedNames(emptyList(), 0)
            else -> return ParsedNames(emptyList(), 0)
        }
        val total = when (element) {
            is JsonObject -> (element["TotalRecordCount"] as? JsonPrimitive)?.content?.toIntOrNull() ?: array.size
            else -> array.size
        }
        val names = array.mapNotNull { node ->
            val name = ((node as? JsonObject)?.get("Name") as? JsonPrimitive)?.contentOrNull?.trim()
            name?.takeIf { it.isNotEmpty() }
        }.distinct()
        return ParsedNames(names, total)
    }

    fun parseSegments(raw: String): List<SegmentMark> {
        val element = try {
            NetSkyJson.json.parseToJsonElement(raw)
        } catch (_: Exception) {
            return emptyList()
        }
        val array = (element as? JsonObject)?.get("Items") as? JsonArray ?: return emptyList()
        return array.mapNotNull { node ->
            val obj = node as? JsonObject ?: return@mapNotNull null
            val type = (obj["Type"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val start = (obj["StartTicks"] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L
            val end = (obj["EndTicks"] as? JsonPrimitive)?.content?.toLongOrNull() ?: return@mapNotNull null
            SegmentMark(type, start / 10_000, end / 10_000)
        }
    }

    fun parseItem(raw: String): MediaItem? {
        val dto = decode<JellyfinItemDto>(raw) ?: return null
        if (dto.id.isBlank()) return null
        return dto.toMedia()
    }

    fun parsePersonSummaries(raw: String): List<Pair<String, String>> {
        val element = try {
            NetSkyJson.json.parseToJsonElement(raw)
        } catch (_: Exception) {
            return emptyList()
        }
        val array = when (element) {
            is JsonArray -> element
            is JsonObject -> element["Items"] as? JsonArray ?: return emptyList()
            else -> return emptyList()
        }
        return array.mapNotNull { node ->
            val obj = node as? JsonObject ?: return@mapNotNull null
            val id = (obj["Id"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val name = (obj["Name"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (id.isBlank() || name.isBlank()) null else id to name
        }
    }

    fun parsePerson(raw: String): PersonProfile? {
        val dto = decode<JellyfinPersonItemDto>(raw) ?: return null
        if (dto.id.isBlank() || dto.name.isBlank()) return null
        val tag = dto.primaryImageTag?.takeIf { it.isNotBlank() }
            ?: dto.imageTags["Primary"]?.takeIf { it.isNotBlank() }
        return PersonProfile(
            id = dto.id,
            name = dto.name,
            overview = dto.overview?.trim()?.takeIf { it.isNotEmpty() },
            birthDate = dto.premiereDate?.take(10)?.takeIf { it.length == 10 },
            birthPlace = dto.productionLocations.firstOrNull()?.takeIf { it.isNotBlank() },
            deathDate = dto.endDate?.take(10)?.takeIf { it.length == 10 },
            imageTag = tag,
        )
    }

    private fun librariesFromRaw(raw: String): List<Library> {
        val element = try {
            NetSkyJson.json.parseToJsonElement(raw)
        } catch (_: Exception) {
            return emptyList()
        }
        val array = when (element) {
            is JsonArray -> element
            is JsonObject -> element["Items"] as? JsonArray ?: return emptyList()
            else -> return emptyList()
        }
        return array.mapNotNull { node ->
            val dto = try {
                NetSkyJson.json.decodeFromJsonElement(JellyfinItemDto.serializer(), node)
            } catch (_: Exception) {
                return@mapNotNull null
            }
            if (dto.id.isBlank()) return@mapNotNull null
            Library(
                id = dto.id,
                name = dto.name.ifBlank { "Library" },
                kind = mapCollection(dto.collectionType),
            )
        }
    }

    /** First audio id from Jellyfin's theme-media payload. Soundtrack is the fallback. */
    fun themeSongId(raw: String): String? {
        val element = try {
            NetSkyJson.json.parseToJsonElement(raw)
        } catch (_: Exception) {
            return null
        }
        val obj = element as? JsonObject ?: return null
        listOf("ThemeSongsResult", "SoundtrackSongsResult").forEach { key ->
            val items = (obj[key] as? JsonObject)?.get("Items") as? JsonArray ?: return@forEach
            val id = items.firstNotNullOfOrNull { node ->
                ((node as? JsonObject)?.get("Id") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            }
            if (id != null) return id
        }
        return null
    }

    fun page(raw: String, start: Int): LibraryPage {
        val parsed = parseItems(raw)
        return LibraryPage(parsed.items, parsed.total, start)
    }

    fun parseLibraryFingerprint(raw: String): tv.netsky.core.catalog.CatalogRefresh.LibraryFingerprint {
        val element = try {
            NetSkyJson.json.parseToJsonElement(raw)
        } catch (_: Exception) {
            return tv.netsky.core.catalog.CatalogRefresh.LibraryFingerprint(0, null)
        }
        if (element !is JsonObject) {
            return tv.netsky.core.catalog.CatalogRefresh.LibraryFingerprint(0, null)
        }
        val total = (element["TotalRecordCount"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0
        val array = element["Items"] as? JsonArray
        val latest = array?.firstOrNull()?.let { node ->
            ((node as? JsonObject)?.get("DateCreated") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        }
        return tv.netsky.core.catalog.CatalogRefresh.LibraryFingerprint(total, latest)
    }

    private inline fun <reified T> decode(raw: String): T? = try {
        NetSkyJson.json.decodeFromString<T>(raw)
    } catch (_: Exception) {
        null
    }
}

fun mapCollection(raw: String?): CollectionKind = when (raw?.lowercase()) {
    "movies" -> CollectionKind.MOVIES
    "tvshows" -> CollectionKind.SHOWS
    "music" -> CollectionKind.MUSIC
    "books" -> CollectionKind.BOOKS
    "homevideos", "photos" -> CollectionKind.HOME
    else -> CollectionKind.MIXED
}

fun CollectionKind.jellyfinItemTypes(): String = when (this) {
    CollectionKind.MOVIES -> "Movie"
    CollectionKind.SHOWS -> "Series"
    CollectionKind.MUSIC -> "Audio"
    else -> "Movie,Series"
}

fun JellyfinItemDto.toMedia(): MediaItem {
    val mediaType = when (type.lowercase()) {
        "movie" -> MediaType.MOVIE
        "series" -> MediaType.SERIES
        "episode" -> MediaType.EPISODE
        "season" -> MediaType.SEASON
        "boxset" -> MediaType.COLLECTION
        "collectionfolder" -> MediaType.LIBRARY
        else -> MediaType.OTHER
    }
    val facts = pictureFacts(mediaSources.firstOrNull()?.mediaStreams.orEmpty())
    return MediaItem(
        id = id,
        title = name.ifBlank { "Untitled" },
        type = mediaType,
        overview = overview?.trim()?.ifBlank { null },
        year = productionYear,
        runtimeMs = runTimeTicks?.takeIf { it > 0 }?.div(10_000),
        communityRating = communityRating?.toFloat(),
        officialRating = officialRating?.ifBlank { null },
        genres = genres.map { it.trim() }.filter { it.isNotEmpty() },
        primaryTag = imageTags["Primary"],
        backdropTag = backdropImageTags.firstOrNull(),
        thumbTag = imageTags["Thumb"],
        logoTag = imageTags["Logo"],
        seriesName = seriesName?.ifBlank { null },
        seriesId = seriesId?.ifBlank { null },
        seriesPrimaryTag = seriesPrimaryImageTag?.ifBlank { null },
        seasonNumber = if (mediaType == MediaType.SEASON) indexNumber else parentIndexNumber,
        episodeNumber = if (mediaType == MediaType.EPISODE) indexNumber else null,
        parentId = parentId,
        childCount = childCount,
        resumePositionMs = userData?.playbackPositionTicks?.takeIf { it > 0 }?.div(10_000),
        playedPercentage = userData?.playedPercentage?.toFloat(),
        mediaSourceId = mediaSources.firstOrNull()?.id,
        artworkSeed = (name.ifBlank { id }).hashCode(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        lastPlayedYear = userData?.lastPlayedDate?.take(4)?.toIntOrNull(),
        premiere = premiereDate?.take(10)?.takeIf { it.length == 10 },
        seriesStatus = status?.trim()?.ifBlank { null }?.takeIf { mediaType == MediaType.SERIES },
        people = fullCredits(people),
        resolution = facts.resolution,
        videoCodec = facts.video,
        audioLabel = facts.audio,
        subtitleLabel = facts.subtitles,
        subtitleExtra = facts.extra,
        tmdbId = providerIds.tmdbId(),
        imdbId = providerIds["Imdb"]?.ifBlank { null } ?: providerIds["imdb"]?.ifBlank { null },
    )
}

private fun Map<String, String>.tmdbId(): Int? {
    val raw = entries.firstNotNullOfOrNull { (key, value) ->
        if (key.equals("Tmdb", ignoreCase = true) || key.equals("TmdbId", ignoreCase = true) || key.equals("TMDB", ignoreCase = true)) {
            value.trim().ifBlank { null }
        } else {
            null
        }
    }
    return raw?.toIntOrNull()
}

private fun fullCredits(people: List<JellyfinPersonDto>): List<Credit> = people.mapNotNull { person ->
    val personName = person.name.trim()
    if (personName.isEmpty()) return@mapNotNull null
    val role = person.role?.trim()?.takeIf { it.isNotEmpty() }
        ?: person.type?.trim()?.takeIf { it.isNotEmpty() }
    Credit(person.id, personName, role, person.primaryImageTag?.ifBlank { null })
}

private data class PictureFacts(
    val resolution: String?,
    val video: String?,
    val audio: String?,
    val subtitles: String?,
    val extra: Int,
)

private fun pictureFacts(streams: List<JellyfinStreamDto>): PictureFacts {
    if (streams.isEmpty()) return PictureFacts(null, null, null, null, 0)
    val video = streams.firstOrNull { it.type.equals("Video", ignoreCase = true) }
    val audio = streams.firstOrNull { it.type.equals("Audio", ignoreCase = true) }
    val subs = streams.filter { it.type.equals("Subtitle", ignoreCase = true) }
    val height = video?.height
    val resolution = when {
        height == null || height <= 0 -> null
        height >= 2000 -> "4K"
        height >= 1000 -> "1080p"
        height >= 700 -> "720p"
        else -> "${height}p"
    }
    return PictureFacts(
        resolution = resolution,
        video = video?.codec?.uppercase()?.ifBlank { null },
        audio = audio?.displayTitle?.ifBlank { null } ?: audio?.language?.ifBlank { null },
        subtitles = subs.firstOrNull()?.displayTitle?.ifBlank { null } ?: "None",
        extra = (subs.size - 1).coerceAtLeast(0),
    )
}

object JellyfinUrls {
    fun image(
        baseUrl: String,
        itemId: String,
        kind: ImageKind,
        tag: String?,
        maxWidth: Int,
    ): String {
        val root = baseUrl.trimEnd('/')
        val imageType = when (kind) {
            ImageKind.BACKDROP -> "Backdrop"
            ImageKind.THUMB -> "Thumb"
            ImageKind.LOGO -> "Logo"
            ImageKind.BANNER -> "Banner"
            ImageKind.PRIMARY -> "Primary"
        }
        val tagQuery = tag?.takeIf { it.isNotBlank() }?.let { "&tag=${FormEncoding.encode(it)}" }.orEmpty()
        return "$root/Items/${FormEncoding.encode(itemId)}/Images/$imageType?maxWidth=$maxWidth&quality=90$tagQuery"
    }

    fun withoutStartTimeTicks(url: String): String {
        val path = url.substringBefore('?')
        val query = url.substringAfter('?', missingDelimiterValue = "")
        if (query.isEmpty()) return url
        val kept = query.split('&').filter { part ->
            !part.substringBefore('=').equals("StartTimeTicks", ignoreCase = true)
        }
        return if (kept.isEmpty()) path else "$path?${kept.joinToString("&")}"
    }

    fun stream(request: StreamRequest): String {
        val root = request.baseUrl.trimEnd('/')
        val id = FormEncoding.encode(request.itemId)
        val params = mutableListOf<String>()
        request.mediaSourceId?.takeIf { it.isNotBlank() }?.let {
            params += "MediaSourceId=${FormEncoding.encode(it)}"
        }
        if (request.startMs > 0) {
            params += "StartTimeTicks=${request.startMs * 10_000}"
        }
        request.container?.takeIf { it.isNotBlank() }?.let {
            params += "Container=${FormEncoding.encode(it)}"
        }
        request.audioStreamIndex?.let { params += "AudioStreamIndex=$it" }
        return if (request.compatible) {
            params += "VideoCodec=h264,hevc"
            params += "AudioCodec=aac,mp3,opus"
            params += "MaxStreamingBitrate=${request.maxBitrate}"
            "$root/Videos/$id/master.m3u8?${params.joinToString("&")}"
        } else {
            params += "Static=true"
            "$root/Videos/$id/stream?${params.joinToString("&")}"
        }
    }

    fun views(baseUrl: String, userId: String): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Views"

    fun resume(baseUrl: String, userId: String, limit: Int): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items/Resume" +
            "?Limit=$limit&MediaTypes=Video&Fields=${fields()}"

    fun nextUp(baseUrl: String, userId: String, limit: Int): String =
        "${baseUrl.trimEnd('/')}/Shows/NextUp?UserId=${FormEncoding.encode(userId)}&Limit=$limit&Fields=${fields()}"

    fun latest(baseUrl: String, userId: String, libraryId: String, limit: Int): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items/Latest" +
            "?ParentId=${FormEncoding.encode(libraryId)}&Limit=$limit&Fields=${fields()}"

    fun libraryItems(
        baseUrl: String,
        userId: String,
        libraryId: String,
        itemTypes: String,
        start: Int,
        limit: Int,
    ): String = "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items" +
        "?ParentId=${FormEncoding.encode(libraryId)}" +
        "&Recursive=true&IncludeItemTypes=${FormEncoding.encode(itemTypes)}" +
        "&SortBy=SortName&SortOrder=Ascending&StartIndex=$start&Limit=$limit&Fields=${fields()}"

    fun episodes(baseUrl: String, userId: String, seriesId: String): String =
        "${baseUrl.trimEnd('/')}/Shows/${FormEncoding.encode(seriesId)}/Episodes" +
            "?UserId=${FormEncoding.encode(userId)}&Fields=${detailFields()}"

    /** One show's episodes, without cast or media-source blobs, so a whole library can be walked. */
    fun seriesEpisodes(
        baseUrl: String,
        userId: String,
        seriesId: String,
        start: Int = 0,
        limit: Int = 200,
    ): String =
        "${baseUrl.trimEnd('/')}/Shows/${FormEncoding.encode(seriesId)}/Episodes" +
            "?UserId=${FormEncoding.encode(userId)}&StartIndex=$start&Limit=$limit&Fields=${fields()}"

    fun themeMedia(baseUrl: String, itemId: String, userId: String): String =
        "${baseUrl.trimEnd('/')}/Items/${FormEncoding.encode(itemId)}/ThemeMedia" +
            "?UserId=${FormEncoding.encode(userId)}&InheritFromParent=true"

    fun folderAudio(baseUrl: String, userId: String, itemId: String): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items" +
            "?ParentId=${FormEncoding.encode(itemId)}&IncludeItemTypes=Audio&Recursive=true&Limit=8"

    /** mp3 so a theme song in the folder plays on the television even when the file is not mp3. */
    fun audioPlayback(baseUrl: String, itemId: String): String =
        "${baseUrl.trimEnd('/')}/Audio/${FormEncoding.encode(itemId)}/stream.mp3?audioCodec=mp3&maxStreamingBitrate=192000"

    fun seasons(baseUrl: String, userId: String, seriesId: String): String =
        "${baseUrl.trimEnd('/')}/Shows/${FormEncoding.encode(seriesId)}/Seasons" +
            "?UserId=${FormEncoding.encode(userId)}&Fields=${detailFields()}"

    fun byGenre(baseUrl: String, userId: String, genre: String, limit: Int, start: Int = 0): String =
        byGenre(baseUrl, userId, genre, "Movie,Series,Episode", limit, start)

    fun byGenre(
        baseUrl: String,
        userId: String,
        genre: String,
        itemTypes: String,
        limit: Int,
        start: Int = 0,
    ): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items" +
            "?Recursive=true&IncludeItemTypes=${FormEncoding.encode(itemTypes)}" +
            "&Genres=${FormEncoding.encode(genre)}&SortBy=SortName&SortOrder=Ascending" +
            "&StartIndex=$start&Limit=$limit&Fields=${fields()}"

    fun byGenreRated(
        baseUrl: String,
        userId: String,
        genre: String,
        itemTypes: String,
        limit: Int,
        start: Int = 0,
    ): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items" +
            "?Recursive=true&IncludeItemTypes=${FormEncoding.encode(itemTypes)}" +
            "&Genres=${FormEncoding.encode(genre)}&SortBy=CommunityRating&SortOrder=Descending" +
            "&StartIndex=$start&Limit=$limit&Fields=${fields()}"

    fun recentByType(baseUrl: String, userId: String, itemTypes: String, limit: Int): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items" +
            "?Recursive=true&IncludeItemTypes=${FormEncoding.encode(itemTypes)}" +
            "&SortBy=DateCreated&SortOrder=Descending&StartIndex=0&Limit=$limit&Fields=${fields()}"

    fun byType(
        baseUrl: String,
        userId: String,
        itemTypes: String,
        limit: Int,
        start: Int = 0,
    ): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items" +
            "?Recursive=true&IncludeItemTypes=${FormEncoding.encode(itemTypes)}" +
            "&SortBy=SortName&SortOrder=Ascending&StartIndex=$start&Limit=$limit&Fields=${fields()}"

    /** One row sorted by DateCreated so TotalRecordCount and the newest stamp can be compared cheaply. */
    fun libraryFingerprint(
        baseUrl: String,
        userId: String,
        itemTypes: String,
    ): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items" +
            "?Recursive=true&IncludeItemTypes=${FormEncoding.encode(itemTypes)}" +
            "&SortBy=DateCreated&SortOrder=Descending&StartIndex=0&Limit=1&Fields=DateCreated"

    fun genreList(baseUrl: String, userId: String, itemTypes: String, start: Int = 0, limit: Int = 200): String =
        "${baseUrl.trimEnd('/')}/Genres?UserId=${FormEncoding.encode(userId)}" +
            "&Recursive=true&IncludeItemTypes=${FormEncoding.encode(itemTypes)}" +
            "&SortBy=SortName&StartIndex=$start&Limit=$limit"

    fun item(baseUrl: String, userId: String, itemId: String): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items/${FormEncoding.encode(itemId)}?Fields=${detailFields()}"

    fun similar(baseUrl: String, userId: String, itemId: String, limit: Int = 12): String =
        "${baseUrl.trimEnd('/')}/Items/${FormEncoding.encode(itemId)}/Similar" +
            "?UserId=${FormEncoding.encode(userId)}&Limit=$limit&Fields=${fields()}"

    fun byPersonIds(
        baseUrl: String,
        userId: String,
        personIds: String,
        itemTypes: String,
        limit: Int = 200,
        start: Int = 0,
    ): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items" +
            "?PersonIds=${FormEncoding.encode(personIds)}&Recursive=true" +
            "&IncludeItemTypes=${FormEncoding.encode(itemTypes)}" +
            "&SortBy=SortName&SortOrder=Ascending&StartIndex=$start&Limit=$limit&Fields=${fields()}"

    fun byPerson(
        baseUrl: String,
        userId: String,
        personId: String,
        itemTypes: String,
        limit: Int = 200,
        start: Int = 0,
    ): String = byPersonIds(baseUrl, userId, personId, itemTypes, limit, start)

    fun person(baseUrl: String, userId: String, personId: String): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items/${FormEncoding.encode(personId)}" +
            "?Fields=${personFields()}"

    fun personsSearch(baseUrl: String, searchTerm: String, limit: Int = 6): String =
        "${baseUrl.trimEnd('/')}/Persons?searchTerm=${FormEncoding.encode(searchTerm)}&Limit=$limit"

    fun itemsByPersonName(
        baseUrl: String,
        userId: String,
        personName: String,
        itemTypes: String,
        limit: Int = 200,
        start: Int = 0,
    ): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items" +
            "?Person=${FormEncoding.encode(personName)}&Recursive=true" +
            "&IncludeItemTypes=${FormEncoding.encode(itemTypes)}&SortBy=SortName&StartIndex=$start&Limit=$limit&Fields=${fields()}"

    fun played(baseUrl: String, userId: String, itemId: String): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/PlayedItems/${FormEncoding.encode(itemId)}"

    fun favorite(baseUrl: String, userId: String, itemId: String): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/FavoriteItems/${FormEncoding.encode(itemId)}"

    fun favorites(baseUrl: String, userId: String, limit: Int = 200, start: Int = 0): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items" +
            "?Recursive=true&Filters=IsFavorite&IncludeItemTypes=Movie,Series,Episode" +
            "&SortBy=SortName&StartIndex=$start&Limit=$limit&Fields=${fields()}"

    fun segments(baseUrl: String, itemId: String): String =
        "${baseUrl.trimEnd('/')}/MediaSegments/${FormEncoding.encode(itemId)}"

    fun playbackInfo(baseUrl: String, itemId: String): String =
        "${baseUrl.trimEnd('/')}/Items/${FormEncoding.encode(itemId)}/PlaybackInfo"

    fun seriesSearch(
        baseUrl: String,
        userId: String,
        query: String,
        limit: Int = 200,
        start: Int = 0,
    ): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items" +
            "?SearchTerm=${FormEncoding.encode(query)}&Recursive=true" +
            "&IncludeItemTypes=Series&SortBy=SortName&StartIndex=$start&Limit=$limit&Fields=${fields()}"

    fun search(
        baseUrl: String,
        userId: String,
        query: String,
        limit: Int = 200,
        start: Int = 0,
    ): String =
        "${baseUrl.trimEnd('/')}/Users/${FormEncoding.encode(userId)}/Items" +
            "?SearchTerm=${FormEncoding.encode(query)}&Recursive=true" +
            "&IncludeItemTypes=Movie,Series,Episode&SortBy=SortName&StartIndex=$start&Limit=$limit&Fields=${fields()}"

    fun publicInfo(baseUrl: String): String = "${baseUrl.trimEnd('/')}/System/Info/Public"

    fun authenticate(baseUrl: String): String = "${baseUrl.trimEnd('/')}/Users/AuthenticateByName"

    private fun fields(): String = FormEncoding.encode(
        "Overview,Genres,RunTimeTicks,CommunityRating,OfficialRating,ChildCount,ProductionYear,PremiereDate,ImageTags,BackdropImageTags,SeriesName,SeriesId,ParentIndexNumber,IndexNumber,Status,ProviderIds",
    )

    private fun detailFields(): String = FormEncoding.encode(
        "Overview,Genres,RunTimeTicks,CommunityRating,OfficialRating,ChildCount,ProductionYear,PremiereDate,ImageTags,BackdropImageTags,People,MediaSources,Status,ProviderIds,SeriesName,SeriesId",
    )

    private fun personFields(): String = FormEncoding.encode(
        "Overview,PremiereDate,EndDate,ProductionLocations,PrimaryImageTag,ImageTags",
    )
}

enum class PlaybackReportKind { START, PROGRESS, STOP }

@Serializable
data class PlaybackReportBody(
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String? = null,
    @SerialName("PositionTicks") val positionTicks: Long,
    @SerialName("IsPaused") val isPaused: Boolean = false,
    @SerialName("PlayMethod") val playMethod: String = "DirectPlay",
    @SerialName("PlaySessionId") val playSessionId: String,
    @SerialName("EventName") val eventName: String? = null,
)

object JellyfinPlaybackReport {
    fun path(kind: PlaybackReportKind): String = when (kind) {
        PlaybackReportKind.START -> "Sessions/Playing"
        PlaybackReportKind.PROGRESS -> "Sessions/Playing/Progress"
        PlaybackReportKind.STOP -> "Sessions/Playing/Stopped"
    }

    fun body(
        itemId: String,
        mediaSourceId: String?,
        positionMs: Long,
        playSessionId: String,
        kind: PlaybackReportKind,
        paused: Boolean,
        directPlay: Boolean,
    ): String {
        val event = when {
            kind != PlaybackReportKind.PROGRESS -> null
            paused -> "Pause"
            else -> "TimeUpdate"
        }
        val payload = PlaybackReportBody(
            itemId = itemId,
            mediaSourceId = mediaSourceId,
            positionTicks = positionMs.coerceAtLeast(0) * 10_000,
            isPaused = paused,
            playMethod = if (directPlay) "DirectPlay" else "Transcode",
            playSessionId = playSessionId,
            eventName = event,
        )
        return NetSkyJson.json.encodeToString(payload)
    }
}
