package tv.netsky.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tv.netsky.app.AppContainer
import tv.netsky.core.catalog.GenreShelf
import tv.netsky.core.catalog.ShelfIndex
import tv.netsky.core.model.MediaItem

private enum class BrowseMode { LANDING, GRID_ALL, GRID_GENRE }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrowseLanding(
    container: AppContainer,
    navigator: Navigator,
    preview: Boolean,
    offline: Boolean,
    movies: Boolean,
    library: List<MediaItem>,
    serverGenres: List<String>,
    shelfError: String? = null,
    appending: Boolean = false,
    loadingShelf: Boolean = false,
    onRetry: () -> Unit = {},
) {
    val touchLayout = rememberTouchLayout()
    val tv = !touchLayout
    val enterRail = LocalEnterSideRail.current
    val firstGenreFocus = remember { FocusRequester() }
    RememberInitialFocus("browse-genre-$movies", firstGenreFocus, enabled = tv)
    var mode by remember(movies) { mutableStateOf(BrowseMode.LANDING) }
    var genre by remember(movies) { mutableStateOf("All") }
    LaunchedEffect(movies) { mode = BrowseMode.LANDING; genre = "All" }
    LaunchedEffect(mode) {
        navigator.sectionAtRoot = mode == BrowseMode.LANDING
        navigator.subBackHandler = if (mode == BrowseMode.LANDING) {
            null
        } else {
            {
                mode = BrowseMode.LANDING
                genre = "All"
                true
            }
        }
    }
    var letter by remember { mutableStateOf("All") }
    var genreRows by remember { mutableStateOf<Map<String, List<MediaItem>>>(emptyMap()) }
    val genres = listOf("All") + (if (serverGenres.isNotEmpty()) serverGenres else library.flatMap { it.genres }.distinct().sorted())
    var recent by remember(movies) { mutableStateOf<List<MediaItem>>(emptyList()) }
    LaunchedEffect(movies, preview, offline, library.size) {
        if (preview || offline) return@LaunchedEffect
        recent = runCatching { container.backend.browseRecent(movies) }
            .getOrDefault(emptyList())
            .ifEmpty { GenreShelf.rank(library).take(24) }
    }
    LaunchedEffect(movies, preview, offline, mode, serverGenres) {
        if (preview || offline || mode != BrowseMode.LANDING) return@LaunchedEffect
        val names = serverGenres.take(12).ifEmpty { genres.drop(1).take(12) }
        val map = mutableMapOf<String, List<MediaItem>>()
        for (name in names) {
            val picked = if (preview) {
                GenreShelf.pick(name, library)
            } else {
                runCatching { container.backend.genrePick(movies, name) }.getOrDefault(GenreShelf.pick(name, library))
            }
            if (picked.isNotEmpty()) map[name] = picked
        }
        genreRows = map
    }
    val pivotSpec = rememberTvVerticalPivotBringIntoViewSpec(enabled = tv, lockScrollUp = false)
    CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides pivotSpec) {
    Column(
        Modifier
            .fillMaxSize()
            .then(if (tv) Modifier.padding(top = TvSafeArea.contentTop) else Modifier),
    ) {
        if (!shelfError.isNullOrBlank()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(shelfError, color = Dim, fontSize = 14.sp, modifier = Modifier.weight(1f))
                ActionButton("Retry") { onRetry() }
            }
        }
        if (loadingShelf && library.isEmpty() && recent.isEmpty() && genreRows.isEmpty()) {
            StatusLine(if (movies) "Updating the films" else "Updating the shows")
        }
        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = if (tv) 4.dp else 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(genres) { name ->
                val selected = when (mode) {
                    BrowseMode.LANDING -> name == "All"
                    BrowseMode.GRID_ALL -> name == "All"
                    BrowseMode.GRID_GENRE -> name == genre
                }
                val chipModifier = when {
                    name == genres.first() && tv ->
                        Modifier
                            .focusRequester(firstGenreFocus)
                            .testTag("browse-genre-chip")
                            .tvOpenMenuOnLeftWithRestore(false, sideRailVisible = true, onOpenMenu = {})
                    name == genres.first() -> Modifier.focusRequester(firstGenreFocus)
                    else -> Modifier
                }
                NavChip(name, selected = selected, modifier = chipModifier) {
                    genre = name
                    letter = "All"
                    mode = when (name) {
                        "All" -> BrowseMode.GRID_ALL
                        else -> BrowseMode.GRID_GENRE
                    }
                }
            }
        }
        when (mode) {
            BrowseMode.LANDING -> LandingRows(
                movies = movies,
                library = library,
                recent = recent,
                genreRows = genreRows,
                container = container,
                preview = preview,
                navigator = navigator,
                appending = appending,
                tv = tv,
                onShowAll = {
                    genre = "All"
                    mode = BrowseMode.GRID_ALL
                },
            )
            BrowseMode.GRID_ALL, BrowseMode.GRID_GENRE -> BrowseGrid(
                library = library,
                letter = letter,
                genre = if (mode == BrowseMode.GRID_GENRE) genre else "All",
                container = container,
                preview = preview,
                navigator = navigator,
                tv = tv,
                onLetter = { letter = it },
            )
        }
    }
    }
}

