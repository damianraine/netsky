package tv.netsky.app.ui

import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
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
import tv.netsky.core.catalog.HeroSlide
import tv.netsky.core.catalog.HeroSlideKind
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.model.NetSkySettings

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28], qualifiers = "w960dp-h540dp-television-notouch")
class TvUxScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestHostActivity>()

    private lateinit var container: AppContainer
    private lateinit var navigator: Navigator

    @Before
    fun television() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_TOUCHSCREEN, false)
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        container = AppContainer(context)
        navigator = Navigator()
    }

    private fun snap(name: String) {
        val dir = File("src/test/snapshots")
        dir.mkdirs()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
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
        compose.mainClock.advanceTimeBy(350)
        compose.waitForIdle()
    }

    @Test
    fun homeHeroFocused() {
        val settings = NetSkySettings()
        val slide = HeroSlide(MediaItem("h", "Hero", MediaType.MOVIE), HeroSlideKind.NEWLY_ADDED)
        val rows = previewHome(settings).rows.take(5)
        tvShell(Section.HOME) {
            val listState = rememberLazyListState()
            val scope = rememberCoroutineScope()
            val scrollLock = Modifier.tvResetHomeScrollOnFocus(true, listState, scope)
            TvHomeScrollHost(enabled = true) {
                LazyColumn(Modifier.fillMaxSize(), state = listState) {
                    item {
                        HeroCarousel(
                            slides = listOf(slide),
                            container = container,
                            navigator = navigator,
                            preview = true,
                            slideIndex = 0,
                            onSlideIndexChange = {},
                            onOpenDetail = {},
                            touchLayout = false,
                            sideRailVisible = true,
                            menuOpen = false,
                            onOpenMenu = {},
                            modifier = Modifier.padding(top = TvSafeArea.contentTop),
                            tvScrollLockModifier = scrollLock,
                        )
                    }
                    items(rows, key = { it.id }) { row ->
                        val i = rows.indexOf(row)
                        Box(Modifier.tvRowPivotOnFocus(listState, i + 1, true)) {
                            PosterRow(
                                row.title,
                                row.items.take(8),
                                container,
                                preview = true,
                                tvSuppressVerticalBringIntoView = i == 0,
                                tvScrollLockModifier = if (i == 0) scrollLock else Modifier,
                            ) {}
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("hero-primary-action").requestFocus()
        compose.waitForIdle()
        snap("tv_ux_home_hero_focused.png")
    }

    @Test
    fun moviesLeftPosterFocused() {
        val settings = NetSkySettings()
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
        compose.onNodeWithTag("first-row-poster", useUnmergedTree = true).requestFocus()
        compose.waitForIdle()
        snap("tv_ux_movies_first_poster.png")
    }

    @Test
    fun moviesRailOpen() {
        val settings = NetSkySettings()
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
        compose.onNodeWithTag("browse-genre-chip").requestFocus()
        compose.onNodeWithTag("browse-genre-chip").performKeyInput {
            keyDown(Key.DirectionLeft)
            keyUp(Key.DirectionLeft)
        }
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
        snap("tv_ux_movies_rail_open.png")
    }

    @Test
    fun homeRowThreeFocused() {
        val settings = NetSkySettings()
        val slide = HeroSlide(MediaItem("h", "Hero", MediaType.MOVIE), HeroSlideKind.NEWLY_ADDED)
        val rows = previewHome(settings).rows.take(5)
        tvShell(Section.HOME) {
            val listState = rememberLazyListState()
            val scope = rememberCoroutineScope()
            val scrollLock = Modifier.tvResetHomeScrollOnFocus(true, listState, scope)
            TvHomeScrollHost(enabled = true) {
                LazyColumn(Modifier.fillMaxSize(), state = listState) {
                    item {
                        HeroCarousel(
                            slides = listOf(slide),
                            container = container,
                            navigator = navigator,
                            preview = true,
                            slideIndex = 0,
                            onSlideIndexChange = {},
                            onOpenDetail = {},
                            touchLayout = false,
                            sideRailVisible = true,
                            menuOpen = false,
                            onOpenMenu = {},
                            modifier = Modifier.padding(top = TvSafeArea.contentTop),
                            tvScrollLockModifier = scrollLock,
                        )
                    }
                    items(rows, key = { it.id }) { row ->
                        val i = rows.indexOf(row)
                        Box(Modifier.tvRowPivotOnFocus(listState, i + 1, true)) {
                            PosterRow(
                                row.title,
                                row.items.take(8),
                                container,
                                preview = true,
                                tvSuppressVerticalBringIntoView = i == 0,
                                tvScrollLockModifier = if (i == 0) scrollLock else Modifier,
                            ) {}
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("hero-primary-action").requestFocus()
        repeat(3) {
            compose.onNodeWithTag("hero-primary-action").performKeyInput {
                keyDown(Key.DirectionDown)
                keyUp(Key.DirectionDown)
            }
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(400)
        }
        snap("tv_ux_home_row3_focused.png")
    }
}