package tv.netsky.core.catalog

import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType

/**
 * Escalating warnings when a TV episode starts near the beginning of playback.
 * Pure logic — UI lives in the app module.
 */
object EndSeasonWarning {
    const val START_WINDOW_MS = 10_000L
    const val DISPLAY_MS = 10_000L

    enum class Level {
        PENULTIMATE,
        SEASON_FINALE,
        SERIES_FINALE,
    }

    fun message(level: Level): String = when (level) {
        Level.PENULTIMATE -> "⚠ This is the 2nd to last episode of the season"
        Level.SEASON_FINALE -> "URGENT INFORMATION — CRITICAL WARNING: This is the last episode of the season"
        Level.SERIES_FINALE -> "MAJOR WARNING: This is the last time you will ever see this show again. Get ready."
    }

    fun level(
        episode: MediaItem,
        seasons: List<MediaItem>,
        allEpisodes: List<MediaItem>,
        seriesStatus: String?,
        startMs: Long,
    ): Level? {
        if (episode.type != MediaType.EPISODE) return null
        if (startMs > START_WINDOW_MS) return null
        val seasonNum = episode.seasonNumber ?: return null
        if (seasonNum <= 0) return null

        val seasonIndexes = regularSeasonNumbers(seasons, allEpisodes)
        val lastSeasonNum = seasonIndexes.maxOrNull() ?: seasonNum

        val episodeIndexes = regularEpisodeIndexes(allEpisodes, seasonNum)
        if (episodeIndexes.isEmpty()) return null

        val currentEp = episode.episodeNumber ?: return null
        if (currentEp !in episodeIndexes) return null

        val isLastInSeason = currentEp == episodeIndexes.last()
        val isPenultimate = episodeIndexes.size >= 2 && currentEp == episodeIndexes[episodeIndexes.size - 2]

        val isLastSeason = seasonNum == lastSeasonNum
        val showEnded = seriesStatus?.equals("Ended", ignoreCase = true) == true

        return when {
            isLastInSeason && isLastSeason && showEnded -> Level.SERIES_FINALE
            isLastInSeason -> Level.SEASON_FINALE
            isPenultimate -> Level.PENULTIMATE
            else -> null
        }
    }

    private fun regularSeasonNumbers(seasons: List<MediaItem>, episodes: List<MediaItem>): List<Int> {
        val fromSeasons = seasons.mapNotNull { it.seasonNumber }.filter { it > 0 }
        val fromEpisodes = episodes.mapNotNull { it.seasonNumber }.filter { it > 0 }
        return (fromSeasons + fromEpisodes).distinct()
    }

    /** Highest Jellyfin index numbers in a regular season; specials (season 0) are excluded. */
    private fun regularEpisodeIndexes(allEpisodes: List<MediaItem>, seasonNum: Int): List<Int> =
        allEpisodes
            .filter { (it.seasonNumber ?: 0) == seasonNum && (it.seasonNumber ?: 0) > 0 }
            .mapNotNull { it.episodeNumber }
            .distinct()
            .sorted()
}