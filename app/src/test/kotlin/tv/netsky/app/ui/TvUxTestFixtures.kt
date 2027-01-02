package tv.netsky.app.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import tv.netsky.core.model.HomeRow
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.model.NetSkySettings

/** Captures the home list state while screenshot / scroll tests run. */
object TvUxHomeListStateSlot {
    @Volatile
    var state: LazyListState? = null
}

/** Lets UI tests replace Continue Watching rows without leaving Home. */
object TvUxHomeFixtureSlot {
    @Volatile
    var simulateDataRefresh: (() -> Unit)? = null
}

fun tvUxHomeRows(settings: NetSkySettings, rowCount: Int, itemsPerRow: Int): List<HomeRow> {
    val base = previewHome(settings).rows.take(rowCount.coerceAtLeast(1))
    val pool = previewHome(settings).rows.flatMap { it.items }.distinctBy { it.id }
    return base.mapIndexed { rowIndex, row ->
        val items = row.items.toMutableList()
        var cursor = 0
        while (items.size < itemsPerRow && cursor < pool.size * 2) {
            val candidate = pool[(rowIndex + cursor) % pool.size]
            if (items.none { it.id == candidate.id }) items += candidate
            cursor++
        }
        row.copy(items = items.take(itemsPerRow.coerceAtLeast(1)))
    }
}

fun tvUxHeroSlides(settings: NetSkySettings, count: Int): List<HeroSlide> {
    val pool = previewHome(settings).rows.flatMap { it.items }.distinctBy { it.id }
    val slides = mutableListOf<HeroSlide>()
  for (i in 0 until count.coerceAtLeast(1)) {
        val item = pool.getOrElse(i) {
            MediaItem("hero-$i", "Hero $i", MediaType.MOVIE)
        }
        slides += HeroSlide(item, HeroSlideKind.NEWLY_ADDED)
    }
    return slides
}

@Composable
fun TvUxHomeHarness(
    container: AppContainer,
    navigator: Navigator,
    settings: NetSkySettings,
    rowCount: Int = 6,
    itemsPerRow: Int = 10,
    heroSlideCount: Int = 5,
) {
    val heroSlides = remember(settings, heroSlideCount) { tvUxHeroSlides(settings, heroSlideCount) }
    var catalogRows by remember(settings, rowCount, itemsPerRow) {
        mutableStateOf(tvUxHomeRows(settings, rowCount, itemsPerRow))
    }
    val listState = rememberLazyListState()
    LaunchedEffect(listState, catalogRows) {
        TvUxHomeListStateSlot.state = listState
        TvUxHomeFixtureSlot.simulateDataRefresh = {
            val pool = previewHome(settings).rows.flatMap { it.items }.distinctBy { it.id }
            catalogRows = catalogRows.map { row ->
                if (row.id != "resume") return@map row
                val extra = pool.filter { it.id !in row.items.map { i -> i.id } }.take(4)
                row.copy(items = (row.items + extra).take(itemsPerRow.coerceAtLeast(row.items.size)))
            }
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
        LazyColumn(
            Modifier
                .testTag("home-lazy-list")
                .fillMaxSize()
                .tvContentSafeArea(enabled = true),
            state = listState,
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item(key = "hero", contentType = "hero") {
                HeroCarousel(
                    slides = heroSlides,
                    container = container,
                    navigator = navigator,
                    preview = true,
                    slideIndex = 0,
                    onSlideIndexChange = {},
                    onOpenDetail = {},
                    touchLayout = false,
                    currentSection = Section.HOME,
                )
            }
            items(catalogRows, key = { it.id }, contentType = { "catalog-row" }) { row ->
                val markFirst = row.id == catalogRows.firstOrNull()?.id
                PosterRow(
                    title = row.title,
                    items = row.items,
                    container = container,
                    preview = true,
                    rowKey = row.id,
                    tvRequestInitialFocus = false,
                    markFirstRowPoster = markFirst,
                ) {}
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

fun AndroidComposeTestRule<*, ComposeTestHostActivity>.pressDpadRight(fromTag: String) {
    val node = onNodeWithTag(fromTag, useUnmergedTree = true)
    node.requestFocus()
    waitForIdle()
    node.performKeyInput {
        keyDown(Key.DirectionRight)
        keyUp(Key.DirectionRight)
    }
    waitForIdle()
    mainClock.advanceTimeBy(500)
    waitForIdle()
}

fun AndroidComposeTestRule<*, ComposeTestHostActivity>.pressDpadLeft(fromTag: String) {
    val node = onNodeWithTag(fromTag, useUnmergedTree = true)
    node.requestFocus()
    waitForIdle()
    node.performKeyInput {
        keyDown(Key.DirectionLeft)
        keyUp(Key.DirectionLeft)
    }
    waitForIdle()
    mainClock.advanceTimeBy(500)
    waitForIdle()
}

fun rowPosterTag(settings: NetSkySettings, rowIndex: Int, itemIndex: Int = 0): String {
    val rows = tvUxHomeRows(settings, 6, 10)
    val row = rows[rowIndex]
    return if (rowIndex == 0 && itemIndex == 0) {
        "first-row-poster"
    } else {
        "poster-slot-${row.id.hashCode()}-$itemIndex"
    }
}

fun rowTitleTag(settings: NetSkySettings, rowIndex: Int): String {
    val row = tvUxHomeRows(settings, 6, 10)[rowIndex]
    return "poster-row-title-${row.id.hashCode()}"
}