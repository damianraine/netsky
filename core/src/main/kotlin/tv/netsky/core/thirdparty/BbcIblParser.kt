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
        val programmes = root["programmes"]?.jsonArray ?: return emptyList()
        return programmes.mapNotNull { parseProgramme(it.jsonObject) }
    }

    private fun parseProgramme(obj: JsonObject): ThirdPartyShow? {
        val pid = obj.string("pid") ?: return null
        val title = obj.string("title")
            ?: obj.string("editorial_title")
            ?: obj.string("subtitle")
            ?: return null
        val subtitle = obj["synopses"]?.jsonObject?.string("medium")
            ?: obj["synopses"]?.jsonObject?.string("small")
        val image = programmeImage(obj)
        return ThirdPartyShow(
            provider = ThirdPartyProvider.BBC,
            id = pid,
            title = title.trim(),
            subtitle = subtitle?.trim()?.takeIf { it.isNotEmpty() },
            imageUrl = image,
            webUrl = "https://www.bbc.co.uk/iplayer/episodes/$pid",
        )
    }

    private fun programmeImage(obj: JsonObject): String? {
        obj["images"]?.jsonObject?.string("standard")?.let { return normalizeBbcImage(it) }
        obj["image"]?.jsonObject?.string("standard")?.let { return normalizeBbcImage(it) }
        return null
    }

    private fun normalizeBbcImage(url: String): String =
        url.replace("{recipe}", "480x270").replace("{width}", "480").replace("{height}", "270")

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull
}

object BbcIblUrls {
    private const val BASE = "https://ibl.api.bbci.co.uk/ibl/v1"

    fun homeHighlights(rights: String = "tv") =
        "$BASE/home/highlights?rights=$rights&availability=available&lang=en"

    fun categoryHighlights(category: String, rights: String = "tv") =
        "$BASE/categories/$category/highlights?rights=$rights&availability=available&lang=en"
}

class BbcIblCatalogSource(private val fetcher: ThirdPartyFetcher) {
    suspend fun load(): ThirdPartyProviderCatalog {
        val rows = mutableListOf<ThirdPartyRow>()
        val featured = fetchShows(BbcIblUrls.homeHighlights())
        if (featured.isNotEmpty()) rows += ThirdPartyRow("Featured on iPlayer", featured)
        val drama = fetchShows(BbcIblUrls.categoryHighlights("drama"))
        if (drama.isNotEmpty()) rows += ThirdPartyRow("Drama", drama)
        val comedy = fetchShows(BbcIblUrls.categoryHighlights("comedy"))
        if (comedy.isNotEmpty()) rows += ThirdPartyRow("Comedy", comedy)
        val factual = fetchShows(BbcIblUrls.categoryHighlights("factual"))
        if (factual.isNotEmpty()) rows += ThirdPartyRow("Documentaries", factual)
        val kids = fetchShows(BbcIblUrls.categoryHighlights("childrens"))
        if (kids.isNotEmpty()) rows += ThirdPartyRow("Kids", kids)
        return ThirdPartyProviderCatalog(
            provider = ThirdPartyProvider.BBC,
            available = rows.isNotEmpty(),
            rows = rows,
        )
    }

    private suspend fun fetchShows(url: String): List<ThirdPartyShow> {
        val body = fetcher.get(url) ?: return emptyList()
        return BbcIblParser.parseHighlights(body).distinctBy { it.id }
    }
}