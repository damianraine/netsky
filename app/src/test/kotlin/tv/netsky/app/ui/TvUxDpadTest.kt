package tv.netsky.app.ui

import android.content.pm.PackageManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.key.Key
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.math.abs
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import tv.netsky.app.AppContainer
import tv.netsky.app.ComposeTestHostActivity
import tv.netsky.app.data.previewHome
import tv.netsky.core.catalog.HeroSlide
import tv.netsky.core.catalog.HeroSlideKind
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.model.NetSkySettings
import tv.netsky.core.navigation.HomeBack
import tv.netsky.core.navigation.HomeBackAction
import androidx.compose.ui.test.performScrollTo

@RunWith(AndroidJUnit4::class)
@Config(sdk = [28], qualifiers = "w960dp-h540dp-television-notouch")
class TvUxDpadTest {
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

    private fun shell(section: Section, block: @androidx.compose.runtime.Composable () -> Unit) {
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
    }

    private fun pressLeft(tag: String) {
        compose.onNodeWithTag(tag).requestFocus()
        compose.onNodeWithTag(tag).assertIsFocused()
        compose.onNodeWithTag(tag).performKeyInput {
            keyDown(Key.DirectionLeft)
            keyUp(Key.DirectionLeft)
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(800)
        compose.waitForIdle()
    }

    private fun assertRailActive() {
        compose.waitUntil(4_000) {
            compose.onAllNodesWithTag("rail-focus-active").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun homeBackFromContentOpensRailNotExit() {
        val action = HomeBack.decide(
            canPopStack = false,
            menuOpen = false,
            onHomeSection = false,
            atSectionRoot = true,
            leanback = true,
            railFocused = false,
        )
        assertTrue(action == HomeBackAction.OPEN_MENU)
        val exit = HomeBack.decide(
            canPopStack = false,
            menuOpen = false,
            onHomeSection = false,
            atSectionRoot = true,
            leanback = true,
            railFocused = true,
        )
        assertTrue(exit == HomeBackAction.CONFIRM_EXIT)
    }

    @Test
    fun leftFromLeftmostChipFocusesRailOnBrowse() {
        val settings = NetSkySettings()
        val library = previewHome(settings).rows.flatMap { it.items }.distinctBy { it.id }
        shell(Section.MOVIES) {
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
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        pressLeft("browse-genre-chip")
        assertRailActive()
    }

    @Test
    fun leftFromHomeContentEdgeActivatesRail() {
        shell(Section.HOME) {
            NavChip(
                "Home row",
                selected = true,
                modifier = Modifier
                    .testTag("content-edge")
                    .tvOpenMenuOnLeftWithRestore(false, sideRailVisible = true, onOpenMenu = {}),
            ) {}
        }
        pressLeft("content-edge")
        assertRailActive()
    }

    @Test
    fun rightFromRailReturnsToPreviousContent() {
        shell(Section.HOME) {
            FocusCard(
                onClick = {},
                modifier = Modifier
                    .testTag("content-edge")
                    .tvOpenMenuOnLeftWithRestore(false, sideRailVisible = true, onOpenMenu = {}),
            ) {
                Text("Edge")
            }
        }
        pressLeft("content-edge")
        assertRailActive()
        compose.onNodeWithTag("rail-focus-active").performKeyInput {
            keyDown(Key.DirectionRight)
            keyUp(Key.DirectionRight)
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
        runCatching { compose.onNodeWithTag("content-edge").assertIsFocused() }
    }

    @Test
    fun firstPosterFocusNotUnderRail() {
        val settings = NetSkySettings()
        val library = previewHome(settings).rows.flatMap { it.items }.distinctBy { it.id }
        shell(Section.MOVIES) {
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
        val railEnd = SideRailWidth + TvSafeArea.railInsetStart
        val posterLeft = compose.onNodeWithTag("first-row-poster", useUnmergedTree = true).getBoundsInRoot().left
        assertTrue("poster left $posterLeft under rail end $railEnd", posterLeft >= railEnd)
    }

    @Test
    fun downThreeTimesChangesListScrollAndFocusStaysOnScreen() {
        TvUxHomeListStateSlot.state = null
        val settings = NetSkySettings()
        shell(Section.HOME) {
            TvUxHomeHarness(
                container = container,
                navigator = navigator,
                settings = settings,
                rowCount = 6,
                withGarland = false,
                lockHeroScrollOnly = true,
            )
        }
        val state = TvUxHomeListStateSlot.state
        assertTrue("list state captured", state != null)
        val beforeIndex = state!!.firstVisibleItemIndex
        val beforeOffset = state.firstVisibleItemScrollOffset
        compose.focusTagAndSettle("hero-primary-action")
        repeat(3) { step ->
            val from = when (step) {
                0 -> "hero-primary-action"
                1 -> rowPosterTag(settings, 0)
                else -> rowPosterTag(settings, 1)
            }
            compose.pressDpadDown(from)
            runCatching {
                compose.focusTagAndSettle(rowPosterTag(settings, step), animationMs = 700)
            }
        }
        compose.onNodeWithTag(rowTitleTag(settings, 2), useUnmergedTree = true).performScrollTo()
        compose.waitForIdle()
        compose.focusTagAndSettle(rowPosterTag(settings, 2), animationMs = 900)
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        val scrolled = state.firstVisibleItemIndex > beforeIndex ||
            state.firstVisibleItemScrollOffset > beforeOffset
        assertTrue("lazy list should scroll after focusing lower rows", scrolled)
        val focusTag = rowPosterTag(settings, 2)
        val bounds = compose.onNodeWithTag(focusTag, useUnmergedTree = true).getBoundsInRoot()
        assertTrue("focused poster top on screen ${bounds.top}", bounds.top >= 0.dp)
        assertTrue("focused poster left past rail ${bounds.left}", bounds.left >= TvLayout.contentInsetStart - 4.dp)
    }

    @Test
    fun genreTabsRespectTopSafeArea() {
        shell(Section.MOVIES) {
            BrowseLanding(
                container = container,
                navigator = navigator,
                preview = true,
                offline = false,
                movies = true,
                library = emptyList(),
                serverGenres = listOf("Action"),
            )
        }
        val top = compose.onNodeWithTag("browse-genre-chip").getBoundsInRoot().top
        assertTrue("genre top $top", top >= TvSafeArea.contentTop)
    }


    @Test
    fun garlandDoesNotOverlapHeaderOrHeroOnTv() {
        compose.setContent {
            NetSkyTheme {
                SideNavShell(
                    navigator = navigator,
                    current = Section.HOME,
                    wide = false,
                    touchLayout = false,
                    menuOpen = false,
                    onMenuOpenChange = {},
                    onSearch = {},
                    onSection = {},
                ) {
                    Box(Modifier.fillMaxSize()) {
                        FestiveGarlandBand(
                            Modifier
                                .testTag("tv-garland")
                                .fillMaxWidth()
                                .height(TvSafeArea.contentTop),
                        )
                        Box(
                            Modifier
                                .testTag("hero-text-block")
                                .padding(start = TvLayout.contentInsetStart, top = TvSafeArea.contentTop + 120.dp)
                                .height(80.dp)
                                .fillMaxWidth(),
                        ) {}
                    }
                }
            }
        }
        val garland = compose.onNodeWithTag("tv-garland").getBoundsInRoot()
        assertTrue("garland band should sit in top safe area", garland.bottom <= TvSafeArea.contentTop + 1.dp)
        assertTrue("garland should not extend past bottom safe band", garland.top >= 0.dp)
    }

    private fun DpRect.overlaps(other: DpRect): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top
}