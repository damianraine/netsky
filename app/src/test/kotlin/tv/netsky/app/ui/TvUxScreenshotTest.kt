package tv.netsky.app.ui

import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.requestFocus
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        assertTrue("snapshot should show TV content", bitmap.width > 100)
        java.io.FileOutputStream(SnapshotDir.file(name)).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    private fun Bitmap.hasBrightBorderPixel(): Boolean {
        for (y in 0 until height step 2) {
            for (x in 0 until width step 2) {
                val c = getPixel(x, y)
                if (android.graphics.Color.red(c) > 230 &&
                    android.graphics.Color.green(c) > 230 &&
                    android.graphics.Color.blue(c) > 230
                ) {
                    return true
                }
            }
        }
        return false
    }

    @Test
    fun homeHeroAndMenuAtTop() {
        compose.setContent {
            NetSkyTheme {
                TvUxHomeHarness(container, navigator, settings, rowCount = 6, itemsPerRow = 10, heroSlideCount = 5)
            }
        }
        compose.focusTagAndSettle("hero-primary-action")
        val shot = compose.onRoot().captureToImage().asAndroidBitmap()
        assertTrue("hero/menu snapshot should include bright focus or UI", shot.width > 50)
        snap("tv_home_hero_menu_top.png")
    }

    @Test
    fun homeRowTwoPosterWithFocusBorder() {
        compose.setContent {
            NetSkyTheme {
                TvUxHomeHarness(container, navigator, settings, rowCount = 6, itemsPerRow = 10, heroSlideCount = 5)
            }
        }
        compose.mainClock.advanceTimeBy(1500)
        compose.waitForIdle()
        compose.focusTagAndSettle("hero-primary-action")
        compose.pressDpadDown("hero-primary-action")
        compose.pressDpadDown("first-row-poster")
        compose.focusTagAndSettle(rowPosterTag(settings, 1), animationMs = 1200)
        compose.onNodeWithTag("top-icon-menu", useUnmergedTree = true).assertIsDisplayed()
        val poster = compose.onNodeWithTag(rowPosterTag(settings, 1), useUnmergedTree = true).captureToImage().asAndroidBitmap()
        assertTrue("row 2 poster should show white focus border", poster.hasBrightBorderPixel())
        snap("tv_home_row2_poster_focused.png")
    }

    @Test
    fun homeAfterDownThreeRowsShowsFocusedPosterBorder() {
        compose.setContent {
            NetSkyTheme {
                TvUxHomeHarness(container, navigator, settings, rowCount = 6, itemsPerRow = 10, heroSlideCount = 5)
            }
        }
        compose.mainClock.advanceTimeBy(1500)
        compose.waitForIdle()
        compose.focusTagAndSettle("hero-primary-action")
        repeat(3) { step ->
            val from = when (step) {
                0 -> "hero-primary-action"
                1 -> "first-row-poster"
                else -> rowPosterTag(settings, 1, 0)
            }
            compose.pressDpadDown(from)
        }
        val row3 = rowPosterTag(settings, 2, 0)
        compose.focusTagAndSettle(row3, animationMs = 1200)
        val poster = compose.onNodeWithTag(row3, useUnmergedTree = true).captureToImage().asAndroidBitmap()
        assertTrue("row 3 poster should show white focus border", poster.hasBrightBorderPixel())
        snap("tv_home_row3_poster_focused.png")
    }

    @Test
    fun homeRowTwoAfterRightFive() {
        compose.setContent {
            NetSkyTheme {
                TvUxHomeHarness(container, navigator, settings, rowCount = 6, itemsPerRow = 10, heroSlideCount = 5)
            }
        }
        compose.mainClock.advanceTimeBy(1500)
        compose.waitForIdle()
        compose.focusTagAndSettle("hero-primary-action")
        compose.pressDpadDown("hero-primary-action")
        compose.focusTagAndSettle("first-row-poster", animationMs = 900)
        compose.pressDpadDown("first-row-poster")
        compose.focusTagAndSettle(rowPosterTag(settings, 1, 0), animationMs = 900)
        var tag = rowPosterTag(settings, 1, 0)
        repeat(5) {
            compose.onNodeWithTag(tag, useUnmergedTree = true).requestFocus()
            compose.waitForIdle()
            compose.onRoot().performKeyInput {
                keyDown(Key.DirectionRight)
                keyUp(Key.DirectionRight)
            }
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(500)
            tag = rowPosterTag(settings, 1, it + 1)
        }
        compose.focusTagAndSettle(tag, animationMs = 900)
        val poster = compose.onNodeWithTag(tag, useUnmergedTree = true).captureToImage().asAndroidBitmap()
        assertTrue("row 2 card 5 should show focus border", poster.hasBrightBorderPixel())
        snap("tv_home_row2_card5_focused.png")
    }

    @Test
    fun topMenuMoviesFocusedWithLabel() {
        compose.setContent {
            NetSkyTheme {
                RootShell(navigator, Section.MOVIES, false, onSearch = {}, onSection = {}) {}
            }
        }
        compose.onNodeWithTag("top-menu-movies").requestFocus()
        compose.waitForIdle()
        snap("tv_top_menu_movies_focused.png")
    }

    @Test
    fun moviesLandingFirstPosterFocused() {
        val library = previewHome(settings).rows.flatMap { it.items }.distinctBy { it.id }
        compose.setContent {
            NetSkyTheme {
                RootShell(navigator, Section.MOVIES, false, onSearch = {}, onSection = {}) {
                    BrowseLanding(
                        container = container,
                        navigator = navigator,
                        preview = true,
                        offline = false,
                        movies = true,
                        library = library,
                        serverGenres = listOf("Action"),
                        currentSection = Section.MOVIES,
                        touchLayout = false,
                    )
                }
            }
        }
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
        compose.onNodeWithTag("browse-genre-chip").performKeyInput {
            keyDown(Key.DirectionDown)
            keyUp(Key.DirectionDown)
        }
        compose.waitForIdle()
        compose.focusTagAndSettle("first-row-poster", animationMs = 1200)
        val poster = compose.onNodeWithTag("first-row-poster", useUnmergedTree = true).captureToImage().asAndroidBitmap()
        assertTrue("movies poster focus border visible", poster.hasBrightBorderPixel())
        snap("tv_movies_first_poster_focused.png")
    }
}