package tv.netsky.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import tv.netsky.app.AppContainer
import tv.netsky.app.ComposeTestHostActivity
import tv.netsky.app.data.previewHome
import tv.netsky.core.catalog.HeroSlide
import tv.netsky.core.catalog.HeroSlideKind
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.model.NetSkySettings

/** Captures the home list state while screenshot / scroll tests run. */
object TvUxHomeListStateSlot {
    @Volatile
    var state: LazyListState? = null

    @Volatile
    var scrollToLazyIndex: ((Int) -> Unit)? = null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvUxHomeHarness(
    container: AppContainer,
    navigator: Navigator,
    settings: NetSkySettings,
    rowCount: Int,
    withGarland: Boolean,
    lockHeroScrollOnly: Boolean,
    onListState: (LazyListState) -> Unit = {},
) {
    val slide = HeroSlide(MediaItem("h", "Hero title", MediaType.MOVIE), HeroSlideKind.NEWLY_ADDED)
    val rows = previewHome(settings).rows.take(rowCount.coerceAtLeast(5))
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val heroScrollLock = Modifier.tvResetHomeScrollOnFocus(lockHeroScrollOnly, listState, scope)
    val pivot = rememberTvVerticalPivotBringIntoViewSpec(enabled = true, lockScrollUp = true)
    LaunchedEffect(listState, scope) {
        TvUxHomeListStateSlot.state = listState
        TvUxHomeListStateSlot.scrollToLazyIndex = { index ->
            scope.launch {
                listState.animateScrollToItem(index, scrollOffset = 0)
            }
        }
        onListState(listState)
    }
    Column(Modifier.fillMaxSize()) {
        if (withGarland) {
            FestiveGarlandBand(
                Modifier
                    .fillMaxWidth()
                    .height(TvSafeArea.contentTop),
            )
        }
        CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
            TvHomeScrollHost(enabled = true) {
                LazyColumn(
                    Modifier
                        .testTag("home-lazy-list")
                        .fillMaxSize(),
                    state = listState,
                ) {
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
                            sideRailVisible = true,
                            menuOpen = false,
                            onOpenMenu = {},
                            modifier = Modifier.padding(top = if (withGarland) 0.dp else TvSafeArea.contentTop),
                            tvScrollLockModifier = heroScrollLock,
                        )
                    }
                    itemsIndexed(rows, key = { _, row -> row.id }) { index, row ->
                        androidx.compose.foundation.layout.Box(
                            Modifier.tvRowPivotOnFocus(listState, index + 1, true),
                        ) {
                            PosterRow(
                                row.title,
                                row.items.take(8),
                                container,
                                preview = true,
                                rowKey = row.id,
                                tvRequestInitialFocus = false,
                                tvSuppressVerticalBringIntoView = false,
                                tvScrollLockModifier = Modifier,
                            ) {}
                        }
                    }
                }
            }
        }
    }
}

fun AndroidComposeTestRule<*, ComposeTestHostActivity>.focusTagAndSettle(
    tag: String,
    animationMs: Long = 1200L,
) {
    runCatching { onNodeWithTag(tag, useUnmergedTree = true).requestFocus() }
    waitForIdle()
    mainClock.advanceTimeBy(animationMs)
    waitForIdle()
}

fun AndroidComposeTestRule<*, ComposeTestHostActivity>.pressDpadDown(fromTag: String) {
    onNodeWithTag(fromTag, useUnmergedTree = true).requestFocus()
    waitForIdle()
    onNodeWithTag(fromTag, useUnmergedTree = true).performKeyInput {
        keyDown(Key.DirectionDown)
        keyUp(Key.DirectionDown)
    }
    waitForIdle()
    mainClock.advanceTimeBy(500)
    waitForIdle()
}

fun rowPosterTag(settings: NetSkySettings, rowIndex: Int, itemIndex: Int = 0): String {
    val row = previewHome(settings).rows[rowIndex]
    return "poster-slot-${row.id.hashCode()}-$itemIndex"
}

fun rowTitleTag(settings: NetSkySettings, rowIndex: Int): String {
    val row = previewHome(settings).rows[rowIndex]
    return "poster-row-title-${row.id.hashCode()}"
}