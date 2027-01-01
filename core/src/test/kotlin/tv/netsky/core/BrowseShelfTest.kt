package tv.netsky.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tv.netsky.core.catalog.BrowseShelf
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType

class BrowseShelfTest {
    private fun item(id: String) = MediaItem(id = id, title = id, type = MediaType.MOVIE)

    @Test
    fun emptyCacheStartsLoading() {
        assertEquals(BrowseShelf.Phase.Loading, BrowseShelf.initial(emptyList()).phase)
    }

    @Test
    fun cachedDataShowsContentImmediately() {
        val state = BrowseShelf.initial(listOf(item("a")))
        assertEquals(BrowseShelf.Phase.Content, state.phase)
        assertEquals(1, state.items.size)
    }

    @Test
    fun refreshWithCacheStaysOnContentWhileAppending() {
        val state = BrowseShelf.refreshStarted(listOf(item("a")))
        assertEquals(BrowseShelf.Phase.Content, state.phase)
        assertTrue(state.appending)
    }

    @Test
    fun failureWithNoCacheIsError() {
        val state = BrowseShelf.failed(emptyList(), "offline")
        assertEquals(BrowseShelf.Phase.Error, state.phase)
        assertEquals("offline", state.error)
    }

    @Test
    fun failureWithCacheKeepsContent() {
        val state = BrowseShelf.failed(listOf(item("a")), "timeout")
        assertEquals(BrowseShelf.Phase.Content, state.phase)
        assertEquals("timeout", state.error)
    }

    @Test
    fun unchangedFingerprintSkipsOnlyWhenLocalLibraryPresent() {
        assertFalse(BrowseShelf.shouldSkipFullLibraryFetch(emptyList(), fingerprintUnchanged = true))
        assertTrue(BrowseShelf.shouldSkipFullLibraryFetch(listOf(item("a")), fingerprintUnchanged = true))
        assertFalse(BrowseShelf.shouldSkipFullLibraryFetch(listOf(item("a")), fingerprintUnchanged = false))
    }

    @Test
    fun progressivePagesEndWithoutAppending() {
        val mid = BrowseShelf.page(listOf(item("a"), item("b")), moreComing = true)
        assertTrue(mid.appending)
        val done = BrowseShelf.finished(mid.items)
        assertFalse(done.appending)
        assertEquals(2, done.items.size)
    }
}