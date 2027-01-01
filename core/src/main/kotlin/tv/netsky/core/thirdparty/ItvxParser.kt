package tv.netsky.core.thirdparty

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
        return results.mapNotNull { element ->
            val wrapper = element.jsonObject
            val data = wrapper["data"]?.jsonObject ?: wrapper
            parseSearchData(data, wrapper.string("entityType"))
        }
    }

    fun parseHubProgrammes(body: String): List<ThirdPartyShow> {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyList()
        val embedded = root["_embedded"]?.jsonObject ?: return emptyList()
        val programmes = embedded["programmes"]?.jsonArray
            ?: embedded["programme"]?.jsonArray
            ?: return emptyList()
        return programmes.mapNotNull { parseHubProgramme(it.jsonObject) }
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
            sliceObj["content"]?.jsonObject?.let { content ->
                content["items"]?.jsonArray?.let { arr ->
                    shows += arr.mapNotNull { parseProgrammeTile(it.jsonObject) }
                }
            }
        }
        pageProps["content"]?.jsonObject?.let { content ->
            content["items"]?.jsonArray?.let { arr ->
                shows += arr.mapNotNull { parseProgrammeTile(it.jsonObject) }
            }
            content["slices"]?.jsonArray?.forEach { slice ->
                slice.jsonObject["items"]?.jsonArray?.let { arr ->
                    shows += arr.mapNotNull { parseProgrammeTile(it.jsonObject) }
                }
            }
        }
        return shows.distinctBy { it.id }
    }

    private fun parseSearchData(data: JsonObject, entityType: String?): ThirdPartyShow? {
        val title = data.string("programmeTitle")
            ?: data.string("specialTitle")
            ?: data.string("filmTitle")
            ?: data.string("title")
            ?: data.string("name")
            ?: return null
        val encoded = data["legacyId"]?.jsonObject?.string("apiEncoded")
            ?: data.string("ccid")
            ?: data.string("id")
            ?: return null
        val slug = data.string("slug") ?: slugify(title)
        val webUrl = data.string("url")
            ?: data.string("watchUrl")
            ?: "https://www.itv.com/watch/$slug/$encoded"
        val image = data.string("imageUrl")
            ?: data["image"]?.jsonObject?.string("url")
            ?: data.string("tileImage")
        return ThirdPartyShow(
            provider = ThirdPartyProvider.ITV,
            id = encoded,
            title = title.trim(),
            subtitle = data.string("synopsis")?.trim()?.takeIf { it.isNotEmpty() }
                ?: entityType?.trim()?.takeIf { it.isNotEmpty() },
            imageUrl = image,
            webUrl = if (webUrl.startsWith("http")) webUrl else "https://www.itv.com$webUrl",
        )
    }

    private fun parseHubProgramme(obj: JsonObject): ThirdPartyShow? {
        val title = obj.string("title") ?: obj.string("name") ?: return null
        val encoded = obj.string("programmeId")
            ?: obj.string("encodedProgrammeId")
            ?: obj["legacyId"]?.jsonObject?.string("apiEncoded")
            ?: obj.string("ccid")
            ?: return null
        val slug = obj.string("slug") ?: slugify(title)
        val image = obj.string("imageUrl")
            ?: obj["image"]?.jsonObject?.string("href")
            ?: obj["image"]?.jsonObject?.string("url")
        val path = obj.string("href") ?: "/watch/$slug/$encoded"
        return ThirdPartyShow(
            provider = ThirdPartyProvider.ITV,
            id = encoded,
            title = title.trim(),
            subtitle = obj.string("synopsis")?.trim()?.takeIf { it.isNotEmpty() },
            imageUrl = image,
            webUrl = if (path.startsWith("http")) path else "https://www.itv.com$path",
        )
    }

    private fun parseProgrammeTile(obj: JsonObject): ThirdPartyShow? {
        val nested = obj["programme"]?.jsonObject ?: obj["brand"]?.jsonObject ?: obj
        return parseHubProgramme(nested).let { show ->
            if (show != null) return show
            parseSearchData(nested, null)
        }
    }

    private fun slugify(title: String): String =
        title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim { it == '-' }

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull
}

object ItvxUrls {
    private const val HUB = "https://hubsvc.itvcloud.zone/platform/itvonline"

    fun hubProgrammes(platform: String, category: String? = null, size: Int = 24): String {
        val cat = category?.let { "&category=$it" }.orEmpty()
        return "$HUB/$platform/programmes?sortBy=mostrecent&broadcaster=itv&features=hls,aes$cat&size=$size"
    }

    fun search(query: String, platform: String = "ctv", size: Int = 24): String {
        val q = java.net.URLEncoder.encode(query, Charsets.UTF_8)
        return "https://textsearch.prd.oasvc.itv.com/search?" +
            "query=$q&broadcaster=ITV&platform=$platform&onlyFree=false" +
            "&featureSet=hls,aes,progressive,hd&size=$size"
    }

