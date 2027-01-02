package tv.netsky.app.ui

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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

@RunWith(AndroidJUnit4::class)
@Config(sdk = [28], qualifiers = "w960dp-h540dp-television-notouch")
class HeroOverscanComposeTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestHostActivity>()

    private lateinit var container: AppContainer

    @Before
    fun television() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_TOUCHSCREEN, false)
        Shadows.shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        container = AppContainer(context)
    }

    @Test
    fun heroRendersBelowPinnedTopMenu() {
        val settings = NetSkySettings()
        val slide = HeroSlide(MediaItem("h", "Hero", MediaType.MOVIE), HeroSlideKind.NEWLY_ADDED)
        val navigator = Navigator()
        compose.setContent {
            NetSkyTheme {
                RootShell(navigator, Section.HOME, false, onSearch = {}, onSection = {}) {
                    LazyColumn(Modifier.fillMaxSize(), rememberLazyListState()) {
                        item {
                            HeroCarousel(
                                slides = listOf(slide),
                                container = container,
                                navigator = navigator,
                                preview = true,
                                slideIndex = 0,
                                onSlideIndexChange = {},
                                onOpenDetail = {},
                                touchLayout = false,
                                currentSection = Section.HOME,
                                modifier = Modifier.testTag("hero-compose"),
                            )
                        }
                        item {
                            PosterRow(
                                previewHome(settings).rows.first().title,
                                previewHome(settings).rows.first().items.take(4),
                                container,
                                preview = true,
                            ) {}
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("top-icon-menu").assertIsDisplayed()
        compose.onNodeWithTag("hero-compose").assertIsDisplayed()
    }
}