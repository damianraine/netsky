package tv.netsky.core.whatsnew

/** HTTP fetch for discovery APIs (OkHttp in the app module). */
fun interface DiscoveryFetcher {
    suspend fun get(url: String): String?
}