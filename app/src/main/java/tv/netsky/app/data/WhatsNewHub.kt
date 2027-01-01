package tv.netsky.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tv.netsky.core.model.MediaItem
import tv.netsky.core.whatsnew.DiscoveryFetcher
import tv.netsky.core.whatsnew.Jellyseerr
import tv.netsky.core.whatsnew.LibraryMatcher
import tv.netsky.core.whatsnew.MediaRequestResult
import tv.netsky.core.whatsnew.PreviewDetail
import tv.netsky.core.whatsnew.PreviewItem
import tv.netsky.core.whatsnew.WhatsNewService
import tv.netsky.core.whatsnew.WhatsNewSnapshot

class WhatsNewHub(
    private val scope: CoroutineScope,
    http: OkHttpClient,
    private val settings: SettingsStore,
    private val catalog: CatalogHub,
    private val buildConfigTmdbKey: String,
) {
    private val fetcher = OkHttpDiscoveryFetcher(http)
    private val service = WhatsNewService(fetcher)

    private val _snapshot = MutableStateFlow<WhatsNewSnapshot?>(null)
    val snapshot: StateFlow<WhatsNewSnapshot?> = _snapshot.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private var started = false

    fun effectiveTmdbKey(settingsKey: String): String =
        settingsKey.trim().ifBlank { buildConfigTmdbKey.trim() }

    fun warm() {
        if (started) return
        started = true
        refresh(force = false)
    }

    fun refresh(force: Boolean = false) {
        scope.launch {
            _loading.value = true
            val key = effectiveTmdbKey(settings.settings.value.whatsNew.tmdbApiKeyOverride)
            val movies = catalog.movies.value
            val shows = catalog.shows.value
            runCatching { service.snapshot(key, movies, shows, force) }
                .getOrNull()
                ?.let { _snapshot.value = it }
            _loading.value = false
        }
    }

    suspend fun loadDetail(item: PreviewItem, movies: List<MediaItem>, shows: List<MediaItem>): PreviewDetail? {
        val key = effectiveTmdbKey(settings.settings.value.whatsNew.tmdbApiKeyOverride)
        val detail = service.loadDetail(key, item) ?: return null
        val matched = LibraryMatcher.applyMatch(detail.item, LibraryMatcher.buildIndex(movies, shows))
        return detail.copy(item = matched, inLibrary = matched.inLibrary, libraryItemId = matched.libraryItemId)
    }

    suspend fun submitRequest(movie: Boolean, tmdbId: Int, seasons: List<Int> = emptyList()): MediaRequestResult {
        val cfg = settings.settings.value.whatsNew
        val base = cfg.jellyseerrUrl.trim()
        val apiKey = cfg.jellyseerrApiKey.trim()
        if (base.isBlank() || apiKey.isBlank()) {
            return MediaRequestResult(false, null, "Jellyseerr is not configured.")
        }
        val body = Jellyseerr.buildRequestBody(movie, tmdbId, seasons)
        val request = Request.Builder()
            .url(Jellyseerr.requestUrl(base))
            .header("X-Api-Key", apiKey)
            .header("Content-Type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        val raw = fetcher.execute(request) ?: return MediaRequestResult(false, null, "Request failed")
        return Jellyseerr.parseRequestResponse(raw)
    }

    suspend fun requestStatus(movie: Boolean, tmdbId: Int): String? {
        val cfg = settings.settings.value.whatsNew
        val base = cfg.jellyseerrUrl.trim()
        val apiKey = cfg.jellyseerrApiKey.trim()
        if (base.isBlank() || apiKey.isBlank()) return null
        val url = Jellyseerr.statusUrl(base, tmdbId, movie)
        val raw = fetcher.get(url, mapOf("X-Api-Key" to apiKey)) ?: return null
        return Jellyseerr.parseMediaStatus(raw)
    }
}

class OkHttpDiscoveryFetcher(private val http: OkHttpClient) : DiscoveryFetcher {
    override suspend fun get(url: String): String? = get(url, emptyMap())

    suspend fun get(url: String, headers: Map<String, String>): String? =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "NetSky/1.7 (Android TV; UK)")
                .apply { headers.forEach { (k, v) -> header(k, v) } }
                .get()
                .build()
            execute(request)
        }

    suspend fun execute(request: Request): String? = withContext(Dispatchers.IO) {
        runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                response.body?.string()
            }
        }.getOrNull()
    }
}