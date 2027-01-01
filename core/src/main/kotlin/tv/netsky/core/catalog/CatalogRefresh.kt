package tv.netsky.core.catalog

import kotlinx.serialization.Serializable

/** When to reload Jellyfin shelves without hammering the server on every focus change. */
object CatalogRefresh {
    const val STALE_MS: Long = 120_000L

    fun shouldRefresh(lastSuccessAtMs: Long?, nowMs: Long, force: Boolean = false): Boolean {
        if (force) return true
        if (lastSuccessAtMs == null || lastSuccessAtMs <= 0L) return true
        return nowMs - lastSuccessAtMs >= STALE_MS
    }

    @Serializable
    data class LibraryFingerprint(
        val totalCount: Int,
        /** Jellyfin DateCreated of the newest item, ISO-8601 when the server sends one. */
        val latestCreated: String?,
    )

    fun libraryChanged(cached: LibraryFingerprint?, server: LibraryFingerprint): Boolean {
        if (cached == null) return true
        if (cached.totalCount != server.totalCount) return true
        return cached.latestCreated != server.latestCreated
    }

    @Serializable
    data class CatalogMeta(
        val homeFetchedAtMs: Long = 0L,
        val moviesFetchedAtMs: Long = 0L,
        val showsFetchedAtMs: Long = 0L,
        val moviesFingerprint: LibraryFingerprint? = null,
        val showsFingerprint: LibraryFingerprint? = null,
    )
}