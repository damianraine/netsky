package tv.netsky.core.catalog

import tv.netsky.core.catalog.ShelfIndex.letter
import tv.netsky.core.model.MediaItem

/** Detects browse lists saved before full-library pagination shipped. */
object BrowseCache {
    /** Jellyfin shelf() stopped at this cap; SortName order ends around T in big libraries. */
    const val LEGACY_JELLYFIN_SHELF_CAP = 400

    fun truncatedSnapshot(items: List<MediaItem>): Boolean {
        if (items.size != LEGACY_JELLYFIN_SHELF_CAP) return false
        val letters = items.mapNotNull { letter(it.title) }.filter { it in ShelfIndex.letters && it != "All" }.toSet()
        if (letters.isEmpty()) return false
        return !letters.contains("Z") && !letters.contains("Y") && !letters.contains("X")
    }
}