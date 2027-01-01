package tv.netsky.core.thirdparty

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import tv.netsky.core.json.NetSkyJson

object My5CoronaParser {
    private val json = NetSkyJson.json

    fun parseSearch(body: String): List<ThirdPartyShow> {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyList()
        val shows = root["shows"]?.jsonArray ?: return emptyList()
        return shows.mapNotNull { parseShow(it.jsonObject) }
    }

    private fun parseShow(obj: JsonObject): ThirdPartyShow? {
        val slug = obj.string("f_name") ?: return null
        val title = obj.string("title") ?: return null
        val desc = obj.string("s_desc")
        val imgUpd = obj.string("img_upd")?.toLongOrNull()
        val image = if (imgUpd != null) {
            "https://images2.channel5.com/showimages/${slug}/showimage_600x337.jpg?$imgUpd"
        } else {
            null
        }
        return ThirdPartyShow(
            provider = ThirdPartyProvider.MY5,
            id = slug,
            title = title.trim(),
            subtitle = desc?.trim()?.takeIf { it.isNotEmpty() },
            imageUrl = image,
            webUrl = "https://www.my5.tv/$slug",
        )
    }

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull
}

object My5CoronaUrls {
    private const val BASE = "https://corona.channel5.com"

    fun search(platform: String, genre: String? = null, offset: Int = 0, limit: Int = 40): String {
        val genrePart = genre?.let { "&genre=${java.net.URLEncoder.encode(it, Charsets.UTF_8)}" }.orEmpty()
        return "$BASE/shows/search.json?platform=$platform&friendly=1&query=&offset=$offset&limit=$limit$genrePart"
    }
}

class My5CoronaCatalogSource(
    private val fetcher: ThirdPartyFetcher,
    private val platform: String = "my5desktop",
) {
    suspend fun load(): ThirdPartyProviderCatalog {
        val rows = mutableListOf<ThirdPartyRow>()
        val featured = fetchGenre(null).take(20)
        if (featured.isNotEmpty()) rows += ThirdPartyRow("Highlights", featured)
        listOf(
            maybeRow("Drama", fetchGenre("Drama")),
            maybeRow("Documentaries", fetchGenre("Documentary")),
            maybeRow("Entertainment", fetchGenre("Entertainment")),
            maybeRow("Kids", fetchGenre("milkshake!")),
            maybeRow("Soaps", fetchGenre("Soap")),
        ).filterNotNull().forEach { rows += it }
        return ThirdPartyProviderCatalog(
            provider = ThirdPartyProvider.MY5,
            available = rows.isNotEmpty(),
            rows = rows,
        )
    }

    private suspend fun fetchGenre(genre: String?): List<ThirdPartyShow> {
        val body = fetcher.get(My5CoronaUrls.search(platform, genre)) ?: return emptyList()
        return My5CoronaParser.parseSearch(body).distinctBy { it.id }
    }

    private fun maybeRow(title: String, shows: List<ThirdPartyShow>): ThirdPartyRow? =
        shows.takeIf { it.isNotEmpty() }?.let { ThirdPartyRow(title, it) }
}