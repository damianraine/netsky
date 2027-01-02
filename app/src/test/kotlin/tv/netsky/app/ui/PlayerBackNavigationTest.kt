package tv.netsky.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PlayerBackNavigationTest {
    private lateinit var navigator: Navigator

    @Before
    fun setup() {
        navigator = Navigator()
        navigator.replace(Route.Home(Section.MOVIES))
    }

    @Test
    fun backFromPlayer_returnsToDetail() {
        val movie = MediaItem("film-1", "Test film", MediaType.MOVIE)
        navigator.push(Route.Detail(movie.id))
        navigator.push(Route.Player)
        assertTrue(navigator.route is Route.Player)
        navigator.back()
        val detail = navigator.route as Route.Detail
        assertEquals(movie.id, detail.itemId)
    }

    @Test
    fun staleSubBackHandler_doesNotBlockPlayerBack() {
        navigator.subBackHandler = { true }
        navigator.push(Route.Detail("film-1"))
        navigator.push(Route.Player)
        assertTrue(navigator.route is Route.Player)
        navigator.subBackHandler = null
        navigator.back()
        assertTrue(navigator.route is Route.Detail)
    }
}