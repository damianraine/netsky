package tv.netsky.core.thirdparty

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import tv.netsky.core.json.NetSkyJson

object ItvxParser {
    private val json = NetSkyJson.json

    fun parseSearch(body: String): List<ThirdPartyShow> {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyList()
        val results = root["results"]?.jsonArray ?: root["data"]?.jsonArray ?: return emptyList()
        return results.mapNotNull { parseSearchHit(it.jsonObject) }
    }

    fun parseNextData(html: String): List<ThirdPartyShow> {
        val marker = "<script id=\"__NEXT_DATA__\" type=\"application/json\">"
        val start = html.indexOf(marker)
        if (start < 0) return emptyList()
        val jsonStart = start + marker.length
        val end = html.indexOf("</script>", jsonStart)
        if (end < 0) return emptyList()
        val payload = html.substring(jsonStart, end)
        val root = runCatching { json.parseToJsonElement(payload).jsonObject }.getOrNull() ?: return emptyList()
        val pageProps = root["props"]?.jsonObject?.get("pageProps")?.jsonObject ?: return emptyList()
        return extractShowsFromPageProps(pageProps)
    }

    private fun extractShowsFromPageProps(pageProps: JsonObject): List<ThirdPartyShow> {
        val shows = mutableListOf<ThirdPartyShow>()
        pageProps["programmes"]?.jsonArray?.let { arr ->
            shows += arr.mapNotNull { parseProgrammeTile(it.jsonObject) }
        }
        pageProps["tiles"]?.jsonArray?.let { arr ->
            shows += arr.mapNotNull { parseProgrammeTile(it.jsonObject) }
        }
        pageProps["slices"]?.jsonArray?.forEach { slice ->
            val sliceObj = slice.jsonObject
            sliceObj["tiles"]?.jsonArray?.let { arr ->
                shows += arr.mapNotNull { parseProgrammeTile(it.jsonObject) }
            }
            sliceObj["items"]?.jsonArray?.let { arr ->
                shows += arr.mapNotNull { parseProgrammeTile(it.jsonObject) }
            }
        }
        pageProps["content"]?.jsonObject?.let { content ->
            content["items"]?.jsonArray?.let { arr ->
                shows += arr.mapNotNull { parseProgrammeTile(it.jsonObject) }
            }
        }
        return shows.distinctBy { it.id }
    }

    private fun parseSearchHit(obj: JsonObject): ThirdPartyShow? {
        val title = obj.string("title") ?: obj.string("name") ?: return null
        val encoded = obj["legacyId"]?.jsonObject?.string("apiEncoded")
            ?: obj.string("ccid")
            ?: obj.string("id")
            ?: return null
        val slug = slugify(title)
        val webUrl = obj.string("url")
            ?: obj.string("watchUrl")
            ?: "https://www.itv.com/watch/$slug/$encoded"
        val image = obj.string("imageUrl")
            ?: obj["image"]?.jsonObject?.string("url")
            ?: obj.string("tileImage")
        return ThirdPartyShow(
            provider = ThirdPartyProvider.ITV,
            id = encoded,
            title = title.trim(),
            subtitle = obj.string("synopsis")?.trim()?.takeIf { it.isNotEmpty() },
            imageUrl = image,
            webUrl = if (webUrl.startsWith("http")) webUrl else "https://www.itv.com$webUrl",
        )
    }

    private fun parseProgrammeTile(obj: JsonObject): ThirdPartyShow? {
        val nested = obj["programme"]?.jsonObject ?: obj["brand"]?.jsonObject ?: obj
        val title = nested.string("title") ?: nested.string("name") ?: obj.string("title") ?: return null
        val encoded = nested["encodedProgrammeId"]?.jsonPrimitive?.contentOrNull
            ?: nested["legacyId"]?.jsonObject?.string("apiEncoded")
            ?: nested.string("programmeId")
            ?: obj.string("encodedId")
            ?: return null
        val slug = nested.string("slug") ?: slugify(title)
        val image = nested.string("imageUrl")
            ?: nested["image"]?.jsonObject?.string("href")
            ?: obj.string("imageUrl")
        val path = nested.string("href") ?: "/watch/$slug/$encoded"
        return ThirdPartyShow(
            provider = ThirdPartyProvider.ITV,
            id = encoded,
            title = title.trim(),
            subtitle = nested.string("synopsis")?.trim()?.takeIf { it.isNotEmpty() },
            imageUrl = image,
            webUrl = if (path.startsWith("http")) path else "https://www.itv.com$path",
        )
    }

    private fun slugify(title: String): String =
        title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim { it == '-' }

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull
}

object ItvxUrls {
    fun search(query: String, platform: String = "ctv"): String =
        "https://textsearch.prd.oasvc.itv.com/search?" +
            "query=${java.net.URLEncoder.encode(query, Charsets.UTF_8)}" +
            "&broadcaster=ITV&platform=$platform&onlyFree=false"

    fun categoryPath(segment: String): String =
        "https://www.itv.com/watch/categories/$segment/all"
}

class ItvxCatalogSource(
    private val fetcher: ThirdPartyFetcher,
    private val htmlHeaders: Map<String, String>,
    private val searchHeaders: Map<String, String>,
) {
    suspend fun load(): ThirdPartyProviderCatalog {
        val rows = mutableListOf<ThirdPartyRow>()
        val drama = fetchCategory("drama")
        val comedy = fetchCategory("comedy")
        val factual = fetchCategory("factual")
        val kids = fetchCategory("children")
        val featured = (drama + comedy).distinctBy { it.id }.take(20)
        if (featured.isNotEmpty()) rows += ThirdPartyRow("Featured on ITVX", featured)
        listOf(
            maybeRow("Drama", drama),
            maybeRow("Comedy", comedy),
            maybeRow("Documentaries", factual),
            maybeRow("Kids", kids),
        ).filterNotNull().forEach { rows += it }
        if (rows.isEmpty()) {
            val search = searchShows("the")
            if (search.isNotEmpty()) rows += ThirdPartyRow("Popular on ITVX", search)
        }
        return ThirdPartyProviderCatalog(
            provider = ThirdPartyProvider.ITV,
            available = rows.isNotEmpty(),
            rows = rows,
        )
    }

    private suspend fun fetchCategory(segment: String): List<ThirdPartyShow> {
        val html = fetcher.get(ItvxUrls.categoryPath(segment), htmlHeaders) ?: return emptyList()
        return ItvxParser.parseNextData(html)
    }

    private suspend fun searchShows(seed: String): List<ThirdPartyShow> {
        val body = fetcher.get(ItvxUrls.search(seed), searchHeaders) ?: return emptyList()
        return ItvxParser.parseSearch(body).distinctBy { it.id }
    }

    private fun maybeRow(title: String, shows: List<ThirdPartyShow>): ThirdPartyRow? =
        shows.takeIf { it.isNotEmpty() }?.let { ThirdPartyRow(title, it) }
}