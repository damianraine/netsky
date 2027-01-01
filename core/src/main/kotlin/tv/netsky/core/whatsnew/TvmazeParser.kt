package tv.netsky.core.whatsnew

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import tv.netsky.core.json.NetSkyJson

object TvmazeParser {
  fun parseSchedule(raw: String): List<PreviewItem> {
    val array = decodeArray(raw) ?: return emptyList()
    return array.mapNotNull { node ->
      val episode = node as? JsonObject ?: return@mapNotNull null
      val show = episode.obj("_embedded")?.obj("show") ?: episode.obj("show") ?: return@mapNotNull null
      show.toPreviewItem(
        episodeDate = episode.string("airdate"),
        tvmazeEpisodeId = episode.int("id"),
      )
    }.distinctBy { it.stableId }
  }

  fun parsePremieres(raw: String): List<PreviewItem> {
    val array = decodeArray(raw) ?: return emptyList()
    return array.mapNotNull { node ->
      val obj = node as? JsonObject ?: return@mapNotNull null
      obj.toPreviewItem(
        episodeDate = obj.string("date"),
        tvmazeEpisodeId = obj.int("id"),
      )
    }.distinctBy { it.stableId }
  }

  private fun JsonObject.toPreviewItem(episodeDate: String?, tvmazeEpisodeId: Int?): PreviewItem? {
    val tvmazeId = int("id") ?: return null
    val title = string("name") ?: return null
    val externals = obj("externals")
    val tmdbId = externals?.int("themoviedb")
    val premiered = string("premiered")
    val year = (premiered?.take(4) ?: episodeDate?.take(4))?.toIntOrNull()
    val image = obj("image")?.string("medium") ?: obj("image")?.string("original")
    return PreviewItem(
      kind = PreviewKind.TV,
      tmdbId = tmdbId,
      tvmazeId = tvmazeId,
      title = title,
      year = year,
      overview = string("summary")?.stripHtml(),
      posterPath = null,
      backdropPath = null,
      releaseLabel = episodeDate ?: premiered,
      rating = obj("rating")?.double("average")?.toFloat(),
      genres = array("genres").mapNotNull { (it as? JsonPrimitive)?.contentOrNull },
      // posterUrl from tvmaze image stored in overview extension — app uses tvmazeImageUrl helper
    ).let { item ->
      if (image == null) item else item.copy(posterPath = image)
    }
  }

  fun tvmazeImageUrl(posterPath: String?): String? =
    posterPath?.takeIf { it.startsWith("http") }

  private fun String.stripHtml(): String = replace(Regex("<[^>]*>"), "").trim()

  private fun decodeArray(raw: String): JsonArray? = try {
    NetSkyJson.json.parseToJsonElement(raw) as? JsonArray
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