package tv.netsky.core.tmdb

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tv.netsky.core.model.Credit

@Serializable
data class TmdbCreditLine(
    val tmdbPersonId: Int,
    val name: String,
    val role: String?,
    val department: String,
    val order: Int = 0,
    val profilePath: String? = null,
)

@Serializable
private data class TmdbPagedProfiles(
    @SerialName("results") val results: List<TmdbProfileDto> = emptyList(),
)

@Serializable
private data class TmdbProfileDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("name") val name: String = "",
    @SerialName("profile_path") val profilePath: String? = null,
)

@Serializable
private data class TmdbMovieCreditsResponse(
    @SerialName("cast") val cast: List<TmdbMovieCastDto> = emptyList(),
    @SerialName("crew") val crew: List<TmdbMovieCrewDto> = emptyList(),
)

@Serializable
private data class TmdbMovieCastDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("name") val name: String = "",
    @SerialName("character") val character: String? = null,
    @SerialName("order") val order: Int = 0,
    @SerialName("profile_path") val profilePath: String? = null,
)

@Serializable
private data class TmdbMovieCrewDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("name") val name: String = "",
    @SerialName("job") val job: String? = null,
    @SerialName("department") val department: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
)

@Serializable
private data class TmdbTvAggregateResponse(
    @SerialName("cast") val cast: List<TmdbTvCastDto> = emptyList(),
    @SerialName("crew") val crew: List<TmdbMovieCrewDto> = emptyList(),
)

@Serializable
private data class TmdbTvCastDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("name") val name: String = "",
    @SerialName("order") val order: Int = 0,
    @SerialName("profile_path") val profilePath: String? = null,
    @SerialName("roles") val roles: List<TmdbTvRoleDto> = emptyList(),
)

@Serializable
private data class TmdbTvRoleDto(
    @SerialName("character") val character: String? = null,
)

private val json = Json { ignoreUnknownKeys = true }

object TmdbUrls {
    const val IMAGE_W185 = "https://image.tmdb.org/t/p/w185"
    const val API = "https://api.themoviedb.org/3"

    fun profileUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "$IMAGE_W185$it" }

    fun movieCredits(tmdbId: String, apiKey: String): String =
        "$API/movie/${tmdbId}/credits?api_key=${encode(apiKey)}"

    fun tvAggregateCredits(tmdbId: String, apiKey: String): String =
        "$API/tv/${tmdbId}/aggregate_credits?api_key=${encode(apiKey)}"

    fun findByImdb(imdbId: String, apiKey: String): String =
        "$API/find/${imdbId}?external_source=imdb_id&api_key=${encode(apiKey)}"

    fun person(personId: String, apiKey: String): String =
        "$API/person/${personId}?api_key=${encode(apiKey)}"

    fun personCombinedCredits(personId: String, apiKey: String): String =
        "$API/person/${personId}/combined_credits?api_key=${encode(apiKey)}"

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8)
}

object TmdbParsing {
    fun parseMovieCredits(body: String): List<TmdbCreditLine> {
        val dto = json.decodeFromString<TmdbMovieCreditsResponse>(body)
        val cast = dto.cast.map { member ->
            TmdbCreditLine(member.id, member.name.trim(), member.character?.trim(), "cast", member.order, member.profilePath)
        }
        val crew = dto.crew.map { member ->
            TmdbCreditLine(
                member.id,
                member.name.trim(),
                member.job?.trim(),
                member.department?.lowercase()?.trim().orEmpty().ifBlank { "crew" },
                0,
                member.profilePath,
            )
        }
        return cast + crew
    }

    fun parseTvAggregateCredits(body: String): List<TmdbCreditLine> {
        val dto = json.decodeFromString<TmdbTvAggregateResponse>(body)
        val cast = dto.cast.map { member ->
            val role = member.roles.firstOrNull()?.character?.trim()
            TmdbCreditLine(member.id, member.name.trim(), role, "cast", member.order, member.profilePath)
        }
        val crew = dto.crew.map { line ->
            TmdbCreditLine(
                line.id,
                line.name.trim(),
                line.job?.trim(),
                line.department?.lowercase()?.trim().orEmpty().ifBlank { "crew" },
                0,
                line.profilePath,
            )
        }
        return cast + crew
    }

    fun parseFindImdb(body: String): String? {
        val root = json.decodeFromString<TmdbFindResponse>(body)
        return root.movieResults.firstOrNull()?.id?.toString()
            ?: root.tvResults.firstOrNull()?.id?.toString()
    }

    fun parsePerson(body: String): TmdbPersonProfile? {
        val dto = json.decodeFromString<TmdbPersonDto>(body)
        if (dto.id == 0 || dto.name.isBlank()) return null
        return TmdbPersonProfile(
            id = dto.id.toString(),
            name = dto.name.trim(),
            overview = dto.biography?.trim()?.ifBlank { null },
            birthDate = dto.birthday?.take(10)?.takeIf { it.length == 10 },
            deathDate = dto.deathday?.take(10)?.takeIf { it.length == 10 },
            birthPlace = dto.placeOfBirth?.trim()?.ifBlank { null },
            profilePath = dto.profilePath,
        )
    }

