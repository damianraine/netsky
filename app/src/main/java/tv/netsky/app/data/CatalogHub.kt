package tv.netsky.app.data

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import tv.netsky.core.catalog.BrowseShelf
import tv.netsky.core.catalog.CatalogRefresh
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.OnDemandHome

/** Keeps browse and home shelves warm, with cheap change checks before full library walks. */
class CatalogHub(
    private val scope: CoroutineScope,
    private val backend: Backend,
    private val shelves: ShelfStore,
    private val session: Session,
    private val socket: JellyfinLibrarySocket,
    private val cache: LibraryCache,
) {
    enum class Trigger {
        APP_START,
        RESUME,
        SECTION_HOME,
        SECTION_MOVIES,
        SECTION_SHOWS,
        SECTION_WHATS_NEW,
        PLAYBACK_FINISHED,
        LIBRARY_CHANGED,
    }

    private val mutex = Mutex()
    private var meta = shelves.catalogMeta()
    private val refreshing = mutableSetOf<String>()

    private val _home = MutableStateFlow(shelves.home())
    val home: StateFlow<OnDemandHome?> = _home.asStateFlow()

    private val _movies = MutableStateFlow(shelves.browse(movies = true))
    val movies: StateFlow<List<MediaItem>> = _movies.asStateFlow()

    private val _shows = MutableStateFlow(shelves.browse(movies = false))
    val shows: StateFlow<List<MediaItem>> = _shows.asStateFlow()

    private val _moviesShelf = MutableStateFlow(BrowseShelf.initial(_movies.value))
    val moviesShelf: StateFlow<BrowseShelf.State> = _moviesShelf.asStateFlow()

    private val _showsShelf = MutableStateFlow(BrowseShelf.initial(_shows.value))
    val showsShelf: StateFlow<BrowseShelf.State> = _showsShelf.asStateFlow()

    private var observeJob: Job? = null

    companion object {
        private const val BROWSE_FETCH_TIMEOUT_MS = 600_000L
    }

    init {
        observeJob = scope.launch {
            session.vault.collect { vault ->
                val token = vault.jellyfin?.accessToken
                if (token.isNullOrBlank() || vault.preview || vault.offline) {
                    socket.stop()
                } else {
                    socket.start(vault.jellyfin!!)
                }
            }
        }
        socket.onLibraryChanged = { onTrigger(Trigger.LIBRARY_CHANGED) }
    }

    fun onTrigger(trigger: Trigger) {
        if (session.vault.value.offline || session.vault.value.preview) return
        if (session.vault.value.jellyfin?.accessToken.isNullOrBlank() && session.vault.value.tvheadend == null) return
        scope.launch {
            when (trigger) {
                Trigger.APP_START, Trigger.RESUME, Trigger.LIBRARY_CHANGED ->
                    refreshAll(force = trigger == Trigger.LIBRARY_CHANGED)
                Trigger.SECTION_HOME -> refreshHome(force = false)
                Trigger.SECTION_MOVIES -> refreshBrowse(movies = true, force = false)
                Trigger.SECTION_SHOWS -> refreshBrowse(movies = false, force = false)
                Trigger.SECTION_WHATS_NEW -> {
                    refreshBrowse(movies = true, force = false)
                    refreshBrowse(movies = false, force = false)
                }
                Trigger.PLAYBACK_FINISHED -> {
                    refreshHome(force = false)
                    refreshBrowse(movies = true, force = false)
                    refreshBrowse(movies = false, force = false)
                }
            }
        }
    }

    fun retryBrowse(movies: Boolean) {
        scope.launch { refreshBrowse(movies, force = true) }
    }

    private suspend fun refreshAll(force: Boolean) {
        mutex.withLock {
            refreshHomeLocked(force)
            refreshBrowseLocked(movies = true, force)
            refreshBrowseLocked(movies = false, force)
        }
    }

    private suspend fun refreshHome(force: Boolean) = mutex.withLock { refreshHomeLocked(force) }

    private suspend fun refreshBrowse(movies: Boolean, force: Boolean) =
        mutex.withLock { refreshBrowseLocked(movies, force) }

    private suspend fun refreshHomeLocked(force: Boolean) {
        val key = "home"
        if (refreshing.contains(key)) return
        val now = System.currentTimeMillis()
        if (!CatalogRefresh.shouldRefresh(meta.homeFetchedAtMs, now, force)) return
        refreshing.add(key)
        try {
            runCatching { backend.onDemand() }.onSuccess { snapshot ->
                if (snapshot != _home.value) {
                    _home.value = snapshot
                    shelves.saveHome(snapshot)
                    snapshot.rows.forEach { cache.remember(it.items) }
                }
                meta = meta.copy(homeFetchedAtMs = now)
                shelves.saveCatalogMeta(meta)
            }.onFailure { e ->
                Log.w("NetSky", "home refresh failed", e)
            }
        } finally {
            refreshing.remove(key)
        }
    }

    private fun hydrateBrowseFromDisk(movies: Boolean) {
        val flow = if (movies) _movies else _shows
        val shelf = if (movies) _moviesShelf else _showsShelf
        if (flow.value.isNotEmpty()) return
        val disk = shelves.browse(movies)
        if (disk.isEmpty()) return
        flow.value = disk
        shelf.value = BrowseShelf.initial(disk)
        cache.remember(disk)
    }

    private suspend fun refreshBrowseLocked(movies: Boolean, force: Boolean) {
        val key = if (movies) "movies" else "shows"
        val itemFlow = if (movies) _movies else _shows
        val shelfFlow = if (movies) _moviesShelf else _showsShelf

        hydrateBrowseFromDisk(movies)
        if (refreshing.contains(key)) return

        val now = System.currentTimeMillis()
        val lastAt = if (movies) meta.moviesFetchedAtMs else meta.showsFetchedAtMs
        if (!CatalogRefresh.shouldRefresh(lastAt, now, force)) {
            if (itemFlow.value.isNotEmpty()) {
                shelfFlow.value = BrowseShelf.finished(itemFlow.value)
            }
            return
        }
        if (session.vault.value.jellyfin?.accessToken.isNullOrBlank()) return

        refreshing.add(key)
        val kind = if (movies) "Movie" else "Series"
        val cachedItems = itemFlow.value
        shelfFlow.value = BrowseShelf.refreshStarted(cachedItems)
        try {
            val jellyfin = session.vault.value.jellyfin
            val fingerprint = if (jellyfin?.product == "plex") {
                null
            } else {
                runCatching { backend.libraryFingerprint(kind) }.getOrNull()
            }
            val cachedFingerprint = if (movies) meta.moviesFingerprint else meta.showsFingerprint
            val fingerprintUnchanged = fingerprint != null && !CatalogRefresh.libraryChanged(cachedFingerprint, fingerprint)
            if (!force && BrowseShelf.shouldSkipFullLibraryFetch(cachedItems, fingerprintUnchanged)) {
                meta = if (movies) {
                    meta.copy(moviesFetchedAtMs = now)
                } else {
                    meta.copy(showsFetchedAtMs = now)
                }
                shelves.saveCatalogMeta(meta)
                shelfFlow.value = BrowseShelf.finished(cachedItems)
                return
            }

            withTimeout(BROWSE_FETCH_TIMEOUT_MS) {
                runCatching {
                    backend.shelf(kind) { page, complete ->
                        if (page != itemFlow.value) {
                            itemFlow.value = page
                            shelfFlow.value = if (complete) {
                                BrowseShelf.finished(page)
                            } else {
                                BrowseShelf.page(page, moreComing = true)
                            }
                            cache.remember(page)
                        }
                    }
                }.onSuccess { items ->
                    if (items != itemFlow.value) {
                        itemFlow.value = items
                    }
                    shelves.saveBrowse(movies, items)
                    cache.remember(items)
                    meta = if (movies) {
                        meta.copy(moviesFetchedAtMs = now, moviesFingerprint = fingerprint ?: cachedFingerprint)
                    } else {
                        meta.copy(showsFetchedAtMs = now, showsFingerprint = fingerprint ?: cachedFingerprint)
                    }
                    shelves.saveCatalogMeta(meta)
                    shelfFlow.value = BrowseShelf.finished(items)
                }.onFailure { e ->
                    Log.w("NetSky", "browse refresh failed kind=$kind", e)
                    val message = explainBrowse(e)
                    shelfFlow.value = BrowseShelf.failed(itemFlow.value, message)
                }
            }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            Log.w("NetSky", "browse refresh timed out kind=$kind")
            shelfFlow.value = BrowseShelf.failed(itemFlow.value, "The library is taking longer than usual. Try again.")
        } finally {
            refreshing.remove(key)
        }
    }

    private fun explainBrowse(e: Throwable): String {
        val detail = e.message?.trim().orEmpty()
        return if (detail.isBlank()) "Could not load your library." else detail
    }
}