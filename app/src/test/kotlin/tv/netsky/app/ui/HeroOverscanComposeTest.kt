package tv.netsky.app.ui

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import tv.netsky.app.AppContainer
import tv.netsky.app.ComposeTestHostActivity
import tv.netsky.core.catalog.HeroSlide
import tv.netsky.core.catalog.HeroSlideKind
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType

@RunWith(AndroidJUnit4::class)
@Config(sdk = [28], qualifiers = "w960dp-h540dp-television-notouch")
class HeroOverscanComposeTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestHostActivity>()

    private lateinit var container: AppContainer

    @Before
    fun televisionDevice() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_TOUCHSCREEN, false)
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        container = AppContainer(context)
    }

    @Test
    fun heroEyebrowAtLeast72dpBelowScreenTop() {
        val slide = HeroSlide(
            item = MediaItem(
                id = "corrie",
                title = "Coronation Street",
                type = MediaType.SERIES,
                runtimeMs = 3_600_000,
                resumePositionMs = 900_000,
            ),
            kind = HeroSlideKind.CONTINUE,
        )
        var slideIndex = 0
        compose.setContent {
            NetSkyTheme {
                Box(Modifier.fillMaxSize()) {
                    HeroCarousel(
                        slides = listOf(slide),
                        container = container,
                        navigator = Navigator(),
                        preview = true,
                        slideIndex = slideIndex,
                        onSlideIndexChange = { slideIndex = it },
                        onOpenDetail = {},
                        touchLayout = false,
                        sideRailVisible = false,
                        menuOpen = false,
                        onOpenMenu = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        val eyebrowTop = compose.onNodeWithTag("hero-eyebrow").getBoundsInRoot().top
        assertTrue(
            "eyebrow top $eyebrowTop should be >= ${TvSafeArea.heroTextTop}",
            eyebrowTop >= TvSafeArea.heroTextTop,
        )
    }
}