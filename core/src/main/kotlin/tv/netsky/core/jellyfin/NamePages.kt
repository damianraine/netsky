package tv.netsky.core.jellyfin

/** Pages Jellyfin genre/name lists that expose TotalRecordCount. */
object JellyfinNamePages {
    const val DEFAULT_PAGE_SIZE = 200

    fun collect(
        pageSize: Int = DEFAULT_PAGE_SIZE,
        maxItems: Int = Int.MAX_VALUE,
        fetchPage: (start: Int, limit: Int) -> ParsedNames?,
    ): List<String> {
        if (maxItems <= 0) return emptyList()
        val found = LinkedHashSet<String>()
        var start = 0
        while (found.size < maxItems) {
            val limit = minOf(pageSize, maxItems - found.size)
            val page = fetchPage(start, limit) ?: break
            if (page.names.isEmpty()) break
            page.names.forEach { name ->
                if (name.isNotBlank()) found += name
                if (found.size >= maxItems) return@forEach
            }
            val nextStart = start + page.names.size
            if (page.total > 0 && nextStart >= page.total) break
            if (page.names.size < limit) break
            start = nextStart
        }
        return found.toList()
    }
}