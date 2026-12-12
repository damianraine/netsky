package tv.netsky.core.plex

import tv.netsky.core.model.MediaItem

/** Pages Plex library/container responses until totalSize is reached. */
object PlexPages {
    const val DEFAULT_PAGE_SIZE = 200

    data class Page(val items: List<MediaItem>, val total: Int, val start: Int)

    fun collect(
        pageSize: Int = DEFAULT_PAGE_SIZE,
        maxItems: Int = Int.MAX_VALUE,
        fetchPage: (start: Int, size: Int) -> Page?,
    ): List<MediaItem> {
        if (maxItems <= 0) return emptyList()
        val found = ArrayList<MediaItem>(minOf(maxItems, pageSize))
        val seen = HashSet<String>()
        var start = 0
        while (found.size < maxItems) {
            val size = minOf(pageSize, maxItems - found.size)
            val page = fetchPage(start, size) ?: break
            if (page.items.isEmpty()) break
            for (item in page.items) {
                if (item.id.isBlank() || !seen.add(item.id)) continue
                found += item
                if (found.size >= maxItems) break
            }
            val nextStart = start + page.items.size
            if (page.total > 0 && nextStart >= page.total) break
            if (page.items.size < size) break
            start = nextStart
        }
        return found
    }
}