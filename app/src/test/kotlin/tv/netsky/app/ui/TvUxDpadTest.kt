package tv.netsky.app.ui

import android.content.pm.PackageManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.requestFocus
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import tv.netsky.app.AppContainer
import tv.netsky.app.ComposeTestHostActivity
import tv.netsky.core.model.NetSkySettings
import tv.netsky.core.model.OnDemandHome
import tv.netsky.core.navigation.HomeBack
import tv.netsky.core.navigation.HomeBackAction

@RunWith(AndroidJUnit4::class)
@Config(sdk = [28], qualifiers = "w960dp-h540dp-television-notouch")
class TvUxDpadTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestHostActivity>()

    private lateinit var container: AppContainer
    private lateinit var navigator: Navigator
    private val settings = NetSkySettings()
    private lateinit var home: OnDemandHome

    @Before
    fun television() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_TOUCHSCREEN, false)
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        TvUxTestHooks.reset()
        container = AppContainer(context)
        navigator = Navigator()
        navigator.replace(Route.Home(Section.HOME))
        home = buildTvUxOnDemandHome(settings, rowCount = 6, itemsPerRow = 10)
        TvUxHomeListStateSlot.state = null
    }

    private fun AndroidComposeTestRule<*, ComposeTestHostActivity>.mountRealHome() {
        setContent {
            NetSkyTheme {
                TvUxRealHomeScreen(container, navigator, settings, home)
            }
        }
        mainClock.advanceTimeBy(1500)
        waitForIdle()
    }

    private fun AndroidComposeTestRule<*, ComposeTestHostActivity>.navigateDownToRow(rowIndex: Int) {
        focusTagAndSettle("hero-primary-action")
        var previousTag = "hero-primary-action"
        for (row in 0..rowIndex) {
            pressDpadDown(previousTag)
            val dest = if (row == 0) "first-row-poster" else rowPosterTag(home, row, 0)
            focusTagAndSettle(dest, animationMs = 700)
            previousTag = dest
        }
    }

    private fun AndroidComposeTestRule<*, ComposeTestHostActivity>.assertFocusedBelowTopMenu(tag: String) {
        onNodeWithTag(tag, useUnmergedTree = true).assertIsFocused()
        val top = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        assertTrue(top >= TvSafeArea.pinnedMenuHeight.value - 2f)
    }

    @Test
    fun homeBackFromContentFocusesTopMenuNotExit() {
        assertEquals(HomeBackAction.FOCUS_TOP_MENU, HomeBack.decide(false, true, true, true, false))
        assertEquals(HomeBackAction.CONFIRM_EXIT, HomeBack.decide(false, true, true, true, true))
    }

    @Test
    fun onOpenHeroPlayIsFocused() {
        compose.mountRealHome()
        compose.onNodeWithTag("hero-primary-action", useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun heroBannerPresentOnFirstFrame() {
        compose.mountRealHome()
        compose.onNodeWithTag("hero-root", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun downFromHeroThroughSixRowsStableFocus() {
        compose.mountRealHome()
        val listState = TvUxHomeListStateSlot.state!!
        var previousTag = "hero-primary-action"
        for (row in 0 until 6) {
            compose.pressDpadDown(previousTag)
            val dest = if (row == 0) "first-row-poster" else rowPosterTag(home, row, 0)
            compose.focusTagAndSettle(dest, animationMs = 700)
            compose.assertFocusedBelowTopMenu(dest)
            val scrollBefore = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
            compose.mainClock.advanceTimeBy(3000)
            compose.waitForIdle()
            compose.onNodeWithTag(dest, useUnmergedTree = true).assertIsFocused()
            assertEquals(scrollBefore, listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset)
            previousTag = dest
        }
    }

    @Test
    fun delayedHeroEnrichmentDoesNotStealFocus() {
        val pool = home.rows.flatMap { it.items }.distinctBy { it.id }
        TvUxTestHooks.similarItemsDelayMs = 2000
        TvUxTestHooks.similarItemsHandler = { _, limit -> pool.take(limit) }
        compose.mountRealHome()
        compose.focusTagAndSettle("hero-primary-action")
        compose.pressDpadDown("hero-primary-action")
        val row1 = "first-row-poster"
        compose.focusTagAndSettle(row1, animationMs = 700)
        val listState = TvUxHomeListStateSlot.state!!
        val scrollBefore = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        compose.mainClock.advanceTimeBy(2500)
        compose.waitForIdle()
        compose.onNodeWithTag(row1, useUnmergedTree = true).assertIsFocused()
        assertEquals(scrollBefore, listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset)
    }

    @Test
    fun librarySyncDoesNotMoveFocusOrScroll() {
        compose.mountRealHome()
        compose.navigateDownToRow(3)
        val focused = rowPosterTag(home, 3, 0)
        val listState = TvUxHomeListStateSlot.state!!
        val scrollBefore = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        val resume = home.rows.firstOrNull { it.id == "resume" }
        val pool = home.rows.flatMap { it.items }.distinctBy { it.id }
        val updated = if (resume != null) {
            val extra = pool.filter { it.id !in resume.items.map { i -> i.id } }.take(3)
            home.copy(
                rows = home.rows.map { row ->
                    if (row.id == "resume") row.copy(items = resume.items + extra) else row
                },
            )
        } else {
            home
        }
        compose.runOnUiThread { container.catalog.publishHome(updated) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1500)
        compose.waitForIdle()
        compose.onNodeWithTag(focused, useUnmergedTree = true).assertIsFocused()
        assertEquals(scrollBefore, listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset)
    }

    @Test
    fun rightThreeTimesFocusesFourthPosterInFirstRow() {
        compose.mountRealHome()
        compose.focusTagAndSettle("first-row-poster")
        repeat(3) { compose.dpadRight() }
        compose.onNodeWithTag(rowPosterTag(home, 0, 3), useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun horizontalNavigationStaysInsideSecondRow() {
        compose.mountRealHome()
        compose.navigateDownToRow(1)
        repeat(5) {
            compose.onNodeWithTag(
                if (it == 0) rowPosterTag(home, 1, 0) else rowPosterTag(home, 1, it),
                useUnmergedTree = true,
            ).performKeyInput {
                keyDown(Key.DirectionRight)
                keyUp(Key.DirectionRight)
            }
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(500)
            compose.onNodeWithTag(rowPosterTag(home, 1, it + 1), useUnmergedTree = true).assertIsFocused()
        }
    }

    @Test
    fun focusRestorerReturnsToLastCardInRow() {
        compose.mountRealHome()
        compose.navigateDownToRow(1)
        repeat(5) { compose.dpadRight() }
        compose.onNodeWithTag(rowPosterTag(home, 1, 5), useUnmergedTree = true).assertIsFocused()
        compose.pressDpadDown(rowPosterTag(home, 1, 5))
        compose.focusTagAndSettle(rowPosterTag(home, 2, 0), animationMs = 700)
        compose.pressDpadUp(rowPosterTag(home, 2, 0))
        compose.focusTagAndSettle(rowPosterTag(home, 1, 5), animationMs = 700)
        compose.onNodeWithTag(rowPosterTag(home, 1, 5), useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun upFromRowOneReturnsToHeroThenMenu() {
        compose.mountRealHome()
        compose.pressDpadDown("hero-primary-action")
        compose.focusTagAndSettle("first-row-poster", animationMs = 700)
        compose.pressDpadUp("first-row-poster")
        compose.focusTagAndSettle("hero-primary-action", animationMs = 700)
        compose.pressDpadUp("hero-primary-action")
        compose.onNodeWithTag("top-menu-home", useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun carouselTimerDoesNotMoveFocusOrScrollWhileRowFocused() {
        compose.mountRealHome()
        val listState = TvUxHomeListStateSlot.state!!
        compose.navigateDownToRow(2)
        val focused = rowPosterTag(home, 2, 0)
        val scrollBefore = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        compose.mainClock.advanceTimeBy(20_000)
        compose.waitForIdle()
        compose.onNodeWithTag(focused, useUnmergedTree = true).assertIsFocused()
        assertEquals(scrollBefore, listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset)
    }

    @Test
    fun detailBackRestoresPosterOnce() {
        compose.mountRealHome()
        compose.navigateDownToRow(2)
        repeat(2) { compose.dpadRight() }
        val poster = rowPosterTag(home, 2, 2)
        compose.focusTagAndSettle(poster, animationMs = 700)
        val itemId = home.rows[2].items[2].id
        compose.runOnUiThread { navigator.push(Route.Detail(itemId)) }
        compose.waitForIdle()
        compose.runOnUiThread { navigator.back() }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag(poster, useUnmergedTree = true).assertIsFocused()
        compose.mainClock.advanceTimeBy(3000)
        compose.waitForIdle()
        compose.onNodeWithTag(poster, useUnmergedTree = true).assertIsFocused()
        compose.pressDpadDown(poster)
        compose.focusTagAndSettle(rowPosterTag(home, 3, 0), animationMs = 700)
        compose.mainClock.advanceTimeBy(2000)
        compose.waitForIdle()
        compose.onNodeWithTag(rowPosterTag(home, 3, 0), useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun browsingDoesNotReapplyStaleFocusRestoreAfterScrollAway() {
        compose.mountRealHome()
        compose.navigateDownToRow(1)
        repeat(3) { compose.dpadRight() }
        var tag = rowPosterTag(home, 1, 3)
        compose.focusTagAndSettle(tag, animationMs = 700)
        for (row in 2..4) {
            compose.pressDpadDown(tag)
            tag = rowPosterTag(home, row, 0)
            compose.focusTagAndSettle(tag, animationMs = 700)
        }
        compose.mainClock.advanceTimeBy(3000)
        compose.waitForIdle()
        compose.onNodeWithTag(rowPosterTag(home, 4, 0), useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun leftRightAcrossTopMenuIcons() {
        compose.setContent {
            NetSkyTheme {
                RootShell(navigator, Section.HOME, false, onSearch = {}, onSection = {}) {}
            }
        }
        compose.onNodeWithTag("top-menu-home").requestFocus()
        compose.onNodeWithTag("top-menu-home").performKeyInput {
            keyDown(Key.DirectionRight)
            keyUp(Key.DirectionRight)
        }
        compose.waitForIdle()
        compose.onNodeWithTag("top-menu-movies").assertIsFocused()
    }
}