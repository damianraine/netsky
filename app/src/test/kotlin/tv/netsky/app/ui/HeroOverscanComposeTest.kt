package tv.netsky.app.ui

import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tv.netsky.app.AppContainer
import tv.netsky.app.ComposeTestHostActivity
import tv.netsky.core.catalog.HeroSlide
import tv.netsky.core.catalog.HeroSlideKind
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType

@RunWith(AndroidJUnit4::class)
@Config(sdk = [28], qualifiers = "w960dp-h540dp-television-notouch")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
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

    private fun continueSlide() = HeroSlide(
        item = MediaItem(
            id = "corrie",
            title = "Coronation Street",
            type = MediaType.SERIES,
            overview = "The world's longest-running television soap.",
            runtimeMs = 3_600_000,
            resumePositionMs = 900_000,
        ),
        kind = HeroSlideKind.CONTINUE,
    )

    private fun setTvHomeHarness() {
        val slide = continueSlide()
        val rowItem = MediaItem(id = "r1", title = "Row pick", type = MediaType.MOVIE)
        var slideIndex = 0
        compose.setContent {
            NetSkyTheme {
                val listState = rememberLazyListState()
                val scope = rememberCoroutineScope()
                val scrollLock = Modifier.tvResetHomeScrollOnFocus(true, listState, scope)
                TvHomeScrollHost(enabled = true) {
                    LazyColumn(Modifier.fillMaxSize(), state = listState) {
                        item {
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
                                modifier = Modifier.padding(top = TvSafeArea.contentTop),
                                tvScrollLockModifier = scrollLock,
                            )
                        }
                        item {
                            PosterRow(
                                title = "Resume",
                                items = listOf(rowItem),
                                container = container,
                                preview = true,
                                tvSuppressVerticalBringIntoView = true,
                                tvScrollLockModifier = scrollLock,
                            ) {}
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

  private fun assertHeroFitsOverscan() {
        val eyebrowTop = compose.onNodeWithTag("hero-eyebrow").getBoundsInRoot().top
        assertTrue(
            "eyebrow top $eyebrowTop should be >= ${TvSafeArea.contentTop}",
            eyebrowTop >= TvSafeArea.contentTop,
        )
        val heroBottom = compose.onNodeWithTag("hero-root").getBoundsInRoot().bottom
        val dotsBottom = compose.onNodeWithTag("hero-dots").getBoundsInRoot().bottom
        assertTrue(
            "dots bottom $dotsBottom should be <= hero bottom $heroBottom",
            dotsBottom <= heroBottom,
        )
        val actionBottom = compose.onNodeWithTag("hero-primary-action").getBoundsInRoot().bottom
        assertTrue(
            "hero action bottom $actionBottom should be <= hero bottom $heroBottom",
            actionBottom <= heroBottom,
        )
    }

    @Test
    fun heroContentFitsInsideTvSafeAreaAndHeroBox() {
        setTvHomeHarness()
        assertHeroFitsOverscan()
    }

    @Test
    fun focusingFirstRowKeepsHeroEyebrowInSafeArea() {
        setTvHomeHarness()
        compose.onNodeWithTag("first-row-poster").requestFocus()
        compose.waitForIdle()
        val eyebrowTop = compose.onNodeWithTag("hero-eyebrow").getBoundsInRoot().top
        assertTrue(eyebrowTop >= TvSafeArea.contentTop)
    }

    @Test
    fun heroRendersNonBlankSnapshot960x540() {
        setTvHomeHarness()
        val bitmap = compose.onNodeWithTag("hero-root").captureToImage().asAndroidBitmap()
        assertTrue("hero capture should not be blank", bitmap.hasVisibleContent())
        saveTvSnapshot("tv_hero_overscan_960x540.png", bitmap)
    }
}

private fun saveTvSnapshot(name: String, bitmap: Bitmap) {
    val dir = File("src/test/snapshots")
    dir.mkdirs()
    File(dir, name).outputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
}

private fun Bitmap.hasVisibleContent(): Boolean {
    val mid = getPixel(width / 2, height / 2)
    val edge = getPixel(4.coerceAtMost(width - 1), 4.coerceAtMost(height - 1))
    fun varied(c: Int) = android.graphics.Color.red(c) + android.graphics.Color.green(c) + android.graphics.Color.blue(c) > 24
    if (varied(mid) || varied(edge)) return true
    for (y in 0 until height step (height / 8).coerceAtLeast(1)) {
        for (x in 0 until width step (width / 8).coerceAtLeast(1)) {
            val c = getPixel(x, y)
            if (android.graphics.Color.alpha(c) > 0 && varied(c)) return true
        }
    }
    return false
}