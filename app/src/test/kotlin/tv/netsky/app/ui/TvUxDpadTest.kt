package tv.netsky.app.ui

import android.content.pm.PackageManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithTag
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
import tv.netsky.app.data.previewHome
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
    }

    @Test
    fun homeBackFromContentFocusesTopMenuNotExit() {
        val action = HomeBack.decide(
            canPopStack = false,
            onHomeSection = true,
            atSectionRoot = true,
            leanback = true,
            topMenuFocused = false,
        )
        assertEquals(HomeBackAction.FOCUS_TOP_MENU, action)
        val exit = HomeBack.decide(
            canPopStack = false,
            onHomeSection = true,
            atSectionRoot = true,
            leanback = true,
            topMenuFocused = true,
        )
        assertEquals(HomeBackAction.CONFIRM_EXIT, exit)
    }

    @Test
    fun upFromHeroFocusesHomeMenuIcon() {
        TvUxHomeListStateSlot.state = null
        compose.setContent {
            NetSkyTheme {
                TvUxHomeHarness(container, navigator, settings, rowCount = 6)
            }
        }
        compose.focusTagAndSettle("hero-primary-action")
        compose.pressDpadUp("hero-primary-action")
        compose.onNodeWithTag("top-menu-home", useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun leftRightAcrossTopMenuIcons() {
        compose.setContent {
            NetSkyTheme {
                RootShell(
                    navigator = navigator,
                    current = Section.HOME,
                    touchLayout = false,
                    onSearch = {},
                    onSection = {},
                ) {}
            }
        }
        compose.onNodeWithTag("top-menu-home").requestFocus()
        compose.onNodeWithTag("top-menu-home").performKeyInput {
            keyDown(Key.DirectionRight)
            keyUp(Key.DirectionRight)
        }
        compose.waitForIdle()
        compose.onNodeWithTag("top-menu-movies").assertIsFocused()
        compose.onNodeWithTag("top-menu-movies").performKeyInput {
            keyDown(Key.DirectionLeft)
            keyUp(Key.DirectionLeft)
        }
        compose.waitForIdle()
        compose.onNodeWithTag("top-menu-home").assertIsFocused()
    }

    @Test
    fun downFromHeroThroughThreeRowsDoesNotSnapBack() {
        TvUxHomeListStateSlot.state = null
        compose.setContent {
            NetSkyTheme {
                TvUxHomeHarness(container, navigator, settings, rowCount = 6)
            }
        }
        val state = TvUxHomeListStateSlot.state
        assertTrue(state != null)
        compose.mainClock.advanceTimeBy(1500)
        compose.waitForIdle()
        compose.focusTagAndSettle("hero-primary-action")
        repeat(3) { step ->
            val from = when (step) {
                0 -> "hero-primary-action"
                1 -> "first-row-poster"
                else -> rowPosterTag(settings, 1)
            }
            compose.pressDpadDown(from)
            val dest = when (step) {
                0 -> "first-row-poster"
                else -> rowPosterTag(settings, step)
            }
            compose.focusTagAndSettle(dest, animationMs = 700)
        }
        compose.mainClock.advanceTimeBy(2000)
        compose.waitForIdle()
        assertTrue(
            "list should stay scrolled after row 3 focus",
            state!!.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0,
        )
        compose.onNodeWithTag(rowPosterTag(settings, 2), useUnmergedTree = true).assertIsFocused()
    }

    @Test
    fun rightThreeTimesFocusesFourthPosterOnly() {
        TvUxHomeListStateSlot.state = null
        compose.setContent {
            NetSkyTheme {
                TvUxHomeHarness(container, navigator, settings, rowCount = 4)
            }
        }
        compose.focusTagAndSettle("first-row-poster")
        repeat(3) {
            val tag = if (it == 0) "first-row-poster" else rowPosterTag(settings, 0, it)
            compose.onNodeWithTag(tag, useUnmergedTree = true).requestFocus()
            compose.waitForIdle()
            compose.onRoot().performKeyInput {
                keyDown(Key.DirectionRight)
                keyUp(Key.DirectionRight)
            }
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(400)
            compose.waitForIdle()
        }
        compose.onNodeWithTag(rowPosterTag(settings, 0, 3), useUnmergedTree = true).assertIsFocused()
        var firstStillFocused = true
        runCatching { compose.onNodeWithTag(rowPosterTag(settings, 0, 0), useUnmergedTree = true).assertIsFocused() }
            .onFailure { firstStillFocused = false }
        assertTrue(!firstStillFocused)
    }

    @Test
    fun topMenuStaysPinnedAfterScrollingThreeRows() {
        TvUxHomeListStateSlot.state = null
        compose.setContent {
            NetSkyTheme {
                TvUxHomeHarness(container, navigator, settings, rowCount = 6)
            }
        }
        compose.mainClock.advanceTimeBy(1500)
        compose.waitForIdle()
        compose.focusTagAndSettle("hero-primary-action")
        repeat(3) { step ->
            val from = when (step) {
                0 -> "hero-primary-action"
                1 -> "first-row-poster"
                else -> rowPosterTag(settings, 1)
            }
            compose.pressDpadDown(from)
        }
        compose.waitForIdle()
        compose.onNodeWithTag("top-icon-menu", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun onlyOneFocusedNodeAtATime() {
        compose.setContent {
            NetSkyTheme {
                TvUxHomeHarness(container, navigator, settings, rowCount = 4)
            }
        }
        compose.focusTagAndSettle("hero-primary-action")
        compose.onNodeWithTag("hero-primary-action").assertIsFocused()
        compose.mainClock.advanceTimeBy(1500)
        compose.waitForIdle()
        compose.pressDpadDown("hero-primary-action")
        compose.focusTagAndSettle("first-row-poster")
        compose.onNodeWithTag("first-row-poster", useUnmergedTree = true).assertIsFocused()
        var heroFocused = true
        runCatching { compose.onNodeWithTag("hero-primary-action").assertIsFocused() }
            .onFailure { heroFocused = false }
        assertTrue(!heroFocused)
    }
}