package tv.netsky.core.thirdparty

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import tv.netsky.core.json.NetSkyJson

object BbcIblParser {
    private val json = NetSkyJson.json

    fun parseHighlights(body: String): List<ThirdPartyShow> {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyList()
        if (root.containsKey("error")) return emptyList()
        val programmes = root["programmes"]?.jsonArray
            ?: root["episodes"]?.jsonArray
            ?: root["highlights"]?.jsonArray
            ?: return emptyList()
        return programmes.mapNotNull { parseProgramme(it.jsonObject) }
    }

    fun errorSummary(body: String): String? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val err = root["error"]?.jsonObject ?: return null
        return err.string("details") ?: err.string("message") ?: err.string("http_response_code")
    }

    private fun parseProgramme(obj: JsonObject): ThirdPartyShow? {
        val pid = obj.string("pid") ?: obj.string("id") ?: return null
        val title = obj.string("title")
            ?: obj.string("editorial_title")
            ?: obj["titles"]?.jsonObject?.string("primary")
            ?: obj.string("subtitle")
            ?: return null
        val subtitle = obj["synopses"]?.jsonObject?.string("medium")
            ?: obj["synopses"]?.jsonObject?.string("small")
            ?: obj.string("synopsis")
        val image = programmeImage(obj)
        val web = obj.string("url")
            ?: "https://www.bbc.co.uk/iplayer/episodes/$pid"
        return ThirdPartyShow(
            provider = ThirdPartyProvider.BBC,
            id = pid,
            title = title.trim(),
            subtitle = subtitle?.trim()?.takeIf { it.isNotEmpty() },
            imageUrl = image,
            webUrl = if (web.startsWith("http")) web else "https://www.bbc.co.uk$web",
        )
    }

    private fun programmeImage(obj: JsonObject): String? {
        obj["images"]?.jsonObject?.pickImageUrl()?.let { return normalizeBbcImage(it) }
        obj["image"]?.jsonObject?.pickImageUrl()?.let { return normalizeBbcImage(it) }
        obj.string("image_url")?.let { return normalizeBbcImage(it) }
        return null
    }

    private fun JsonObject.pickImageUrl(): String? =
        string("standard") ?: string("promotional") ?: string("portrait") ?: string("thumbnail")

    fun normalizeBbcImage(url: String): String =
        url
            .replace("{recipe}", "480x270")
            .replace("{width}", "480")
            .replace("{height}", "270")

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull
}

object BbcIblUrls {
    private const val BASE = "https://ibl.api.bbci.co.uk/ibl/v1"

    fun homeHighlights(rights: String = "tv") =
        "$BASE/home/highlights?lang=en&rights=$rights&availability=available"

    fun categoryHighlights(category: String, rights: String = "tv") =
        "$BASE/categories/$category/highlights?lang=en&rights=$rights&availability=available"

    fun groupEpisodes(groupId: String, rights: String = "tv") =
        "$BASE/groups/$groupId/episodes?lang=en&rights=$rights&availability=available"

    fun atozProgrammes(letter: String, rights: String = "tv") =
        "$BASE/atoz/${letter.lowercase()}/programmes?lang=en&rights=$rights&availability=available"
}

object BbcIblHeaders {
    fun json(tvDevice: Boolean): Map<String, String> = mapOf(
        "Accept" to "application/json",
        "User-Agent" to if (tvDevice) {
            "BBCiPlayer/3.0.0 (Android; Android TV)"
        } else {
            "BBCiPlayer/3.0.0 (Android; Mobile)"
        },
    )
}

class BbcIblCatalogSource(
    private val fetcher: ThirdPartyFetcher,
    private val tvDevice: Boolean,
    private val log: ThirdPartyLog = {},
) {
    suspend fun load(): ThirdPartyProviderCatalog {
        val headers = BbcIblHeaders.json(tvDevice)
        val rightsOrder = if (tvDevice) listOf("tv", "mobile") else listOf("mobile", "tv")
        var lastNote: String? = null
        val rows = mutableListOf<ThirdPartyRow>()

        for (rights in rightsOrder) {
            val featured = fetchShows(BbcIblUrls.homeHighlights(rights), headers)
            if (featured.isNotEmpty()) {
                rows += ThirdPartyRow("Featured on iPlayer", featured)
                lastNote = null
                break
            }
            lastNote = "Home highlights empty (rights=$rights)"
        }

        if (rows.isEmpty()) {
            val group = fetchShows(BbcIblUrls.groupEpisodes("most-popular", rightsOrder.first()), headers)
            if (group.isNotEmpty()) rows += ThirdPartyRow("Featured on iPlayer", group)
        }

        val rights = rightsOrder.first()
        listOf(
            "drama" to "Drama",
            "comedy" to "Comedy",
            "factual" to "Documentaries",
            "childrens" to "Kids",
        ).forEach { (slug, title) ->
            val picked = fetchShows(BbcIblUrls.categoryHighlights(slug, rights), headers)
            if (picked.isNotEmpty()) rows += ThirdPartyRow(title, picked)
        }

        if (rows.isEmpty()) {
            val atoz = fetchShows(BbcIblUrls.atozProgrammes("a", rights), headers)
            if (atoz.isNotEmpty()) rows += ThirdPartyRow("A–Z on iPlayer", atoz.take(24))
        }

        return ThirdPartyProviderCatalog(
            provider = ThirdPartyProvider.BBC,
            available = rows.isNotEmpty(),
            rows = rows,
            errorMessage = if (rows.isEmpty()) lastNote ?: "BBC iPlayer catalogue could not be loaded." else null,
        )
    }

    private suspend fun fetchShows(url: String, headers: Map<String, String>): List<ThirdPartyShow> {
        val result = fetcher.fetch(url, headers)
        log("BBC GET $url -> HTTP ${result.statusCode}")
        val body = result.body
        if (!result.success || body == null) {
            if (!body.isNullOrBlank()) {
                BbcIblParser.errorSummary(body)?.let { log("BBC error: $it") }
            }
            return emptyList()
        }
        val parsed = BbcIblParser.parseHighlights(body)
        if (parsed.isEmpty()) {
            BbcIblParser.errorSummary(body)?.let { log("BBC parse skip: $it") }
                ?: log("BBC parse produced 0 programmes from ${body.length} bytes")
        }
        return parsed.distinctBy { it.id }
    }
}