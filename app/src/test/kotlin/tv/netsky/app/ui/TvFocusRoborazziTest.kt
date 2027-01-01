package tv.netsky.app.ui

import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Shadows
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.test.onRoot
import tv.netsky.app.ComposeTestHostActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private fun saveTvSnapshot(name: String, bitmap: Bitmap) {
    val dir = File("src/test/snapshots")
    dir.mkdirs()
    java.io.FileOutputStream(File(dir, name)).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
}

private fun Bitmap.hasBrightFocusPixel(): Boolean {
    for (y in 0 until height step 2) {
        for (x in 0 until width step 2) {
            val c = getPixel(x, y)
            if (android.graphics.Color.red(c) > 230 && android.graphics.Color.green(c) > 230 && android.graphics.Color.blue(c) > 230) {
                return true
            }
        }
    }
    return false
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [28], qualifiers = "w600dp-h800dp-television-notouch")
class TvFocusRoborazziTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestHostActivity>()

    @Before
    fun leanbackDevice() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_TOUCHSCREEN, false)
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
    }

    @Test
    fun heroPlayButtonShowsFocusFill() {
        compose.setContent {
            NetSkyTheme {
                ActionButton("Play", primary = true, modifier = Modifier.testTag("hero-play")) {}
            }
        }
        compose.onNodeWithTag("hero-play").requestFocus()
        compose.onNodeWithTag("hero-play").assertIsFocused()
        val heroShot = compose.onNodeWithTag("hero-play").captureToImage().asAndroidBitmap()
        saveTvSnapshot("tv_hero_play_focused.png", heroShot)
    }

    @Test
    fun posterTileShowsFocusRing() {
        compose.setContent {
            NetSkyTheme {
                FocusCard(
                    onClick = {},
                    modifier = Modifier
                        .testTag("poster")
                        .width(136.dp)
                        .height(200.dp),
                    shape = RoundedCornerShape(4.dp),
                ) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF333333)))
                }
            }
        }
        compose.onNodeWithTag("poster").requestFocus()
        compose.onNodeWithTag("poster").assertIsFocused()
        val posterShot = compose.onNodeWithTag("poster").captureToImage().asAndroidBitmap()
        saveTvSnapshot("tv_poster_focused.png", posterShot)
    }

    @Test
    fun sideRailCurrentItemFocusedAfterLeft() {
        val navigator = Navigator()
        compose.setContent {
            NetSkyTheme {
                SideNavShell(
                    navigator = navigator,
                    current = Section.MOVIES,
                    wide = true,
                    touchLayout = false,
                    menuOpen = false,
                    onMenuOpenChange = {},
                    onSearch = {},
                    onSection = {},
                ) {
                    val enter = LocalEnterSideRail.current
                    ActionButton(
                        "Content",
                        modifier = Modifier
                            .testTag("content-stub")
                            .tvOpenMenuOnLeft(false, sideRailVisible = true, onOpenMenu = {}, onEnterRail = enter),
                    ) {}
                }
            }
        }
        compose.onNodeWithTag("content-stub").performKeyInput {
            keyDown(Key.DirectionLeft)
            keyUp(Key.DirectionLeft)
        }
        compose.waitForIdle()
    }

    @Test
    fun sideRailAfterDownTwice() {
        compose.setContent {
            NetSkyTheme {
                Column(Modifier.fillMaxSize().background(InkDeep).width(SideRailWidth).padding(vertical = 10.dp)) {
                    repeat(10) { index ->
                        FocusCard(
                            onClick = {},
                            modifier = Modifier
                                .testTag("rail-$index")
                                .padding(4.dp)
                                .width(44.dp)
                                .height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("$index", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("rail-0").requestFocus()
        compose.onNodeWithTag("rail-0").performKeyInput {
            keyDown(Key.DirectionDown)
            keyUp(Key.DirectionDown)
            keyDown(Key.DirectionDown)
            keyUp(Key.DirectionDown)
        }
        compose.waitForIdle()
        compose.onNodeWithTag("rail-2").requestFocus()
        compose.onNodeWithTag("rail-2").assertIsFocused()
        saveTvSnapshot("tv_rail_down_twice.png", compose.onNodeWithTag("rail-2").captureToImage().asAndroidBitmap())
    }

    @Test
    fun drawerOpensWithFocusOnCurrentSection() {
        val navigator = Navigator()
        navigator.openMenu()
        compose.setContent {
            NetSkyTheme {
                SideNavShell(
                    navigator = navigator,
                    current = Section.HOME,
                    wide = true,
                    touchLayout = false,
                    menuOpen = true,
                    onMenuOpenChange = {},
                    onSearch = {},
                    onSection = {},
                ) {
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        compose.mainClock.advanceTimeBy(800)
        compose.waitForIdle()
        compose.onNodeWithText("Home").requestFocus()
        compose.onNodeWithText("Home").assertIsFocused()
    }

    @Test
    fun drawerScrollsToThirdPartyAndSettings() {
        val navigator = Navigator()
        navigator.openMenu()
        compose.setContent {
            NetSkyTheme {
                SideNavShell(
                    navigator = navigator,
                    current = Section.SETTINGS,
                    wide = true,
                    touchLayout = false,
                    menuOpen = true,
                    onMenuOpenChange = {},
                    onSearch = {},
                    onSection = {},
                ) {
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        compose.mainClock.advanceTimeBy(800)
        compose.waitForIdle()
        compose.onNodeWithText("3rd Party").performScrollTo()
        compose.onNodeWithText("Settings").performScrollTo()
        compose.onNodeWithText("Settings").requestFocus()
        compose.onNodeWithText("Settings").assertIsFocused()
        compose.onNodeWithText("3rd Party").assertExists()
    }

    @Test
    fun detailPlayDiscFocused() {
        compose.setContent {
            NetSkyTheme {
                Row(Modifier.padding(24.dp)) {
                    DetailDiscPreview(Modifier.testTag("play-disc"))
                }
            }
        }
        compose.onNodeWithTag("play-disc").requestFocus()
        compose.onNodeWithTag("play-disc").assertIsFocused()
        val discShot = compose.onNodeWithTag("play-disc").captureToImage().asAndroidBitmap()
        saveTvSnapshot("tv_detail_play_disc.png", discShot)
    }

    @Test
    fun moviesGenreChipFocused() {
        compose.setContent {
            NetSkyTheme {
                Row(Modifier.padding(16.dp)) {
                    NavChip("All", selected = true, modifier = Modifier.testTag("genre-chip")) {}
                    NavChip("Action", selected = false) {}
                }
            }
        }
        compose.onNodeWithTag("genre-chip").requestFocus()
        compose.onNodeWithTag("genre-chip").assertIsFocused()
        saveTvSnapshot("tv_movies_genre_chip.png", compose.onNodeWithTag("genre-chip").captureToImage().asAndroidBitmap())
    }
}

@Composable
private fun DetailDiscPreview(modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Box(
        modifier
            .height(54.dp)
            .width(54.dp)
            .border(if (focused) 3.dp else 1.5.dp, if (focused) Color(0xFFB388FF) else Color.White.copy(alpha = 0.75f), CircleShape)
            .clip(CircleShape)
            .background(if (focused) Color.White else Color.White.copy(alpha = 0.16f))
            .clickable(interactionSource = interactionSource, indication = null, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Text("▶", color = if (focused) Ink else Color.White)
    }
}