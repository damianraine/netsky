package tv.netsky.app.ui

import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.input.key.Key
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tv.netsky.app.AppContainer
import tv.netsky.app.ComposeTestHostActivity
import tv.netsky.app.data.previewHome
import tv.netsky.core.model.NetSkySettings
import androidx.compose.ui.test.performScrollTo

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28], qualifiers = "w960dp-h540dp-television-notouch")
class TvUxScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestHostActivity>()

    private lateinit var container: AppContainer
    private lateinit var navigator: Navigator
    private val settings = NetSkySettings()

    @Before
    fun television() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_TOUCHSCREEN, false)
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        container = AppContainer(context)
        navigator = Navigator()
        TvUxHomeListStateSlot.state = null
    }

    private fun snap(name: String) {
        val dir = File("src/test/snapshots")
        dir.mkdirs()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        assertTrue("snapshot should show TV content", bitmap.width > 100)
        java.io.FileOutputStream(File(dir, name)).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }


    private fun tvShell(section: Section, block: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            NetSkyTheme {
                SideNavShell(
                    navigator = navigator,
                    current = section,
                    wide = false,
                    touchLayout = false,
                    menuOpen = false,
                    onMenuOpenChange = {},
                    onSearch = {},
                    onSection = {},
                ) {
                    Box(Modifier.fillMaxSize()) { block() }
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(200)
        compose.waitForIdle()
    }

    @Test
    fun homeHeroFocused() {
        tvShell(Section.HOME) {
            TvUxHomeHarness(
                container = container,
                navigator = navigator,
                settings = settings,
                rowCount = 6,
                withGarland = true,
                lockHeroScrollOnly = true,
            )
        }
        compose.focusTagAndSettle("hero-primary-action")
        snap("tv_ux_home_hero_focused.png")
    }

    @Test
    fun homeRowThreeFocused() {
        tvShell(Section.HOME) {
            TvUxHomeHarness(
                container = container,
                navigator = navigator,
                settings = settings,
                rowCount = 6,
                withGarland = true,
                lockHeroScrollOnly = true,
            )
        }
        TvUxHomeListStateSlot.scrollToLazyIndex?.invoke(3)
        compose.mainClock.advanceTimeBy(2000)
        compose.waitForIdle()
        compose.focusTagAndSettle(rowPosterTag(settings, rowIndex = 2), animationMs = 1800)
        repeat(3) {
            compose.pressDpadDown(rowPosterTag(settings, rowIndex = 2))
        }
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        snap("tv_ux_home_row3_focused.png")
    }

    @Test
    fun moviesLeftPosterFocused() {
        val library = previewHome(settings).rows.flatMap { it.items }.distinctBy { it.id }
        tvShell(Section.MOVIES) {
            BrowseLanding(
                container = container,
                navigator = navigator,
                preview = true,
                offline = false,
                movies = true,
                library = library,
                serverGenres = listOf("Action", "Adventure"),
            )
        }
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
        compose.onNodeWithTag("browse-genre-chip").performKeyInput {
            keyDown(Key.DirectionDown)
            keyUp(Key.DirectionDown)
        }
        compose.waitForIdle()
        compose.focusTagAndSettle("first-row-poster", animationMs = 1800)
        snap("tv_ux_movies_first_poster.png")
    }

    @Test
    fun moviesRailOpen() {
        val library = previewHome(settings).rows.flatMap { it.items }.distinctBy { it.id }
        tvShell(Section.MOVIES) {
            BrowseLanding(
                container = container,
                navigator = navigator,
                preview = true,
                offline = false,
                movies = true,
                library = library,
                serverGenres = listOf("Action"),
            )
        }
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
        compose.onNodeWithTag("browse-genre-chip").performKeyInput {
            keyDown(Key.DirectionDown)
            keyUp(Key.DirectionDown)
        }
        compose.waitForIdle()
        compose.focusTagAndSettle("first-row-poster", animationMs = 800)
        compose.onNodeWithTag("first-row-poster", useUnmergedTree = true).performKeyInput {
            keyDown(Key.DirectionLeft)
            keyUp(Key.DirectionLeft)
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        navigator.leanbackEnterRail()
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
        compose.onNodeWithTag("side-rail-movies", useUnmergedTree = true).requestFocus()
        compose.mainClock.advanceTimeBy(800)
        compose.waitForIdle()
        snap("tv_ux_movies_rail_open.png")
    }

    @Test
    fun showsLeftPosterFocused() {
        val library = previewHome(settings).rows.flatMap { it.items }.distinctBy { it.id }
        tvShell(Section.SHOWS) {
            BrowseLanding(
                container = container,
                navigator = navigator,
                preview = true,
                offline = false,
                movies = false,
                library = library,
                serverGenres = listOf("Drama", "Comedy"),
            )
        }
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
        compose.onNodeWithTag("browse-genre-chip").performKeyInput {
            keyDown(Key.DirectionDown)
            keyUp(Key.DirectionDown)
        }
        compose.waitForIdle()
        compose.focusTagAndSettle("first-row-poster", animationMs = 1800)
        snap("tv_ux_shows_first_poster.png")
    }
}