package tv.netsky.app.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tv.netsky.app.ComposeTestHostActivity

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28], qualifiers = "w411dp-h891dp")
class PhoneTopMenuTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestHostActivity>()

    @Test
    fun topMenuVisibleAndNavigatesOnTap() {
        var section = Section.HOME
        compose.setContent {
            NetSkyTheme {
                TopIconMenuBar(
                    current = section,
                    touchLayout = true,
                    onSearch = {},
                    onSection = { section = it },
                )
            }
        }
        compose.onNodeWithTag("top-icon-menu").assertIsDisplayed()
        compose.onNodeWithTag("top-menu-movies").performClick()
        assertEquals(Section.MOVIES, section)
    }

    @Test
    fun phoneHomeMenuScreenshot() {
        compose.setContent {
            NetSkyTheme {
                TopIconMenuBar(Section.HOME, touchLayout = true, onSearch = {}, onSection = {})
            }
        }
        compose.onNodeWithTag("top-icon-menu").assertIsDisplayed()
        val dir = File("src/test/snapshots")
        dir.mkdirs()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        assertTrue(bitmap.width > 50)
        java.io.FileOutputStream(File(dir, "phone_home_top_menu.png")).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }
}