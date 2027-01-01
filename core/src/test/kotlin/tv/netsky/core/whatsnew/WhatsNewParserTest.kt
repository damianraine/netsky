package tv.netsky.core.whatsnew

import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WhatsNewParserTest {
    private fun resource(name: String): String =
        javaClass.classLoader!!.getResource("whatsnew/$name")!!.readText()

    @Test fun tmdbTrendingMovies() {
        val items = TmdbParser.parseResultList(resource("trending_movies.json"), movie = true)
        assertEquals(1, items.size)
        assertEquals(550, items.first().tmdbId)
        assertEquals(PreviewKind.MOVIE, items.first().kind)
        assertEquals("Fight Club", items.first().title)
        assertEquals(1999, items.first().year)
    }

    @Test fun tmdbTrendingTv() {
        val items = TmdbParser.parseResultList(resource("trending_tv.json"), movie = false)
        assertEquals(1, items.size)
        assertEquals(1396, items.first().tmdbId)
        assertEquals(PreviewKind.TV, items.first().kind)
        assertEquals("Breaking Bad", items.first().title)
    }

    @Test fun tvmazeSchedule() {
        val items = TvmazeParser.parseSchedule(resource("tvmaze_schedule.json"))
        assertEquals(1, items.size)
        assertEquals("Doctor Who", items.first().title)
        assertEquals(78874, items.first().tmdbId)
        assertEquals(82, items.first().tvmazeId)
    }

    @Test fun libraryMatcherByTmdbAndTitle() {
        val movies = listOf(
            MediaItem(id = "m1", title = "Fight Club", type = MediaType.MOVIE, year = 1999, tmdbId = 550),
        )
        val shows = listOf(
            MediaItem(id = "s1", title = "Breaking Bad", type = MediaType.SERIES, year = 2008, tmdbId = 1396),
        )
        val index = LibraryMatcher.buildIndex(movies, shows)
        val preview = PreviewItem(PreviewKind.MOVIE, tmdbId = 550, title = "Fight Club", year = 1999)
        assertTrue(LibraryMatcher.match(preview, index).inLibrary)
        val missing = PreviewItem(PreviewKind.MOVIE, tmdbId = 999, title = "Unknown Film", year = 2026)
        assertFalse(LibraryMatcher.match(missing, index).inLibrary)
        val byTitle = PreviewItem(PreviewKind.TV, title = "Breaking Bad", year = 2008)
        assertTrue(LibraryMatcher.match(byTitle, index).inLibrary)
    }

    @Test fun sortNotInLibraryFirst() {
        val items = listOf(
            PreviewItem(PreviewKind.MOVIE, tmdbId = 1, title = "Alpha", inLibrary = true),
            PreviewItem(PreviewKind.MOVIE, tmdbId = 2, title = "Beta", inLibrary = false),
        )
        val sorted = LibraryMatcher.sortNotInLibraryFirst(items, onlyMissing = false)
        assertEquals("Beta", sorted.first().title)
        val only = LibraryMatcher.sortNotInLibraryFirst(items, onlyMissing = true)
        assertEquals(1, only.size)
    }
}