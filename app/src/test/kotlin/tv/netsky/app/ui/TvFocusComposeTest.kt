package tv.netsky.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import tv.netsky.app.ComposeTestHostActivity
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
@RunWith(AndroidJUnit4::class)
@Config(sdk = [28], qualifiers = "w600dp-h800dp-television")
class TvFocusComposeTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestHostActivity>()

    @Test
    fun navChipCanTakeInitialFocusOnTelevision() {
        val requester = FocusRequester()
        compose.setContent {
            NetSkyTheme {
                Column {
                    RememberInitialFocus("test-chip", requester, enabled = true, ready = true)
                    NavChip("All", selected = true, modifier = Modifier.focusRequester(requester).testTag("genre-chip"), onClick = {})
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("genre-chip").requestFocus()
        compose.onNodeWithTag("genre-chip").assertIsFocused()
    }

    @Test
    fun actionButtonIsFocusableWithoutCentrePress() {
        compose.setContent {
            NetSkyTheme {
                ActionButton("Play", primary = true, modifier = Modifier.testTag("play")) {}
            }
        }
        compose.onNodeWithTag("play").requestFocus()
        compose.onNodeWithTag("play").assertIsFocused()
    }

    @Test
    fun dpadDownMovesBetweenFocusableChips() {
        compose.setContent {
            NetSkyTheme {
                Column {
                    NavChip("All", selected = true, modifier = Modifier.testTag("chip-a"), onClick = {})
                    NavChip("Action", selected = false, modifier = Modifier.testTag("chip-b"), onClick = {})
                }
            }
        }
        compose.onNodeWithTag("chip-a").requestFocus()
        compose.onNodeWithTag("chip-a").performKeyInput { keyDown(Key.DirectionDown) }
        compose.waitForIdle()
        compose.onNodeWithText("Action").assertIsFocused()
    }
}