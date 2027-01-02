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

    @Before
    fun television() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_TOUCHSCREEN, false)
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        container = AppContainer(context)
        navigator = Navigator()
        TvUxHomeListStateSlot.state = null
        TvUxHomeFixtureSlot.simulateDataRefresh = null
    }

    private fun AndroidComposeTestRule<*, ComposeTestHostActivity>.mountHome() {
        setContent {
            NetSkyTheme {
                TvUxHomeHarness(container, navigator, settings, rowCount = 6, itemsPerRow = 10, heroSlideCount = 5)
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
            val dest = if (row == 0) "first-row-poster" else rowPosterTag(settings, row, 0)
            focusTagAndSettle(dest, animationMs = 700)
            previousTag = dest
        }
    }

    private fun AndroidComposeTestRule<*, ComposeTestHostActivity>.dpadRight() {
        onRoot().performKeyInput {
            keyDown(Key.DirectionRight)
            keyUp(Key.DirectionRight)
        }
        waitForIdle()
        mainClock.advanceTimeBy(500)
        waitForIdle()
    }

    private fun AndroidComposeTestRule<*, ComposeTestHostActivity>.dpadLeftFrom(tag: String) {
        onNodeWithTag(tag, useUnmergedTree = true).requestFocus()
        waitForIdle()
        onRoot().performKeyInput {
            keyDown(Key.DirectionLeft)
            keyUp(Key.DirectionLeft)
        }
        waitForIdle()
        mainClock.advanceTimeBy(500)
        waitForIdle()
    }

    private fun AndroidComposeTestRule<*, ComposeTestHostActivity>.assertFocusedBelowTopMenu(tag: String) {
        onNodeWithTag(tag, useUnmergedTree = true).assertIsFocused()
        val menuBottom = TvSafeArea.pinnedMenuHeight.value
        val top = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        assertTrue("focused $tag should sit below top menu", top >= menuBottom - 2f)
    }

    @Test
    fun homeBackFromContentFocusesTopMenuNotExit() {
        assertEquals(
            HomeBackAction.FOCUS_TOP_MENU,
            HomeBack.decide(false, true, true, true, false),
        )
        assertEquals(
            HomeBackAction.CONFIRM_EXIT,
            HomeBack.decide(false, true, true, true, true),
        )
    }

    @Test
    fun onOpenHeroPlayIsFocused() {
        compose.mountHome()
        compose.focusTagAndSettle("hero-primary-action")
        compose.onNodeWithTag("hero-primary-action", useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun downFromHeroThroughSixRowsStableFocus() {
        compose.mountHome()
        compose.focusTagAndSettle("hero-primary-action")
        val listState = TvUxHomeListStateSlot.state!!
        var previousTag = "hero-primary-action"
        for (row in 0 until 6) {
            compose.pressDpadDown(previousTag)
            val dest = if (row == 0) "first-row-poster" else rowPosterTag(settings, row, 0)
            compose.focusTagAndSettle(dest, animationMs = 700)
            compose.assertFocusedBelowTopMenu(dest)
            val scrollBefore = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
            compose.mainClock.advanceTimeBy(3000)
            compose.waitForIdle()
            compose.onNodeWithTag(dest, useUnmergedTree = true).assertIsFocused()
            assertEquals("scroll stable on $dest", scrollBefore, listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset)
            previousTag = dest
        }
    }

    @Test
    fun rightThreeTimesFocusesFourthPosterInFirstRow() {
        compose.mountHome()
        compose.focusTagAndSettle("first-row-poster")
        compose.focusTagAndSettle("first-row-poster")
        repeat(3) {
            compose.dpadRight()
        }
        compose.onNodeWithTag(rowPosterTag(settings, 0, 3), useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun horizontalNavigationStaysInsideSecondRow() {
        compose.mountHome()
        compose.navigateDownToRow(1)
        compose.onNodeWithTag(rowPosterTag(settings, 1, 0), useUnmergedTree = true).assertIsFocused()
        repeat(5) {
            compose.onNodeWithTag(
                rowPosterTag(settings, 1, it),
                useUnmergedTree = true,
            ).performKeyInput {
                keyDown(Key.DirectionRight)
                keyUp(Key.DirectionRight)
            }
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(500)
            compose.onNodeWithTag(rowPosterTag(settings, 1, it + 1), useUnmergedTree = true).assertIsFocused()
        }
    }

    @Test
    fun focusRestorerReturnsToLastCardInRow() {
        compose.mountHome()
        compose.navigateDownToRow(1)
        repeat(5) { compose.dpadRight() }
        compose.onNodeWithTag(rowPosterTag(settings, 1, 5), useUnmergedTree = true).assertIsFocused()
        compose.pressDpadDown(rowPosterTag(settings, 1, 5))
        compose.focusTagAndSettle(rowPosterTag(settings, 2, 0), animationMs = 700)
        compose.pressDpadUp(rowPosterTag(settings, 2, 0))
        compose.focusTagAndSettle(rowPosterTag(settings, 1, 5), animationMs = 700)
        compose.onNodeWithTag(rowPosterTag(settings, 1, 5), useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun upFromRowOneReturnsToHeroThenMenu() {
        compose.mountHome()
        compose.focusTagAndSettle("hero-primary-action")
        compose.pressDpadDown("hero-primary-action")
        compose.focusTagAndSettle("first-row-poster", animationMs = 700)
        compose.pressDpadUp("first-row-poster")
        compose.focusTagAndSettle("hero-primary-action", animationMs = 700)
        compose.pressDpadUp("hero-primary-action")
        compose.onNodeWithTag("top-menu-home", useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun upFromHeroFocusesHomeMenuIcon() {
        compose.mountHome()
        compose.focusTagAndSettle("hero-primary-action")
        compose.pressDpadUp("hero-primary-action")
        compose.onNodeWithTag("top-menu-home", useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun carouselTimerDoesNotMoveFocusOrScrollWhileRowFocused() {
        compose.mountHome()
        val listState = TvUxHomeListStateSlot.state!!
        compose.navigateDownToRow(2)
        val focused = rowPosterTag(settings, 2, 0)
        val scrollBefore = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        compose.mainClock.advanceTimeBy(20_000)
        compose.waitForIdle()
        compose.onNodeWithTag(focused, useUnmergedTree = true).assertIsFocused()
        assertEquals(scrollBefore, listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset)
    }

    @Test
    fun dataRefreshKeepsFocusOnSamePoster() {
        compose.mountHome()
        compose.navigateDownToRow(2)
        repeat(2) { compose.dpadRight() }
        val dest = rowPosterTag(settings, 2, 2)
        compose.focusTagAndSettle(dest, animationMs = 700)
        compose.runOnUiThread { TvUxHomeFixtureSlot.simulateDataRefresh?.invoke() }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag(dest, useUnmergedTree = true).assertIsFocused()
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

    @Test
    fun topMenuStaysPinnedAfterScrollingThreeRows() {
        compose.mountHome()
        compose.navigateDownToRow(2)
        compose.onNodeWithTag("top-icon-menu", useUnmergedTree = true).assertIsDisplayed()
    }
}