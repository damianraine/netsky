package tv.netsky.core.whatsnew

object TmdbUrls {
    const val BASE = "https://api.themoviedb.org/3"
    const val IMAGE_POSTER = "https://image.tmdb.org/t/p/w500"
    const val IMAGE_BACKDROP = "https://image.tmdb.org/t/p/w1280"
    const val IMAGE_PROFILE = "https://image.tmdb.org/t/p/w185"

    fun trendingMovies(week: Boolean = true): String = "$BASE/trending/movie/${if (week) "week" else "day"}"
    fun trendingTv(week: Boolean = true): String = "$BASE/trending/tv/${if (week) "week" else "day"}"
    fun nowPlaying(region: String = "GB"): String = "$BASE/movie/now_playing?region=$region"
    fun upcoming(region: String = "GB"): String = "$BASE/movie/upcoming?region=$region"
    fun tvOnTheAir(): String = "$BASE/tv/on_the_air"
    fun tvPopular(): String = "$BASE/tv/popular"

    fun movieDetail(id: Int): String = "$BASE/movie/$id?append_to_response=credits,videos"
    fun tvDetail(id: Int): String = "$BASE/tv/$id?append_to_response=credits,videos"

    fun withApiKey(url: String, apiKey: String): String {
        if (apiKey.isBlank()) return url
        val separator = if (url.contains('?')) "&" else "?"
        return "$url${separator}api_key=$apiKey"
    }

    fun posterUrl(path: String?): String? = path?.takeIf { it.isNotBlank() }?.let { IMAGE_POSTER + it }
    fun backdropUrl(path: String?): String? = path?.takeIf { it.isNotBlank() }?.let { IMAGE_BACKDROP + it }
    fun profileUrl(path: String?): String? = path?.takeIf { it.isNotBlank() }?.let { IMAGE_PROFILE + it }
}