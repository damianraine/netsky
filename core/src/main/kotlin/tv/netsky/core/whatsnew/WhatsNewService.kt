package tv.netsky.core.whatsnew

import tv.netsky.core.model.MediaItem

class WhatsNewService(
    private val fetcher: DiscoveryFetcher,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private var cached: WhatsNewSnapshot? = null

    companion object {
        const val CACHE_MS = 4 * 60 * 60 * 1000L
    }

    suspend fun snapshot(
        apiKey: String,
        movies: List<MediaItem>,
        shows: List<MediaItem>,
        force: Boolean = false,
    ): WhatsNewSnapshot {
        val existing = cached
        if (!force && existing != null && now() - existing.fetchedAtMs < CACHE_MS) {
            return applyLibrary(existing, movies, shows)
        }
        val fresh = load(apiKey)
        cached = fresh
        return applyLibrary(fresh, movies, shows)
    }

    suspend fun loadDetail(apiKey: String, item: PreviewItem): PreviewDetail? {
        val id = item.tmdbId ?: return null
        if (apiKey.isBlank()) return null
        val url = when (item.kind) {
            PreviewKind.MOVIE -> TmdbUrls.withApiKey(TmdbUrls.movieDetail(id), apiKey)
            PreviewKind.TV -> TmdbUrls.withApiKey(TmdbUrls.tvDetail(id), apiKey)
        }
        val raw = fetcher.get(url) ?: return null
        val detail = when (item.kind) {
            PreviewKind.MOVIE -> TmdbParser.parseMovieDetail(raw)
            PreviewKind.TV -> TmdbParser.parseTvDetail(raw)
        } ?: return null
        return detail.copy(
            item = item.copy(
                overview = detail.overview,
                genres = detail.genres,
                rating = detail.rating,
                runtimeMinutes = detail.runtimeMinutes,
                seasonCount = detail.seasonCount,
                releaseLabel = detail.releaseLabel,
            ),
        )
    }

    private suspend fun load(apiKey: String): WhatsNewSnapshot {
        val tmdbAvailable = apiKey.isNotBlank()
        val rows = mutableListOf<PreviewRow>()

        if (tmdbAvailable) {
            val trendingMovies = fetchTmdb(TmdbUrls.trendingMovies(), apiKey, movie = true)
            val trendingTv = fetchTmdb(TmdbUrls.trendingTv(), apiKey, movie = false)
            val cinemas = fetchTmdb(TmdbUrls.nowPlaying(), apiKey, movie = true)
            val upcoming = fetchTmdb(TmdbUrls.upcoming(), apiKey, movie = true)
            val newTv = fetchTmdb(TmdbUrls.tvPopular(), apiKey, movie = false)
            val onAir = fetchTmdb(TmdbUrls.tvOnTheAir(), apiKey, movie = false)
            if (trendingMovies.isNotEmpty() || trendingTv.isNotEmpty()) {
                rows += PreviewRow("trending-week", "Trending this week", trendingMovies + trendingTv)
            }
            if (cinemas.isNotEmpty()) rows += PreviewRow("cinemas", "In cinemas now", cinemas)
            if (upcoming.isNotEmpty()) rows += PreviewRow("upcoming", "Coming soon", upcoming)
            if (newTv.isNotEmpty()) rows += PreviewRow("new-tv", "New TV series", newTv)
            if (onAir.isNotEmpty()) rows += PreviewRow("on-air", "Returning / on air", onAir)
        }

        val ukSchedule = fetcher.get("https://api.tvmaze.com/schedule?country=GB")?.let { TvmazeParser.parseSchedule(it) }.orEmpty()
        val usSchedule = fetcher.get("https://api.tvmaze.com/schedule?country=US")?.let { TvmazeParser.parseSchedule(it) }.orEmpty()
        val ukPremieres = fetcher.get("https://api.tvmaze.com/schedule/premieres?country=GB")?.let { TvmazeParser.parsePremieres(it) }.orEmpty()
        val usPremieres = fetcher.get("https://api.tvmaze.com/schedule/premieres?country=US")?.let { TvmazeParser.parsePremieres(it) }.orEmpty()

        val schedule = (ukSchedule + usSchedule).distinctBy { it.stableId }
        val premieres = (ukPremieres + usPremieres).distinctBy { it.stableId }

        if (schedule.isNotEmpty()) {
            rows += PreviewRow("tv-schedule", "New episodes this week", schedule)
        }
        if (premieres.isNotEmpty()) {
            rows += PreviewRow("premieres", "Premiering soon", premieres)
        }

        val note = if (!tmdbAvailable) {
            "Add a TMDB API key in Settings (or build with TMDB_API_KEY) to see movie rows and trailers."
        } else {
            null
        }

        return WhatsNewSnapshot(
            rows = rows,
            tmdbAvailable = tmdbAvailable,
            note = note,
            fetchedAtMs = now(),
        )
    }

    private suspend fun fetchTmdb(path: String, apiKey: String, movie: Boolean): List<PreviewItem> {
        val raw = fetcher.get(TmdbUrls.withApiKey(path, apiKey)) ?: return emptyList()
        return TmdbParser.parseResultList(raw, movie)
    }

    private fun applyLibrary(snapshot: WhatsNewSnapshot, movies: List<MediaItem>, shows: List<MediaItem>): WhatsNewSnapshot {
        val index = LibraryMatcher.buildIndex(movies, shows)
        val rows = snapshot.rows.map { row ->
            if (!row.tmdbPowered && row.items.isEmpty()) row
            else row.copy(items = row.items.map { LibraryMatcher.applyMatch(it, index) })
        }
        return snapshot.copy(rows = rows)
    }
}