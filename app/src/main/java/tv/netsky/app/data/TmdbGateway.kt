package tv.netsky.app.data

import okhttp3.OkHttpClient
import okhttp3.Request
import tv.netsky.core.model.KnownForTitle
import tv.netsky.core.model.MediaType
import tv.netsky.core.model.PersonProfile
import tv.netsky.core.tmdb.TmdbCreditLine
import tv.netsky.core.tmdb.TmdbKnownFor
import tv.netsky.core.tmdb.TmdbParsing
import tv.netsky.core.tmdb.TmdbUrls
import java.util.concurrent.ConcurrentHashMap

class TmdbGateway(
    private val http: OkHttpClient,
    private val apiKey: String,
) {
    private val creditsCache = ConcurrentHashMap<String, List<TmdbCreditLine>>()
    private val personCache = ConcurrentHashMap<String, PersonProfile>()
    private val knownForCache = ConcurrentHashMap<String, List<KnownForTitle>>()
    private val imdbToTmdb = ConcurrentHashMap<String, String>()

    fun enabled(): Boolean = apiKey.isNotBlank()

    fun creditsFor(itemTmdbId: String, type: MediaType): List<TmdbCreditLine>? {
        if (!enabled() || itemTmdbId.isBlank()) return null
        val cacheKey = "${type.name}:$itemTmdbId"
        creditsCache[cacheKey]?.let { return it }
        val url = when (type) {
            MediaType.SERIES, MediaType.EPISODE, MediaType.SEASON -> TmdbUrls.tvAggregateCredits(itemTmdbId, apiKey)
            else -> TmdbUrls.movieCredits(itemTmdbId, apiKey)
        }
        val body = fetch(url) ?: return null
        val parsed = if (type == MediaType.MOVIE) {
            TmdbParsing.parseMovieCredits(body)
        } else {
            TmdbParsing.parseTvAggregateCredits(body)
        }
        creditsCache[cacheKey] = parsed
        return parsed
    }

    fun tmdbIdForImdb(imdbId: String): String? {
        if (!enabled() || imdbId.isBlank()) return null
        imdbToTmdb[imdbId]?.let { return it }
        val body = fetch(TmdbUrls.findByImdb(imdbId.trim(), apiKey)) ?: return null
        val found = TmdbParsing.parseFindImdb(body) ?: return null
        imdbToTmdb[imdbId] = found
        return found
    }

    fun personProfile(tmdbPersonId: String): PersonProfile? {
        if (!enabled() || tmdbPersonId.isBlank()) return null
        personCache[tmdbPersonId]?.let { return it }
        val body = fetch(TmdbUrls.person(tmdbPersonId, apiKey)) ?: return null
        val parsed = TmdbParsing.parsePerson(body) ?: return null
        val profile = PersonProfile(
            id = "tmdb:$tmdbPersonId",
            name = parsed.name,
            overview = parsed.overview,
            birthDate = parsed.birthDate,
            birthPlace = parsed.birthPlace,
            deathDate = parsed.deathDate,
            tmdbPersonId = tmdbPersonId,
            imageUrl = TmdbUrls.profileUrl(parsed.profilePath),
        )
        personCache[tmdbPersonId] = profile
        return profile
    }

    fun knownForTitles(tmdbPersonId: String): List<KnownForTitle> {
        if (!enabled() || tmdbPersonId.isBlank()) return emptyList()
        knownForCache[tmdbPersonId]?.let { return it }
        val body = fetch(TmdbUrls.personCombinedCredits(tmdbPersonId, apiKey)) ?: return emptyList()
        val parsed = TmdbParsing.parseCombinedCredits(body).map { it.toModel() }
        knownForCache[tmdbPersonId] = parsed
        return parsed
    }

    fun searchPeople(query: String): List<Pair<String, String>> {
        if (!enabled() || query.isBlank()) return emptyList()
        val body = fetch("https://api.themoviedb.org/3/search/person?query=${encode(query)}&api_key=${encode(apiKey)}") ?: return emptyList()
        return TmdbParsing.parsePersonSearch(body)
    }

    private fun TmdbKnownFor.toModel() = KnownForTitle(
        tmdbId = tmdbId,
        title = title,
        year = year,
        mediaKind = mediaKind,
    )

    private fun fetch(url: String): String? =
        runCatching {
            http.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                response.body?.string()
            }
        }.getOrNull()

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8)
}