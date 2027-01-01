package tv.netsky.core.thirdparty

/** HTTP fetch used by catalogue sources (implemented in the app module with OkHttp). */
fun interface ThirdPartyFetcher {
    suspend fun get(url: String, headers: Map<String, String>): String?
}

suspend fun ThirdPartyFetcher.get(url: String): String? = get(url, emptyMap())