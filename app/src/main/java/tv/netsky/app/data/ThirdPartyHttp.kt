package tv.netsky.app.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import tv.netsky.core.thirdparty.ThirdPartyFetcher
import tv.netsky.core.thirdparty.ThirdPartyHttpResult

class OkHttpThirdPartyFetcher(private val http: OkHttpClient) : ThirdPartyFetcher {
    override suspend fun fetch(url: String, headers: Map<String, String>): ThirdPartyHttpResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/html;q=0.9,*/*;q=0.8")
            .header("User-Agent", "NetSky/1.7 (Android TV; UK)")
            .apply { headers.forEach { (key, value) -> header(key, value) } }
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response ->
                val code = response.code
                val body = response.body?.string()
                if (code !in 200..299) {
                    Log.w("NetSkyThirdParty", "${response.request.method} ${response.request.url} -> $code")
                }
                ThirdPartyHttpResult(code, body)
            }
        }.getOrElse { error ->
            Log.w("NetSkyThirdParty", "GET $url failed", error)
            ThirdPartyHttpResult(statusCode = -1, body = error.message)
        }
    }
}