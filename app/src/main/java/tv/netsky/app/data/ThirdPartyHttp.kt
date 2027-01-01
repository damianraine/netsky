package tv.netsky.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import tv.netsky.core.thirdparty.ThirdPartyFetcher

class OkHttpThirdPartyFetcher(private val http: OkHttpClient) : ThirdPartyFetcher {
    override suspend fun get(url: String, headers: Map<String, String>): String? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/html;q=0.9,*/*;q=0.8")
            .header("User-Agent", "NetSky/1.7 (Android TV; UK)")
            .apply { headers.forEach { (key, value) -> header(key, value) } }
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                response.body?.string()
            }
        }.getOrNull()
    }
}

object ItvxClientHeaders {
    val html = mapOf(
        "User-Agent" to "Mozilla/5.0 (Linux; Android 12; Android TV) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36",
        "Accept" to "text/html,application/xhtml+xml",
    )
    val search = mapOf(
        "User-Agent" to "ITVX/4.0 (Android TV)",
        "Accept" to "application/json",
    )
}