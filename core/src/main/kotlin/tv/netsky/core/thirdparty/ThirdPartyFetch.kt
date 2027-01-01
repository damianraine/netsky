package tv.netsky.core.thirdparty

/** HTTP fetch used by catalogue sources (implemented in the app module with OkHttp). */
fun interface ThirdPartyFetcher {
    suspend fun fetch(url: String, headers: Map<String, String>): ThirdPartyHttpResult
}

data class ThirdPartyHttpResult(
    val statusCode: Int,
    val body: String?,
) {
    val success: Boolean get() = statusCode in 200..299 && !body.isNullOrBlank()
}

suspend fun ThirdPartyFetcher.get(url: String, headers: Map<String, String> = emptyMap()): String? {
    val result = fetch(url, headers)
    return result.body.takeIf { result.statusCode in 200..299 }
}

typealias ThirdPartyLog = (String) -> Unit