@Composable
private fun LandingRows(
    movies: Boolean,
    library: List<MediaItem>,
    recent: List<MediaItem>,
    genreRows: Map<String, List<MediaItem>>,
    container: AppContainer,
    preview: Boolean,
    navigator: Navigator,
    appending: Boolean,
    tv: Boolean,
    onShowAll: () -> Unit,
) {
    val shownRecent = recent.ifEmpty { GenreShelf.rank(library).take(24) }
    val listState = rememberLazyListState()
    var rowIndex = 0
    LazyColumn(Modifier.fillMaxSize(), state = listState, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (shownRecent.isNotEmpty()) {
            item {
                val idx = rowIndex++
                PosterRow(
                    "Recently added",
                    shownRecent,
                    container,
                    preview,
                    sectionStart = 0.dp,
                    tvRequestInitialFocus = tv && idx == 0,
                    tvSuppressVerticalBringIntoView = tv && idx == 0,
                    modifierWrap = Modifier.tvRowPivotOnFocus(listState, idx, tv),
                ) {
                    container.cache.remember(listOf(it))
                    navigator.push(Route.Detail(it.id))
                }
            }
        }
        genreRows.forEach { (name, items) ->
            item {
                val idx = rowIndex++
                PosterRow(
                    name,
                    items,
                    container,
                    preview,
                    sectionStart = 0.dp,
                    tvRequestInitialFocus = tv && idx == 0,
                    modifierWrap = Modifier.tvRowPivotOnFocus(listState, idx, tv),
                ) {
                    container.cache.remember(listOf(it))
                    navigator.push(Route.Detail(it.id))
                }
            }
        }
        item {
            Row(Modifier.padding(start = if (tv) 4.dp else 36.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ActionButton("Browse A–Z") { onShowAll() }
                if (appending) {
                    Text("Loading more titles…", color = Dim, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
    }
}

@Composable
private fun PosterRow(
    title: String,
    items: List<MediaItem>,
    container: AppContainer,
    preview: Boolean,
    sectionStart: androidx.compose.ui.unit.Dp,
    tvRequestInitialFocus: Boolean,
    tvSuppressVerticalBringIntoView: Boolean = false,
    modifierWrap: Modifier,
    onOpen: (MediaItem) -> Unit,
) {
    androidx.compose.foundation.layout.Box(modifierWrap) {
        tv.netsky.app.ui.PosterRow(
            title = title,
            items = items,
            container = container,
            preview = preview,
            sectionStart = sectionStart,
            tvRequestInitialFocus = tvRequestInitialFocus,
            tvSuppressVerticalBringIntoView = tvSuppressVerticalBringIntoView,
            onOpen = onOpen,
        )
    }
}

@Composable
private fun BrowseGrid(
    library: List<MediaItem>,
    letter: String,
    genre: String,
    container: AppContainer,
    preview: Boolean,
    navigator: Navigator,
    tv: Boolean,
    onLetter: (String) -> Unit,
) {
    val enterRail = LocalEnterSideRail.current
    val shown = library.filter { item ->
        (letter == "All" || ShelfIndex.letter(item.title) == letter) &&
            (genre == "All" || item.genres.any { it.equals(genre, ignoreCase = true) })
    }
    Row(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .width(56.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ShelfIndex.letters.forEachIndexed { index, mark ->
                val edge = if (index == 0 && tv) {
                    Modifier.tvOpenMenuOnLeftWithRestore(false, true, {})
                } else {
                    Modifier
                }
                LetterKey(mark, mark == letter, onClick = { onLetter(mark) }, modifier = edge)
            }
        }
        if (shown.isEmpty()) {
            StatusLine("Nothing filed under $letter")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(108.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                gridItems(shown, key = { it.id }) { item ->
                    val index = shown.indexOf(item)
                    val leftEdge = tv && index % 3 == 0
                    Column(Modifier.fillMaxWidth()) {
                        FocusCard(
                            onClick = {
                                container.cache.remember(listOf(item))
                                navigator.push(Route.Detail(item.id))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .then(if (leftEdge) Modifier.tvOpenMenuOnLeftWithRestore(false, true, {}) else Modifier),
                            shape = RoundedCornerShape(4.dp),
                        ) {
                            val urls = if (preview) emptyList() else container.backend.posterUrls(item)
                            ServerImage(urls, item.artworkSeed, item.title, Modifier.fillMaxSize())
                        }
                        Text(item.title, color = Color.White, fontSize = 12.sp, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}