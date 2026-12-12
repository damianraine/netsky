package tv.netsky.core.plex

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import tv.netsky.core.json.NetSkyJson
import tv.netsky.core.model.CollectionKind
import tv.netsky.core.model.Library
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.net.FormEncoding

data class PlexLogin(val userId: String, val username: String, val token: String)

data class PlexResource(val name: String, val clientId: String, val uri: String)

object PlexUrls {
    fun signIn(): String = "https://plex.tv/users/sign_in.json"

    fun resources(): String = "https://plex.tv/api/v2/resources?includeHttps=1&includeRelay=0"

    fun identity(baseUrl: String): String = "${baseUrl.trimEnd('/')}/identity"

    fun sections(baseUrl: String): String = "${baseUrl.trimEnd('/')}/library/sections"

    fun page(baseUrl: String, sectionKey: String, type: Int, start: Int, size: Int): String =
        "${baseUrl.trimEnd('/')}/library/sections/${FormEncoding.encode(sectionKey)}/all" +
            "?type=$type&X-Plex-Container-Start=$start&X-Plex-Container-Size=$size"

    fun metadata(baseUrl: String, ratingKey: String): String =
        "${baseUrl.trimEnd('/')}/library/metadata/${FormEncoding.encode(ratingKey)}"

    fun children(baseUrl: String, ratingKey: String): String =
        "${baseUrl.trimEnd('/')}/library/metadata/${FormEncoding.encode(ratingKey)}/children"

    fun leaves(baseUrl: String, ratingKey: String): String =
        "${baseUrl.trimEnd('/')}/library/metadata/${FormEncoding.encode(ratingKey)}/allLeaves"

    fun onDeck(baseUrl: String): String = "${baseUrl.trimEnd('/')}/library/onDeck"

    fun recent(baseUrl: String): String = "${baseUrl.trimEnd('/')}/library/recentlyAdded"

    fun search(baseUrl: String, query: String): String =
        "${baseUrl.trimEnd('/')}/hubs/search?query=${FormEncoding.encode(query)}&limit=40"

    fun scrobble(baseUrl: String, ratingKey: String, played: Boolean): String {
        val action = if (played) "scrobble" else "unscrobble"
        val key = "/library/metadata/$ratingKey"
        return "${baseUrl.trimEnd('/')}/:/$action?identifier=com.plexapp.plugins.library&key=${FormEncoding.encode(key)}"
    }

    fun image(baseUrl: String, path: String?, token: String): String? {
        val raw = path?.takeIf { it.isNotBlank() } ?: return null
        val full = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else baseUrl.trimEnd('/') + raw
        val join = if (full.contains("?")) "&" else "?"
        return "$full${join}X-Plex-Token=${FormEncoding.encode(token)}"
    }

    fun stream(baseUrl: String, partKey: String, token: String): String {
        val full = if (partKey.startsWith("http")) partKey else baseUrl.trimEnd('/') + partKey
        val join = if (full.contains("?")) "&" else "?"
        return "$full${join}X-Plex-Token=${FormEncoding.encode(token)}"
    }
}

object PlexHeaders {
    fun signIn(deviceId: String): Map<String, String> = mapOf(
        "Accept" to "application/json",
        "X-Plex-Product" to "NetSky",
        "X-Plex-Version" to "1.7.18",
        "X-Plex-Client-Identifier" to deviceId,
        "X-Plex-Device" to "Android",
        "X-Plex-Platform" to "Android",
    )

    fun api(deviceId: String, token: String): Map<String, String> =
        signIn(deviceId) + mapOf("X-Plex-Token" to token, "Accept" to "application/json")

    fun signInBody(username: String, password: String): String =
        "user[login]=${FormEncoding.encode(username)}&user[password]=${FormEncoding.encode(password)}"
}

object PlexParsing {
    fun parseSignIn(raw: String): PlexLogin? {
        val user = root(raw)?.get("user") as? JsonObject ?: return null
        val token = text(user, "authToken") ?: return null
        val id = text(user, "id") ?: text(user, "uuid") ?: return null
        val name = text(user, "username") ?: text(user, "title") ?: text(user, "email") ?: "Plex"
        return PlexLogin(id, name, token)
    }

    fun parseResources(raw: String): List<PlexResource> {
        val array = try {
            NetSkyJson.json.parseToJsonElement(raw) as? JsonArray
        } catch (_: Exception) {
            null
        } ?: return emptyList()
        return array.mapNotNull { node ->
            val obj = node as? JsonObject ?: return@mapNotNull null
            val product = text(obj, "product").orEmpty()
            val provides = text(obj, "provides").orEmpty()
            val server = product.contains("Plex Media Server", ignoreCase = true) || provides.contains("server")
            if (!server) return@mapNotNull null
            val connections = obj["connections"] as? JsonArray ?: return@mapNotNull null
            val uri = connections.mapNotNull { it as? JsonObject }
                .sortedByDescending { bool(it, "local") }
                .firstNotNullOfOrNull { text(it, "uri") }
                ?: return@mapNotNull null
            PlexResource(
                name = text(obj, "name") ?: "Plex",
                clientId = text(obj, "clientIdentifier") ?: uri,
                uri = uri.trimEnd('/'),
            )
        }
    }

