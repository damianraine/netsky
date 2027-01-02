package tv.netsky.app.ui

import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import tv.netsky.app.ComposeTestHostActivity

private fun saveTvSnapshot(name: String, bitmap: Bitmap) {
    val dir = File("src/test/snapshots")
    dir.mkdirs()
    java.io.FileOutputStream(File(dir, name)).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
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
}