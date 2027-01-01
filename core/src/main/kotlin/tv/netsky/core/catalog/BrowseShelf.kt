package tv.netsky.core.catalog

import tv.netsky.core.model.MediaItem

/** Movies/Shows shelf UI phases — cache-first, progressive fill, surfaced errors. */
object BrowseShelf {
    enum class Phase { Loading, Content, Error }

    data class State(
        val phase: Phase,
        val items: List<MediaItem> = emptyList(),
        val error: String? = null,
        val appending: Boolean = false,
    )

    fun initial(cached: List<MediaItem>): State =
        if (cached.isEmpty()) State(Phase.Loading) else State(Phase.Content, items = cached)

    fun refreshStarted(cached: List<MediaItem>): State =
        State(
            phase = if (cached.isEmpty()) Phase.Loading else Phase.Content,
            items = cached,
            appending = true,
        )

    fun page(items: List<MediaItem>, moreComing: Boolean): State =
        State(phase = Phase.Content, items = items, appending = moreComing)

    fun finished(items: List<MediaItem>): State =
        State(Phase.Content, items = items, appending = false)

    fun failed(cached: List<MediaItem>, message: String): State =
        if (cached.isEmpty()) {
            State(Phase.Error, error = message)
        } else {
            State(Phase.Content, items = cached, error = message, appending = false)
        }

    fun shouldSkipFullLibraryFetch(localItems: List<MediaItem>, fingerprintUnchanged: Boolean): Boolean =
        fingerprintUnchanged && localItems.isNotEmpty()
}