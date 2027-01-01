package tv.netsky.core.whatsnew

import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType

data class LibraryIndex(
    val movieTmdbIds: Set<Int>,
    val showTmdbIds: Set<Int>,
    val movieTitleYears: Set<String>,
    val showTitleYears: Set<String>,
    val movieIdByTmdb: Map<Int, String>,
    val showIdByTmdb: Map<Int, String>,
    val movieIdByTitleYear: Map<String, String>,
    val showIdByTitleYear: Map<String, String>,
)

data class LibraryMatch(
    val inLibrary: Boolean,
    val libraryItemId: String? = null,
)

object LibraryMatcher {
    fun buildIndex(movies: List<MediaItem>, shows: List<MediaItem>): LibraryIndex {
        val movieTmdb = linkedMapOf<Int, String>()
        val showTmdb = linkedMapOf<Int, String>()
        val movieTy = linkedMapOf<String, String>()
        val showTy = linkedMapOf<String, String>()
        movies.filter { it.type == MediaType.MOVIE }.forEach { item ->
            item.tmdbId?.let { movieTmdb.putIfAbsent(it, item.id) }
            titleYearKey(item.title, item.year).let { key -> movieTy.putIfAbsent(key, item.id) }
        }
        shows.filter { it.type == MediaType.SERIES }.forEach { item ->
            item.tmdbId?.let { showTmdb.putIfAbsent(it, item.id) }
            titleYearKey(item.title, item.year).let { key -> showTy.putIfAbsent(key, item.id) }
        }
        return LibraryIndex(
            movieTmdbIds = movieTmdb.keys,
            showTmdbIds = showTmdb.keys,
            movieTitleYears = movieTy.keys,
            showTitleYears = showTy.keys,
            movieIdByTmdb = movieTmdb,
            showIdByTmdb = showTmdb,
            movieIdByTitleYear = movieTy,
            showIdByTitleYear = showTy,
        )
    }

    fun match(item: PreviewItem, index: LibraryIndex): LibraryMatch {
        val tmdbId = item.tmdbId
        if (item.kind == PreviewKind.MOVIE) {
            if (tmdbId != null && index.movieTmdbIds.contains(tmdbId)) {
                return LibraryMatch(true, index.movieIdByTmdb[tmdbId])
            }
            val key = titleYearKey(item.title, item.year)
            if (index.movieTitleYears.contains(key)) {
                return LibraryMatch(true, index.movieIdByTitleYear[key])
            }
        } else {
            if (tmdbId != null && index.showTmdbIds.contains(tmdbId)) {
                return LibraryMatch(true, index.showIdByTmdb[tmdbId])
            }
            val key = titleYearKey(item.title, item.year)
            if (index.showTitleYears.contains(key)) {
                return LibraryMatch(true, index.showIdByTitleYear[key])
            }
        }
        return LibraryMatch(false)
    }

    fun applyMatch(item: PreviewItem, index: LibraryIndex): PreviewItem {
        val m = match(item, index)
        return item.copy(inLibrary = m.inLibrary, libraryItemId = m.libraryItemId)
    }

    fun sortNotInLibraryFirst(items: List<PreviewItem>, onlyMissing: Boolean): List<PreviewItem> {
        val filtered = if (onlyMissing) items.filter { !it.inLibrary } else items
        return filtered.sortedWith(compareBy({ it.inLibrary }, { it.title.lowercase() }))
    }

    fun titleYearKey(title: String, year: Int?): String =
        "${normalizeTitle(title)}|${year ?: 0}"

    fun normalizeTitle(title: String): String =
        title.lowercase().replace(Regex("[^a-z0-9]"), "")
}