    fun machineId(raw: String): String? {
        val container = root(raw)?.get("MediaContainer") as? JsonObject ?: return null
        return text(container, "machineIdentifier")
    }

    fun sections(raw: String): List<Library> {
        val directory = containerArray(raw, "Directory")
        return directory.mapNotNull { obj ->
            val key = text(obj, "key") ?: return@mapNotNull null
            val type = text(obj, "type")
            val kind = when (type) {
                "movie" -> CollectionKind.MOVIES
                "show" -> CollectionKind.SHOWS
                "home" -> CollectionKind.HOME
                "photo", "artist" -> return@mapNotNull null
                else -> CollectionKind.MIXED
            }
            Library(id = key, name = text(obj, "title") ?: "Library", kind = kind)
        }
    }

    fun metadata(raw: String): List<MediaItem> = containerArray(raw, "Metadata").mapNotNull { item(it) }

    fun searchHits(raw: String): List<MediaItem> {
        val hubs = containerArray(raw, "Hub")
        if (hubs.isEmpty()) return metadata(raw)
        return hubs.flatMap { hub ->
            (hub["Metadata"] as? JsonArray).orEmpty().mapNotNull { node ->
                (node as? JsonObject)?.let { item(it) }
            }
        }
    }

    fun total(raw: String): Int {
        val container = root(raw)?.get("MediaContainer") as? JsonObject ?: return 0
        return number(container, "totalSize") ?: number(container, "size") ?: 0
    }

    private fun item(obj: JsonObject): MediaItem? {
        val id = text(obj, "ratingKey") ?: return null
        val type = when (text(obj, "type")) {
            "movie" -> MediaType.MOVIE
            "show" -> MediaType.SERIES
            "season" -> MediaType.SEASON
            "episode" -> MediaType.EPISODE
            else -> MediaType.OTHER
        }
        if (type == MediaType.OTHER) return null
        val title = text(obj, "title") ?: "Untitled"
        val genres = (obj["Genre"] as? JsonArray).orEmpty().mapNotNull { node ->
            text(node as? JsonObject ?: return@mapNotNull null, "tag")
        }
        val part = ((obj["Media"] as? JsonArray)?.firstOrNull() as? JsonObject)
            ?.let { (it["Part"] as? JsonArray)?.firstOrNull() as? JsonObject }
        val offset = number(obj, "viewOffset")?.toLong()
        val views = number(obj, "viewCount") ?: 0
        return MediaItem(
            id = id,
            title = title,
            type = type,
            overview = text(obj, "summary"),
            year = number(obj, "year"),
            runtimeMs = number(obj, "duration")?.toLong(),
            officialRating = text(obj, "contentRating"),
            genres = genres,
            primaryTag = text(obj, "thumb"),
            backdropTag = text(obj, "art"),
            seriesName = text(obj, "grandparentTitle"),
            seriesId = text(obj, "grandparentRatingKey"),
            seriesPrimaryTag = text(obj, "grandparentThumb"),
            seasonNumber = if (type == MediaType.SEASON) number(obj, "index") else number(obj, "parentIndex"),
            episodeNumber = if (type == MediaType.EPISODE) number(obj, "index") else null,
            parentId = text(obj, "parentRatingKey"),
            childCount = number(obj, "leafCount") ?: number(obj, "childCount"),
            resumePositionMs = offset?.takeIf { it > 0 },
            mediaSourceId = part?.let { text(it, "key") },
            artworkSeed = title.hashCode(),
            played = views > 0 && (offset == null || offset == 0L),
            favorite = bool(obj, "userRating") || text(obj, "userState") == "favorite",
        )
    }

    private fun containerArray(raw: String, name: String): List<JsonObject> {
        val container = root(raw)?.get("MediaContainer") as? JsonObject ?: return emptyList()
        val array = container[name] as? JsonArray ?: return emptyList()
        return array.mapNotNull { it as? JsonObject }
    }

    private fun root(raw: String): JsonObject? = try {
        NetSkyJson.json.parseToJsonElement(raw) as? JsonObject
    } catch (_: Exception) {
        null
    }

    private fun text(obj: JsonObject?, name: String): String? =
        (obj?.get(name) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun number(obj: JsonObject, name: String): Int? =
        (obj[name] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()

    private fun bool(obj: JsonObject, name: String): Boolean {
        val raw = (obj[name] as? JsonPrimitive)?.contentOrNull ?: return false
        return raw == "1" || raw.equals("true", ignoreCase = true)
    }
}