    fun categoryPath(segment: String): String =
        "https://www.itv.com/watch/categories/$segment/all"
}

object ItvxHeaders {
    fun hub(platform: String): Map<String, String> = mapOf(
        "Accept" to "application/vnd.itv.hubsvc.programme.v3+hal+json",
        "User-Agent" to if (platform == "ctv") "ITVX/4.0 (Android TV)" else "ITVX/4.0 (Android)",
    )

    fun search(platform: String): Map<String, String> = mapOf(
        "Accept" to "application/json",
        "User-Agent" to if (platform == "ctv") "ITVX/4.0 (Android TV)" else "ITVX/4.0 (Android)",
    )

    val html = mapOf(
        "User-Agent" to "Mozilla/5.0 (Linux; Android 12; Android TV) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36",
        "Accept" to "text/html,application/xhtml+xml",
    )
}

class ItvxCatalogSource(
    private val fetcher: ThirdPartyFetcher,
    private val platform: String,
    private val log: ThirdPartyLog = {},
) {
    suspend fun load(): ThirdPartyProviderCatalog {
        val rows = mutableListOf<ThirdPartyRow>()
        var lastNote: String? = null

        val hubFeatured = fetchHub(ItvxUrls.hubProgrammes(platform), "hub featured")
        if (hubFeatured.isNotEmpty()) rows += ThirdPartyRow("Featured on ITVX", hubFeatured.take(20))

        val hubDrama = fetchHub(ItvxUrls.hubProgrammes(platform, "drama"), "hub drama")
        val hubComedy = fetchHub(ItvxUrls.hubProgrammes(platform, "comedy"), "hub comedy")
        val hubFactual = fetchHub(ItvxUrls.hubProgrammes(platform, "factual"), "hub factual")
        val hubKids = fetchHub(ItvxUrls.hubProgrammes(platform, "children"), "hub kids")

        listOf(
            hubDrama to "Drama",
            hubComedy to "Comedy",
            hubFactual to "Documentaries",
            hubKids to "Kids",
        ).forEach { (shows, title) ->
            if (shows.isNotEmpty()) rows += ThirdPartyRow(title, shows)
        }

        if (rows.isEmpty()) {
            val queries = listOf("coronation", "drama", "comedy", "documentary")
            for (query in queries) {
                val search = fetchSearch(ItvxUrls.search(query, platform))
                if (search.isNotEmpty()) {
                    rows += ThirdPartyRow("Popular on ITVX", search)
                    break
                }
            }
            if (rows.isEmpty()) lastNote = "Text search returned no programmes"
        }

        if (rows.isEmpty()) {
            val segments = listOf("drama", "comedy", "factual", "children")
            for (segment in segments) {
                val scraped = fetchHtml(ItvxUrls.categoryPath(segment), "category $segment")
                if (scraped.isNotEmpty()) {
                    rows += ThirdPartyRow("Featured on ITVX", scraped.take(20))
                    break
                }
            }
            if (rows.isEmpty()) lastNote = (lastNote ?: "") + " · category HTML scrape empty"
        }

        return ThirdPartyProviderCatalog(
            provider = ThirdPartyProvider.ITV,
            available = rows.isNotEmpty(),
            rows = rows,
            errorMessage = if (rows.isEmpty()) lastNote?.trim()?.trimStart('·', ' ') ?: "ITVX catalogue could not be loaded." else null,
        )
    }

    private suspend fun fetchHub(url: String, label: String): List<ThirdPartyShow> {
        val result = fetcher.fetch(url, ItvxHeaders.hub(platform))
        log("ITVX $label GET $url -> HTTP ${result.statusCode}")
        if (!result.success || result.body == null) return emptyList()
        return ItvxParser.parseHubProgrammes(result.body).distinctBy { it.id }
    }

    private suspend fun fetchSearch(url: String): List<ThirdPartyShow> {
        val result = fetcher.fetch(url, ItvxHeaders.search(platform))
        log("ITVX search GET $url -> HTTP ${result.statusCode}")
        if (!result.success || result.body == null) return emptyList()
        val parsed = ItvxParser.parseSearch(result.body)
        if (parsed.isEmpty()) log("ITVX search parse produced 0 programmes")
        return parsed.distinctBy { it.id }
    }

    private suspend fun fetchHtml(url: String, label: String): List<ThirdPartyShow> {
        val result = fetcher.fetch(url, ItvxHeaders.html)
        log("ITVX $label GET $url -> HTTP ${result.statusCode}")
        if (!result.success || result.body == null) return emptyList()
        return ItvxParser.parseNextData(result.body).distinctBy { it.id }
    }
}