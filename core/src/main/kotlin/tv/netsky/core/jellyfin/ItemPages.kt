package tv.netsky.core.jellyfin

import tv.netsky.core.model.MediaItem

/**
 * Walks Jellyfin Items responses until [ParsedItems.total] is reached or a short page arrives.
 * Used for library shelves, search, genres, and Surf loading.
 */
object JellyfinItemPages {
    const val DEFAULT_PAGE_SIZE = 200

    fun collect(
        pageSize: Int = DEFAULT_PAGE_SIZE,
        maxItems: Int = Int.MAX_VALUE,
        onPage: ((items: List<MediaItem>, complete: Boolean) -> Unit)? = null,
        fetchPage: (start: Int, limit: Int) -> ParsedItems?,
    ): List<MediaItem> {
        if (maxItems <= 0) return emptyList()
        val found = ArrayList<MediaItem>(minOf(maxItems, pageSize))
        val seen = HashSet<String>()
        var start = 0
        while (found.size < maxItems) {
            val limit = minOf(pageSize, maxItems - found.size)
            val page = fetchPage(start, limit) ?: break
            if (page.items.isEmpty()) break
            for (item in page.items) {
                if (item.id.isBlank() || !seen.add(item.id)) continue
                found += item
                if (found.size >= maxItems) break
            }
            onPage?.invoke(found.toList(), false)
            val nextStart = start + page.items.size
            val total = page.total
            if (total > 0 && nextStart >= total) break
            if (page.items.size < limit) break
            start = nextStart
        }
        onPage?.invoke(found.toList(), true)
        return found
    }
}