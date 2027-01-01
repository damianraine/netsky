package tv.netsky.core.catalog

import tv.netsky.core.model.MediaItem

/** Picks shelf items for a genre row on Movies/Shows landing — unwatched and highly rated first. */
object GenreShelf {
    private const val ROW_CAP = 24

    fun pick(genre: String, library: List<MediaItem>, limit: Int = ROW_CAP): List<MediaItem> {
        val inGenre = library.filter { item ->
            item.genres.any { it.equals(genre, ignoreCase = true) }
        }
        return rank(inGenre).take(limit)
    }

    fun rank(items: List<MediaItem>): List<MediaItem> = items.sortedWith(
        compareBy<MediaItem> { it.played }
            .thenByDescending { it.communityRating ?: 0f }
            .thenBy { it.title.lowercase() },
    )
}