package tv.netsky.core.thirdparty

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import tv.netsky.core.json.NetSkyJson

object Channel4Parser {
    private val json = NetSkyJson.json

    fun parseCategory(body: String): List<ThirdPartyShow> {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyList()
        val items = root["brands"]?.jsonObject?.get("items")?.jsonArray ?: return emptyList()
        return items.mapNotNull { parseBrand(it.jsonObject) }
    }

    private fun parseBrand(obj: JsonObject): ThirdPartyShow? {
        val slug = obj.string("websafeTitle") ?: return null
        val title = obj.string("labelText") ?: obj["expandedTile"]?.jsonObject?.string("title") ?: return null
        val summary = obj["expandedTile"]?.jsonObject?.string("summary")
        val imageLink = obj.string("imageLink")?.let { normalizeC4Image(it) }
        val href = obj.string("hrefLink") ?: "https://www.channel4.com/programmes/$slug"
        return ThirdPartyShow(
            provider = ThirdPartyProvider.CHANNEL4,
            id = slug,
            title = title.trim(),
            subtitle = summary?.trim()?.takeIf { it.isNotEmpty() },
            imageUrl = imageLink,
            webUrl = if (href.startsWith("http")) href else "https://www.channel4.com$href",
        )
    }

    private fun normalizeC4Image(template: String): String =
        template.replace("{&resize}", "").replace("&interpolation=progressive-bicubic", "")

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull
}

object Channel4Urls {
    fun category(slug: String, sort: String = "popular", offset: Int = 0): String =
        "https://www.channel4.com/categories/$slug?json=true&offset=$offset&sort=$sort"
}

class Channel4CatalogSource(private val fetcher: ThirdPartyFetcher) {
    suspend fun load(): ThirdPartyProviderCatalog {
        val rows = mutableListOf<ThirdPartyRow>()
        val popular = fetchCategory("drama", "popular") + fetchCategory("comedy", "popular")
        if (popular.isNotEmpty()) rows += ThirdPartyRow("Popular", popular.distinctBy { it.id }.take(24))
        listOf(
            maybeRow("Drama", fetchCategory("drama", "popular")),
            maybeRow("Comedy", fetchCategory("comedy", "popular")),
            maybeRow("Documentaries", fetchCategory("factual", "popular")),
            maybeRow("New & trending", fetchCategory("drama", "recently-added")),
            maybeRow("Kids", fetchCategory("kids", "popular")),
        ).filterNotNull().forEach { rows += it }
        return ThirdPartyProviderCatalog(
            provider = ThirdPartyProvider.CHANNEL4,
            available = rows.isNotEmpty(),
            rows = rows,
        )
    }

    private suspend fun fetchCategory(slug: String, sort: String): List<ThirdPartyShow> {
        val body = fetcher.get(Channel4Urls.category(slug, sort)) ?: return emptyList()
        return Channel4Parser.parseCategory(body).distinctBy { it.id }
    }

    private fun maybeRow(title: String, shows: List<ThirdPartyShow>): ThirdPartyRow? =
        shows.takeIf { it.isNotEmpty() }?.let { ThirdPartyRow(title, it) }
}