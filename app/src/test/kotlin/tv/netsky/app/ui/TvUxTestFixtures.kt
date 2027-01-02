package tv.netsky.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.requestFocus
import kotlinx.coroutines.launch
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
}

@Composable
fun TvUxHomeHarness(
    container: AppContainer,
    navigator: Navigator,
    settings: NetSkySettings,
    rowCount: Int,
) {
    val slide = HeroSlide(MediaItem("h", "Hero title", MediaType.MOVIE), HeroSlideKind.NEWLY_ADDED)
    val rows = previewHome(settings).rows.take(rowCount.coerceAtLeast(5))
    val firstRow = rows.first()
    val moreRows = rows.drop(1)
    val listState = rememberLazyListState()
    val homeFocusLinks = remember { HomeFocusLinks() }
    LaunchedEffect(listState, homeFocusLinks) {
        TvUxHomeListStateSlot.state = listState
        homeFocusLinks.scrollToCatalogRow = { catalogRow ->
            if (catalogRow == 0) listState.scrollToItem(0) else listState.scrollToItem(catalogRow)
        }
    }
    RootShell(
        navigator = navigator,
        current = Section.HOME,
        touchLayout = false,
        scrollHomeToTop = { kotlinx.coroutines.MainScope().launch { listState.scrollToItem(0) } },
        onSearch = {},
        onSection = {},
    ) {
        CompositionLocalProvider(LocalHomeFocusLinks provides homeFocusLinks) {
        LazyColumn(
            Modifier
                .testTag("home-lazy-list")
                .fillMaxSize()
                .tvContentSafeArea(enabled = true),
            state = listState,
        ) {
            item {
                Column {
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
                    )
                    PosterRow(
                        firstRow.title,
                        firstRow.items.take(8),
                        container,
                        preview = true,
                        rowKey = firstRow.id,
                        tvRequestInitialFocus = false,
                        markFirstRowPoster = true,
                        homeCatalogRowIndex = 0,
                    ) {}
                }
            }
            itemsIndexed(moreRows, key = { _, row -> row.id }) { offset, row ->
                PosterRow(
                    row.title,
                    row.items.take(8),
                    container,
                    preview = true,
                    rowKey = row.id,
                    tvRequestInitialFocus = false,
                    markFirstRowPoster = false,
                    homeCatalogRowIndex = offset + 1,
                ) {}
            }
        }
        }
    }
}

fun AndroidComposeTestRule<*, ComposeTestHostActivity>.focusTagAndSettle(
    tag: String,
    animationMs: Long = 1200L,
) {
    waitForIdle()
    runCatching { onNodeWithTag(tag, useUnmergedTree = true).requestFocus() }
    waitForIdle()
    mainClock.advanceTimeBy(animationMs)
    waitForIdle()
}

fun AndroidComposeTestRule<*, ComposeTestHostActivity>.pressDpadDown(fromTag: String) {
    onNodeWithTag(fromTag, useUnmergedTree = true).requestFocus()
    waitForIdle()
    onRoot().performKeyInput {
        keyDown(Key.DirectionDown)
        keyUp(Key.DirectionDown)
    }
    waitForIdle()
    mainClock.advanceTimeBy(500)
    waitForIdle()
}

fun AndroidComposeTestRule<*, ComposeTestHostActivity>.pressDpadUp(fromTag: String) {
    onNodeWithTag(fromTag, useUnmergedTree = true).requestFocus()
    waitForIdle()
    onNodeWithTag(fromTag, useUnmergedTree = true).performKeyInput {
        keyDown(Key.DirectionUp)
        keyUp(Key.DirectionUp)
    }
    waitForIdle()
    mainClock.advanceTimeBy(400)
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