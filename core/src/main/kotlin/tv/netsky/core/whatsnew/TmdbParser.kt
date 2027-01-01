package tv.netsky.core.whatsnew

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import tv.netsky.core.json.NetSkyJson

object TmdbParser {
    fun parseResultList(raw: String, movie: Boolean): List<PreviewItem> {
        val root = decodeObject(raw) ?: return emptyList()
        val results = root["results"] as? JsonArray ?: return emptyList()
        return results.mapNotNull { node ->
            val obj = node as? JsonObject ?: return@mapNotNull null
            if (movie) obj.toMoviePreview() else obj.toTvPreview()
        }
    }

    fun parseMovieDetail(raw: String): PreviewDetail? {
        val obj = decodeObject(raw) ?: return null
        val id = obj.int("id") ?: return null
        val title = obj.string("title") ?: return null
        val videos = obj.obj("videos")?.let { videosObj -> videosObj.array("results") }.orEmpty()
        val trailer = videos.mapNotNull { (it as? JsonObject)?.toYoutubeTrailer() }.firstOrNull()
        val credits = obj.obj("credits")
        val cast = (credits?.array("cast").orEmpty()).take(12).mapNotNull { (it as? JsonObject)?.toCast() }
        val genres = obj.array("genres").mapNotNull { (it as? JsonObject)?.string("name") }
        val item = PreviewItem(
            kind = PreviewKind.MOVIE,
            tmdbId = id,
            title = title,
            year = obj.string("release_date")?.take(4)?.toIntOrNull(),
            overview = obj.string("overview"),
            posterPath = obj.string("poster_path"),
            backdropPath = obj.string("backdrop_path"),
            releaseLabel = obj.string("release_date"),
            rating = obj.double("vote_average")?.toFloat(),
            runtimeMinutes = obj.int("runtime"),
            genres = genres,
        )
        return PreviewDetail(
            item = item,
            overview = item.overview,
            genres = genres,
            rating = item.rating,
            runtimeMinutes = item.runtimeMinutes,
            seasonCount = null,
            releaseLabel = item.releaseLabel,
            cast = cast,
            youtubeTrailerKey = trailer,
            inLibrary = false,
            libraryItemId = null,
        )
    }

    fun parseTvDetail(raw: String): PreviewDetail? {
        val obj = decodeObject(raw) ?: return null
        val id = obj.int("id") ?: return null
        val title = obj.string("name") ?: return null
        val videos = obj.obj("videos")?.let { videosObj -> videosObj.array("results") }.orEmpty()
        val trailer = videos.mapNotNull { (it as? JsonObject)?.toYoutubeTrailer() }.firstOrNull()
        val credits = obj.obj("credits")
        val cast = (credits?.array("cast").orEmpty()).take(12).mapNotNull { (it as? JsonObject)?.toCast() }
        val genres = obj.array("genres").mapNotNull { (it as? JsonObject)?.string("name") }
        val item = PreviewItem(
            kind = PreviewKind.TV,
            tmdbId = id,
            title = title,
            year = obj.string("first_air_date")?.take(4)?.toIntOrNull(),
            overview = obj.string("overview"),
            posterPath = obj.string("poster_path"),
            backdropPath = obj.string("backdrop_path"),
            releaseLabel = obj.string("first_air_date"),
            rating = obj.double("vote_average")?.toFloat(),
            seasonCount = obj.int("number_of_seasons"),
            genres = genres,
        )
        return PreviewDetail(
            item = item,
            overview = item.overview,
            genres = genres,
            rating = item.rating,
            runtimeMinutes = null,
            seasonCount = item.seasonCount,
            releaseLabel = item.releaseLabel,
            cast = cast,
            youtubeTrailerKey = trailer,
            inLibrary = false,
            libraryItemId = null,
        )
    }

    private fun JsonObject.toMoviePreview(): PreviewItem? {
        val id = int("id") ?: return null
        val title = string("title") ?: return null
        return PreviewItem(
            kind = PreviewKind.MOVIE,
            tmdbId = id,
            title = title,
            year = string("release_date")?.take(4)?.toIntOrNull(),
            overview = string("overview"),
            posterPath = string("poster_path"),
            backdropPath = string("backdrop_path"),
            releaseLabel = string("release_date"),
            rating = double("vote_average")?.toFloat(),
        )
    }

    private fun JsonObject.toTvPreview(): PreviewItem? {
        val id = int("id") ?: return null
        val title = string("name") ?: return null
        return PreviewItem(
            kind = PreviewKind.TV,
            tmdbId = id,
            title = title,
            year = string("first_air_date")?.take(4)?.toIntOrNull(),
            overview = string("overview"),
            posterPath = string("poster_path"),
            backdropPath = string("backdrop_path"),
            releaseLabel = string("first_air_date"),
            rating = double("vote_average")?.toFloat(),
        )
    }

    private fun JsonObject.toCast(): PreviewCastMember? {
        val name = string("name") ?: return null
        return PreviewCastMember(
            name = name,
            role = string("character"),
            profilePath = string("profile_path"),
        )
    }

    private fun JsonObject.toYoutubeTrailer(): String? {
        if (string("site")?.equals("YouTube", true) != true) return null
        if (string("type")?.equals("Trailer", true) != true) return null
        return string("key")
    }

    private fun decodeObject(raw: String): JsonObject? = try {
        NetSkyJson.json.parseToJsonElement(raw) as? JsonObject
    } catch (_: Exception) {
        null
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.ifBlank { null }

    private fun JsonObject.int(key: String): Int? = string(key)?.toIntOrNull()

    private fun JsonObject.double(key: String): Double? = string(key)?.toDoubleOrNull()

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.array(key: String): List<kotlinx.serialization.json.JsonElement> =
        (this[key] as? JsonArray)?.toList().orEmpty()
}