    fun parseCombinedCredits(body: String): List<TmdbKnownFor> {
        val dto = json.decodeFromString<TmdbCombinedCreditsResponse>(body)
        val fromCast = dto.cast.mapNotNull { toKnownFor(it.id, it.title ?: it.name, it.mediaType, it.releaseDate, it.firstAirDate) }
        val fromCrew = dto.crew.mapNotNull { toKnownFor(it.id, it.title ?: it.name, it.mediaType, it.releaseDate, it.firstAirDate) }
        return (fromCast + fromCrew).distinctBy { it.tmdbId }
    }

    fun parsePersonSearch(body: String): List<Pair<String, String>> =
        json.decodeFromString<TmdbPagedProfiles>(body).results
            .filter { it.id > 0 && it.name.isNotBlank() }
            .map { it.id.toString() to it.name.trim() }

    private fun toKnownFor(id: Int, title: String?, mediaType: String?, releaseDate: String?, firstAirDate: String?): TmdbKnownFor? {
        if (id <= 0 || title.isNullOrBlank()) return null
        val year = (releaseDate ?: firstAirDate)?.take(4)?.toIntOrNull()
        val kind = when (mediaType?.lowercase()) {
            "tv" -> "show"
            else -> "movie"
        }
        return TmdbKnownFor(id.toString(), title.trim(), year, kind)
    }
}

data class TmdbPersonProfile(
    val id: String,
    val name: String,
    val overview: String? = null,
    val birthDate: String? = null,
    val deathDate: String? = null,
    val birthPlace: String? = null,
    val profilePath: String? = null,
)

data class TmdbKnownFor(
    val tmdbId: String,
    val title: String,
    val year: Int?,
    val mediaKind: String,
)

@Serializable
private data class TmdbFindResponse(
    @SerialName("movie_results") val movieResults: List<TmdbFindHit> = emptyList(),
    @SerialName("tv_results") val tvResults: List<TmdbFindHit> = emptyList(),
)

@Serializable
private data class TmdbFindHit(
    @SerialName("id") val id: Int = 0,
)

@Serializable
private data class TmdbPersonDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("name") val name: String = "",
    @SerialName("biography") val biography: String? = null,
    @SerialName("birthday") val birthday: String? = null,
    @SerialName("deathday") val deathday: String? = null,
    @SerialName("place_of_birth") val placeOfBirth: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
)

@Serializable
private data class TmdbCombinedCreditsResponse(
    @SerialName("cast") val cast: List<TmdbCombinedEntry> = emptyList(),
    @SerialName("crew") val crew: List<TmdbCombinedEntry> = emptyList(),
)

@Serializable
private data class TmdbCombinedEntry(
    @SerialName("id") val id: Int = 0,
    @SerialName("title") val title: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
)

/** Merges Jellyfin people with TMDB credits; Jellyfin rows win on name match, extras follow TMDB cast order. */
object CreditsMerge {
    fun normalizeName(name: String): String =
        name.lowercase().replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

    fun union(vararg lists: List<Credit>): List<Credit> {
        val seen = LinkedHashSet<String>()
        val out = ArrayList<Credit>()
        for (list in lists) {
            for (credit in list) {
                val key = "${credit.id}:${normalizeName(credit.name)}:${credit.role.orEmpty().lowercase()}"
                if (seen.add(key)) out += credit
            }
        }
        return out
    }

    fun resolveForDetail(jellyfin: List<Credit>, tmdb: List<TmdbCreditLine>?): List<Credit> {
        val extras = tmdb.orEmpty()
        return if (extras.isEmpty()) jellyfin else merge(jellyfin, extras)
    }

    fun merge(jellyfin: List<Credit>, tmdb: List<TmdbCreditLine>): List<Credit> {
        if (tmdb.isEmpty()) return jellyfin
        val jellyByName = jellyfin.groupBy { normalizeName(it.name) }
        val consumed = mutableSetOf<String>()
        val out = ArrayList<Credit>(jellyfin.size + tmdb.size / 2)
        val castSorted = tmdb.filter { it.department == "cast" }.sortedBy { it.order }
        val crewSorted = tmdb.filter { it.department != "cast" }
        for (line in castSorted + crewSorted) {
            val key = normalizeName(line.name)
            val match = jellyByName[key]?.firstOrNull { entry ->
                "${entry.id}:${entry.role.orEmpty()}" !in consumed
            } ?: jellyByName[key]?.firstOrNull()
            if (match != null) {
                consumed += "${match.id}:${match.role.orEmpty()}"
                val imageUrl = match.imageUrl ?: TmdbUrls.profileUrl(line.profilePath)
                out += match.copy(
                    role = match.role ?: line.role,
                    tmdbPersonId = match.tmdbPersonId ?: line.tmdbPersonId.toString(),
                    imageUrl = imageUrl,
                )
            } else {
                out += Credit(
                    id = jellyfinIdForTmdb(line.tmdbPersonId),
                    name = line.name,
                    role = line.role,
                    tmdbPersonId = line.tmdbPersonId.toString(),
                    imageUrl = TmdbUrls.profileUrl(line.profilePath),
                )
            }
        }
        for (credit in jellyfin) {
            val key = "${credit.id}:${credit.role.orEmpty()}"
            if (key !in consumed) out += credit
        }
        return out
    }

    fun jellyfinIdForTmdb(tmdbPersonId: Int): String = "tmdb:$tmdbPersonId"

    fun isTmdbOnly(id: String): Boolean = id.startsWith("tmdb:")
}