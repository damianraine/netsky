package tv.netsky.app.ui

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem as ExoItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import tv.netsky.app.playback.NetSkyHttpDataSource
import tv.netsky.app.playback.httpStatusCode
import tv.netsky.app.playback.userMessage
import tv.netsky.core.jellyfin.JellyfinUrls
import tv.netsky.core.playback.PlaybackIoRecovery
import tv.netsky.core.playback.PlaybackStartPosition
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import tv.netsky.app.AppContainer
import tv.netsky.core.playback.SubtitleSelection
import tv.netsky.app.data.ZapStop
import tv.netsky.core.catalog.Bonfire
import tv.netsky.core.catalog.EndSeasonWarning
import tv.netsky.core.catalog.Christmas
import tv.netsky.core.catalog.Halloween
import tv.netsky.core.catalog.HouseCalendar
import tv.netsky.core.catalog.HouseLook
import tv.netsky.core.catalog.OnDemandCatalog
import tv.netsky.core.jellyfin.JellyfinPlayback
import tv.netsky.core.jellyfin.PlaybackReportKind
import tv.netsky.core.playback.DirectPlayAudio
import tv.netsky.core.playback.NextUpPrompt
import tv.netsky.app.data.explain
import tv.netsky.app.data.previewGuide
import tv.netsky.app.data.previewHome
import tv.netsky.app.data.previewRetro
import tv.netsky.core.artwork.Pictures
import tv.netsky.core.catalog.RetroPlanner
import tv.netsky.core.catalog.SurfSchedule
import tv.netsky.core.catalog.TeletextBuffer
import tv.netsky.core.catalog.TeletextPages
import tv.netsky.core.model.ChannelSort
import tv.netsky.core.model.GuideSnapshot
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.model.OnDemandHome
import tv.netsky.core.model.RetroChannel
import tv.netsky.core.model.TeletextColor
import tv.netsky.core.showcase.ShowcaseCatalog
import tv.netsky.core.text.Clocks
import tv.netsky.core.text.Durations
import tv.netsky.core.text.Ratings
import tv.netsky.core.catalog.HeroSlide
import tv.netsky.core.catalog.HeroSlides

@Composable
fun HomeScreen(container: AppContainer, navigator: Navigator, section: Section) {
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val vault by container.session.vault.collectAsStateWithLifecycle()
    LaunchedEffect(section, vault.offline, vault.preview) {
        if (vault.offline || vault.preview) return@LaunchedEffect
        val trigger = when (section) {
            Section.HOME -> tv.netsky.app.data.CatalogHub.Trigger.SECTION_HOME
            Section.MOVIES -> tv.netsky.app.data.CatalogHub.Trigger.SECTION_MOVIES
            Section.SHOWS -> tv.netsky.app.data.CatalogHub.Trigger.SECTION_SHOWS
            else -> return@LaunchedEffect
        }
        container.catalog.onTrigger(trigger)
    }
    val config = LocalConfiguration.current
    val wide = config.screenWidthDp >= 720
    val touchLayout = rememberTouchLayout()
    LaunchedEffect(section) {
        navigator.sectionAtRoot = true
        navigator.subBackHandler = null
    }
    val offlineMode = vault.offline
    var scrollHomeToTop by remember { mutableStateOf<(() -> Unit)?>(null) }
    RootShell(
        navigator = navigator,
        current = section,
        touchLayout = touchLayout,
        scrollHomeToTop = { scrollHomeToTop?.invoke() },
        onSearch = { navigator.push(Route.Search) },
        onSection = { navigator.section(it) },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Ink)
                .then(
                    if (touchLayout) {
                        Modifier.navigationBarsPadding()
                    } else {
                        Modifier
                    },
                ),
        ) {
            when (section) {
                Section.HOME -> DemandScreen(
                    container,
                    navigator,
                    vault.preview,
                    offlineMode,
                    settings,
                    section,
                    touchLayout,
                    onRegisterScrollToTop = { scrollHomeToTop = it },
                )
                Section.SHOWS -> BrowseScreen(container, navigator, vault.preview, offlineMode, settings, movies = false, section = section, touchLayout = touchLayout)
                Section.MOVIES -> BrowseScreen(container, navigator, vault.preview, offlineMode, settings, movies = true, section = section, touchLayout = touchLayout)
                Section.LIST -> ListScreen(container, navigator, vault.preview, offlineMode, section, touchLayout)
                Section.LIVE -> LiveScreen(container, navigator, vault.preview, offlineMode, settings, section, touchLayout)
                Section.RETRO -> RetroScreen(container, navigator, vault.preview, offlineMode, settings, section, touchLayout)
                Section.SETTINGS -> SettingsScreen(container, navigator, section, touchLayout)
            }
        }
    }
}

private val Section.label: String
    get() = when (this) {
        Section.HOME -> "Home"
        Section.SHOWS -> "Shows"
        Section.MOVIES -> "Movies"
        Section.LIST -> "My List"
        Section.LIVE -> "Live"
        Section.RETRO -> "Surf"
        Section.SETTINGS -> "Settings"
    }

private val HouseLook.label: String
    get() = when (this) {
        HouseLook.HALLOWEEN -> "HALLOWEEN"
        HouseLook.BONFIRE -> "BONFIRE NIGHT"
        HouseLook.CHRISTMAS -> "CHRISTMAS"
        HouseLook.ORDINARY -> ""
    }

@Composable
private fun DemandScreen(
    container: AppContainer,
    navigator: Navigator,
    preview: Boolean,
    offline: Boolean,
    settings: tv.netsky.core.model.NetSkySettings,
    currentSection: Section,
    touchLayout: Boolean,
    onRegisterScrollToTop: (() -> Unit) -> Unit,
) {
    val catalogHome by container.catalog.home.collectAsStateWithLifecycle()
    var home by remember(preview, offline) {
        val saved = if (preview || offline) null else container.shelves.home()
        saved?.rows?.forEach { container.cache.remember(it.items) }
        mutableStateOf(saved)
    }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(preview, offline, catalogHome) {
        if (preview || offline) return@LaunchedEffect
        val snapshot = catalogHome ?: return@LaunchedEffect
        error = null
        if (snapshot != home) {
            home = snapshot
            warmNextUp(container, snapshot.rows.firstOrNull { it.id == "nextup" }?.items.orEmpty())
        }
    }
    LaunchedEffect(preview, offline) {
        if (offline) return@LaunchedEffect
        if (preview) {
            home = previewHome(settings)
        }
    }
    if (offline) {
        container.offline.tryDirectory(settings.playback.downloadDirectory)
        val saved = container.offline.saved()
        if (saved.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) {
                Text("Nothing downloaded yet.", color = Mist, fontSize = 22.sp)
                Text(
                    "Connect when the servers answer, then download a film or an episode. It will be here next time.",
                    color = Dim,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Spacer(Modifier.height(16.dp))
                ActionButton("Try the saved servers") { navigator.push(Route.Reach) }
            }
            return
        }
        val movies = saved.filter { it.type == MediaType.MOVIE }
        val shows = saved.filter { it.type != MediaType.MOVIE }
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            item {
                Column(Modifier.padding(start = 36.dp, top = 12.dp, end = 24.dp)) {
                    Text("On this device", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
                    Text("Downloaded films and episodes. They play without the servers.", color = Dim, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(12.dp))
                    ActionButton("Try the saved servers") { navigator.push(Route.Reach) }
                }
            }
            if (movies.isNotEmpty()) {
                item {
                    PosterRow("Movies", movies, container, preview = false) { item ->
                        container.cache.remember(listOf(item))
                        navigator.push(Route.Detail(item.id))
                    }
                }
            }
            if (shows.isNotEmpty()) {
                item {
                    PosterRow("Shows", shows, container, preview = false) { item ->
                        container.cache.remember(listOf(item))
                        navigator.push(Route.Detail(item.id))
                    }
                }
            }
        }
        return
    }
    val snapshot = home?.copy(rows = OnDemandCatalog.arrange(home?.rows.orEmpty(), settings.onDemand.homeOrder))
    if (snapshot == null) {
        StatusLine(error ?: "Updating your libraries")
        return
    }
    val memory = rememberHomeMemory()
    val listState = rememberHomeListState(memory)
    val homeScope = rememberCoroutineScope()
    var heroSlides by remember { mutableStateOf<List<HeroSlide>>(emptyList()) }
    LaunchedEffect(listState, homeScope) {
        onRegisterScrollToTop {
            homeScope.launch { listState.scrollToItem(0) }
        }
    }
    LaunchedEffect(listState, snapshot.rows.size, heroSlides.size, touchLayout) {
        if (touchLayout || heroSlides.isEmpty()) return@LaunchedEffect
        val saved = container.offline.saved()
        var leadIndex = if (saved.isNotEmpty()) 1 else 0
        if (snapshot.rows.isEmpty()) return@LaunchedEffect
        homeScope.launch { listState.scrollToItem(leadIndex) }
    }
    LaunchedEffect(snapshot.rows, preview, offline) {
        if (preview || offline) return@LaunchedEffect
        val resume = snapshot.rows.firstOrNull { it.id == "resume" }?.items.orEmpty()
        val latest = snapshot.rows.filter { it.libraryId != null }.flatMap { it.items }.distinctBy { it.id }
        val seeds = resume.take(3).ifEmpty { latest.take(2) }
        val because = mutableListOf<Pair<MediaItem, MediaItem>>()
        for (seed in seeds) {
            val picks = runCatching { container.backend.similarItems(seed.id, 4) }.getOrDefault(emptyList())
            picks.take(2).forEach { pick -> because += pick to seed }
        }
        heroSlides = HeroSlides.build(resume, because, latest)
    }
    DisposableEffect(Unit) {
        onDispose { memory.heroSlideIndex = memory.heroSlideIndex }
    }
    val homeFocusLinks = remember { HomeFocusLinks() }
    LaunchedEffect(listState, homeFocusLinks, snapshot.rows.size, heroSlides.size, touchLayout) {
        if (touchLayout) {
            homeFocusLinks.scrollToCatalogRow = null
            return@LaunchedEffect
        }
        homeFocusLinks.scrollToCatalogRow = scroll@{ catalogRow ->
            val saved = container.offline.saved()
            var heroBlock = 0
            if (saved.isNotEmpty()) heroBlock++
            val index = when {
                catalogRow == 0 -> heroBlock
                !touchLayout && heroSlides.isNotEmpty() -> heroBlock + catalogRow
                else -> {
                    var i = heroBlock
                    if (heroSlides.isNotEmpty()) i++
                    i + catalogRow
                }
            }
            val last = listState.layoutInfo.totalItemsCount - 1
            if (last < 0) return@scroll
            listState.scrollToItem(index.coerceIn(0, last))
        }
    }
    CompositionLocalProvider(LocalHomeFocusLinks provides homeFocusLinks) {
    LazyColumn(
        Modifier
            .fillMaxSize()
            .tvContentSafeArea(enabled = !touchLayout),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            container.offline.tryDirectory(settings.playback.downloadDirectory)
            val saved = container.offline.saved()
            if (saved.isNotEmpty()) {
                PosterRow("On this device", saved, container, preview = true) { item ->
                    val path = container.offline.location(item.id)
                    playAndOpen(
                        container,
                        navigator,
                        tv.netsky.app.data.PlaybackSpec(
                            title = item.title,
                            subtitle = "On this device",
                            url = path,
                            headers = emptyMap(),
                            startMs = 0,
                            kind = tv.netsky.core.model.PlayKind.ON_DEMAND,
                            localFile = path,
                        ),
                    )
                }
            }
        }
        val catalogRows = snapshot.rows
        val tvHeroBundle = !touchLayout && heroSlides.isNotEmpty() && catalogRows.isNotEmpty()
        if (heroSlides.isNotEmpty()) {
            item {
                if (tvHeroBundle) {
                    val leadRow = catalogRows.first()
                    Column {
                        HeroCarousel(
                            slides = heroSlides,
                            container = container,
                            navigator = navigator,
                            preview = preview,
                            slideIndex = memory.heroSlideIndex,
                            onSlideIndexChange = { memory.heroSlideIndex = it },
                            touchLayout = touchLayout,
                            currentSection = currentSection,
                            onOpenDetail = { item ->
                                val seriesId = item.seriesId
                                if (item.type == MediaType.EPISODE && !seriesId.isNullOrBlank()) {
                                    navigator.push(Route.Detail(seriesId, item.id))
                                } else {
                                    navigator.push(Route.Detail(item.id))
                                }
                            },
                        )
                        PosterRow(
                            title = leadRow.title,
                            items = leadRow.items,
                            container = container,
                            preview = preview,
                            seriesFace = leadRow.id == "nextup" || leadRow.id == "resume" || leadRow.id in SEASONAL_ROWS,
                            rowKey = leadRow.id,
                            homeMemory = memory,
                            tvRequestInitialFocus = false,
                            markFirstRowPoster = true,
                            homeCatalogRowIndex = 0,
                        ) { item ->
                            val seriesId = item.seriesId
                            if (leadRow.id == "nextup" && item.type == MediaType.EPISODE && !seriesId.isNullOrBlank()) {
                                navigator.push(Route.Detail(seriesId, item.id))
                            } else {
                                navigator.push(Route.Detail(item.id))
                            }
                        }
                    }
                } else {
                    HeroCarousel(
                        slides = heroSlides,
                        container = container,
                        navigator = navigator,
                        preview = preview,
                        slideIndex = memory.heroSlideIndex,
                        onSlideIndexChange = { memory.heroSlideIndex = it },
                        touchLayout = touchLayout,
                        currentSection = currentSection,
                        onOpenDetail = { item ->
                            val seriesId = item.seriesId
                            if (item.type == MediaType.EPISODE && !seriesId.isNullOrBlank()) {
                                navigator.push(Route.Detail(seriesId, item.id))
                            } else {
                                navigator.push(Route.Detail(item.id))
                            }
                        },
                    )
                }
            }
        }
        var firstCatalogRow = !tvHeroBundle
        var catalogRowIndex = if (tvHeroBundle) 1 else 0
        val tailRows = if (tvHeroBundle) catalogRows.drop(1) else catalogRows
        items(tailRows, key = { it.id }) { row ->
            val markFirst = !touchLayout && firstCatalogRow
            if (markFirst) firstCatalogRow = false
            val rowHomeIndex = if (!touchLayout) catalogRowIndex++ else null
            PosterRow(
                title = row.title,
                items = row.items,
                container = container,
                preview = preview,
                seriesFace = row.id == "nextup" || row.id == "resume" || row.id in SEASONAL_ROWS,
                rowKey = row.id,
                homeMemory = memory,
                tvRequestInitialFocus = false,
                markFirstRowPoster = markFirst,
                homeCatalogRowIndex = rowHomeIndex,
            ) { item ->
                val seriesId = item.seriesId
                if (row.id == "nextup" && item.type == MediaType.EPISODE && !seriesId.isNullOrBlank()) {
                    navigator.push(Route.Detail(seriesId, item.id))
                } else {
                    navigator.push(Route.Detail(item.id))
                }
            }
        }
    }
    }
}

private val SEASONAL_ROWS = setOf("christmas", "christmas-tv", "christmas-movies", "halloween", "bonfire")

@Composable
internal fun LetterKey(mark: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val lit = selected || focused
    Text(
        mark,
        color = if (lit) Color.White else Dim,
        fontWeight = if (lit) FontWeight.Bold else FontWeight.Medium,
        fontSize = 13.sp,
        modifier = modifier
            .padding(vertical = 1.dp)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp)
            .drawBehind {
                if (lit) {
                    drawRect(FocusRing, topLeft = Offset(0f, size.height - 2.dp.toPx()), size = Size(size.width, 2.dp.toPx()))
                }
            },
    )
}

@Composable
internal fun NavChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val lit = selected || focused
    Text(
        label,
        color = if (lit) Color.White else Color(0xFFE8E8E8),
        fontSize = 20.sp,
        fontWeight = if (lit) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(bottom = 8.dp)
            .drawBehind {
                if (lit) {
                    drawRect(FocusRing, topLeft = Offset(0f, size.height - 3.dp.toPx()), size = Size(size.width, 3.dp.toPx()))
                }
            },
    )
}

@Composable
private fun BrowseScreen(
    container: AppContainer,
    navigator: Navigator,
    preview: Boolean,
    offline: Boolean,
    settings: tv.netsky.core.model.NetSkySettings,
    movies: Boolean,
    section: Section,
    touchLayout: Boolean,
) {
    val shelfState by if (movies) {
        container.catalog.moviesShelf.collectAsStateWithLifecycle()
    } else {
        container.catalog.showsShelf.collectAsStateWithLifecycle()
    }
    var library by remember(movies) { mutableStateOf(if (preview || offline) emptyList() else container.shelves.browse(movies)) }
    LaunchedEffect(movies, preview, offline, shelfState.items) {
        if (offline) {
            library = container.offline.saved().filter { item ->
                if (movies) item.type == MediaType.MOVIE else item.type == MediaType.EPISODE || item.type == MediaType.SERIES
            }
            return@LaunchedEffect
        }
        if (preview) {
            library = ShowcaseCatalog.home(settings.onDemand).rows.flatMap { it.items }
                .filter { if (movies) it.type == MediaType.MOVIE else it.type == MediaType.SERIES }
                .distinctBy { it.id }
            return@LaunchedEffect
        }
        if (shelfState.items != library) library = shelfState.items
    }
    val homeCatalog by container.catalog.home.collectAsStateWithLifecycle()
    var serverGenres by remember(movies) { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(movies, preview, offline, homeCatalog?.movieGenres, homeCatalog?.showGenres) {
        if (preview || offline) return@LaunchedEffect
        val fromHome = if (movies) homeCatalog?.movieGenres.orEmpty() else homeCatalog?.showGenres.orEmpty()
        serverGenres = if (fromHome.isNotEmpty()) {
            fromHome
        } else {
            runCatching { container.backend.genreNames(movies) }.getOrDefault(emptyList())
        }
    }
    when {
        shelfState.phase == tv.netsky.core.catalog.BrowseShelf.Phase.Error && library.isEmpty() -> {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                StatusLine(shelfState.error ?: "Could not load your library.")
                ActionButton("Retry", primary = true) { container.catalog.retryBrowse(movies) }
            }
        }
        offline && library.isEmpty() -> {
            StatusLine("Nothing downloaded in this section.")
        }
        else -> BrowseLanding(
            container = container,
            navigator = navigator,
            preview = preview,
            offline = offline,
            movies = movies,
            library = library,
            serverGenres = serverGenres,
            currentSection = section,
            touchLayout = touchLayout,
            shelfError = shelfState.error,
            appending = shelfState.appending,
            loadingShelf = shelfState.phase == tv.netsky.core.catalog.BrowseShelf.Phase.Loading && shelfState.items.isEmpty(),
            onRetry = { container.catalog.retryBrowse(movies) },
        )
    }
}

@Composable
private fun ListScreen(
    container: AppContainer,
    navigator: Navigator,
    preview: Boolean,
    offline: Boolean,
    section: Section,
    touchLayout: Boolean,
) {
    var items by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(preview, offline) {
        val saved = container.offline.saved()
        val favs = runCatching {
            if (preview || offline) emptyList() else container.backend.favorites()
        }.onFailure { error = explain(it) }.getOrDefault(emptyList())
        items = (saved + favs).distinctBy { it.id }
        container.cache.remember(items)
    }
    LazyColumn(Modifier.fillMaxSize().tvContentSafeArea(enabled = !touchLayout)) {
        item {
            if (items.isEmpty()) {
                StatusLine(error ?: "Nothing on your list yet. Mark a title as a favorite and it lands here.")
            } else {
                PosterRow("My List", items, container, preview || offline) {
                    if (offline && container.offline.has(it.id)) playSaved(container, navigator, it)
                    else navigator.push(Route.Detail(it.id))
                }
            }
        }
    }
}

@Composable
fun SearchScreen(container: AppContainer, navigator: Navigator) {
    val vault by container.session.vault.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    Column(Modifier.fillMaxSize().background(Ink).padding(28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ActionButton("Back") { navigator.back() }
            Spacer(Modifier.width(16.dp))
            Text("Search", color = Mist, fontSize = 32.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(16.dp))
        Field("title", query) { query = it }
        LaunchedEffect(query) {
            if (query.length < 2) {
                results = emptyList()
            } else {
                results = runCatching {
                    when {
                        vault.offline ->
                            container.offline.saved().filter { it.title.contains(query, ignoreCase = true) }
                        vault.preview -> ShowcaseCatalog.search(query)
                        else -> container.backend.search(query)
                    }
                }.getOrDefault(emptyList())
                container.cache.remember(results)
            }
        }
        if (query.length >= 2 && results.isEmpty()) {
            StatusLine("Nothing matched")
        } else if (results.isNotEmpty()) {
            PosterRow("Results", results, container, vault.preview) { navigator.push(Route.Detail(it.id)) }
        }
    }
}

@Composable
private fun Hero(container: AppContainer, navigator: Navigator, item: MediaItem, preview: Boolean) {
    val scope = rememberCoroutineScope()
    val show = item.type == MediaType.EPISODE
    val urls = if (preview) {
        emptyList()
    } else if (show) {
        container.backend.showBackdropUrls(item)
    } else {
        container.backend.backdropUrls(item)
    }
    val resume = item.resumePositionMs ?: 0L
    val clock = java.util.Calendar.getInstance()
    val look = HouseCalendar.look(clock.get(java.util.Calendar.MONTH) + 1, clock.get(java.util.Calendar.DAY_OF_MONTH))
    val wideHeroBox = LocalConfiguration.current.screenWidthDp >= 720
    Box(Modifier.fillMaxWidth().height(if (wideHeroBox) 340.dp else 280.dp)) {
        ServerImage(urls, item.artworkSeed, item.title, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color.Transparent, Ink.copy(alpha = 0.2f), Ink),
                ),
            ),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = if (wideHeroBox) 48.dp else 16.dp, vertical = if (wideHeroBox) 28.dp else 16.dp)) {
            if (look != HouseLook.ORDINARY) Text(look.label, color = houseAccent(look), fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            Text(
                if (show) item.seriesName ?: item.title else item.title,
                color = Mist,
                fontSize = if (wideHeroBox) 48.sp else 28.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
            if (show) Text(episodeCaption(item), color = Dim, fontSize = 16.sp)
            val wideHero = LocalConfiguration.current.screenWidthDp >= 720
            Text(
                if (wideHero) item.overview.orEmpty().take(140) else item.overview.orEmpty(),
                color = Mist.copy(alpha = 0.9f),
                fontSize = 16.sp,
                lineHeight = 22.sp,
                maxLines = if (wideHero) 2 else 6,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton(if (resume > 15_000) "Resume" else "Play", primary = true) {
                    if (preview) navigator.push(Route.Detail(item.id))
                    else scope.openAndPlay(container, navigator) {
                        container.backend.openItem(item, if (resume > 15_000) resume else 0L)
                    }
                }
                ActionButton("More") { navigator.push(Route.Detail(item.id)) }
            }
        }
    }
}

@Composable
internal fun PosterRow(
    title: String,
    items: List<MediaItem>,
    container: AppContainer,
    preview: Boolean,
    seriesFace: Boolean = false,
    rowKey: String? = null,
    homeMemory: HomeMemory? = null,
    sectionStart: Dp = 36.dp,
    tvRequestInitialFocus: Boolean = false,
    markFirstRowPoster: Boolean = false,
    homeCatalogRowIndex: Int? = null,
    onOpen: (MediaItem) -> Unit,
) {
    val touchLayout = rememberTouchLayout()
    val tv = !touchLayout
    val rowStartPad = if (tv) TvLayout.lazyRowStartPadding else 0.dp
    val columnStart = if (tv) 0.dp else sectionStart
    val rowHash = (rowKey ?: title).hashCode()
    val listState = rememberLazyListState()
    val rowScope = rememberCoroutineScope()
    val homeLinks = LocalHomeFocusLinks.current
    val localSlotFocuses = remember(items.size) { List(items.size) { FocusRequester() } }
    val slotFocuses =
        if (markFirstRowPoster && homeLinks != null && localSlotFocuses.isNotEmpty()) {
            listOf(homeLinks.firstPosterFocus) + localSlotFocuses.drop(1)
        } else {
            localSlotFocuses
        }
    val leadPosterFocus = slotFocuses[0]
    if (homeLinks != null && homeCatalogRowIndex != null) {
        androidx.compose.runtime.LaunchedEffect(homeCatalogRowIndex, leadPosterFocus) {
            homeLinks.setCatalogRowLead(homeCatalogRowIndex, leadPosterFocus)
        }
    }
    RememberInitialFocus("poster-row-$rowHash", leadPosterFocus, enabled = tv && tvRequestInitialFocus, ready = items.isNotEmpty())
    val restoreRequester = remember { FocusRequester() }
    var restored by remember(rowKey, homeMemory?.itemId) { mutableStateOf(false) }
    LaunchedEffect(homeMemory?.itemId, rowHash) {
        val targetId = homeMemory?.itemId ?: return@LaunchedEffect
        if (homeMemory.rowId != rowHash || restored || targetId.isBlank()) return@LaunchedEffect
        val idx = items.indexOfFirst { it.id == targetId }
        if (idx < 0) return@LaunchedEffect
        listState.scrollToItem(idx)
        delay(80)
        if (runCatching { restoreRequester.requestFocus() }.isSuccess) {
            restored = true
        }
    }
    val tone = when (title) {
        "Christmas", "Christmas TV", "Christmas Movies" -> Gold
        "Halloween" -> Ember
        "Bonfire Night" -> Ember
        else -> Color.White
    }
    Column(
        Modifier
            .padding(start = columnStart, top = 8.dp)
            .then(if (tv) Modifier.testTag("poster-row-title-$rowHash") else Modifier),
    ) {
        Text(
            when (title) {
                "Christmas" -> "Christmas"
                "Christmas TV" -> "Christmas TV"
                "Christmas Movies" -> "Christmas Movies"
                else -> title
            },
            color = tone,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = rowStartPad),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(
                items,
                key = { _, it -> it.id },
                contentType = { _, _ -> 1 },
            ) { index, item ->
                val show = seriesFace && item.type == MediaType.EPISODE
                val headline = if (show) item.seriesName ?: item.title else item.title
                val caption = if (show) episodeCaption(item) else null
                val restoreHere = !restored && homeMemory?.itemId == item.id && homeMemory.rowId == rowHash
                val rowTestTag = when {
                    markFirstRowPoster && index == 0 -> Modifier.testTag("first-row-poster")
                    tv -> Modifier.testTag("poster-slot-$rowHash-$index")
                    else -> Modifier
                }
                val posterFocus = slotFocuses[index]
                val tvFocusLinks = if (tv) {
                    Modifier
                        .focusProperties {
                            if (index > 0) left = slotFocuses[index - 1]
                            if (index < items.lastIndex) right = slotFocuses[index + 1]
                            if (index == 0 && homeLinks != null && homeCatalogRowIndex != null) {
                                val rowIdx = homeCatalogRowIndex
                                if (rowIdx == 0) up = homeLinks.heroPlayFocus
                                else homeLinks.rowLead(rowIdx - 1)?.let { up = it }
                                homeLinks.rowLead(rowIdx + 1)?.let { down = it }
                            }
                        }
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionRight -> {
                                    if (index >= items.lastIndex) return@onPreviewKeyEvent false
                                    val next = index + 1
                                    runBlocking { listState.scrollToItem(next) }
                                    repeat(8) { attempt ->
                                        if (runCatching { slotFocuses[next].requestFocus() }.isSuccess) {
                                            return@onPreviewKeyEvent true
                                        }
                                        if (attempt < 7) Thread.sleep(40)
                                    }
                                    false
                                }
                                Key.DirectionLeft -> {
                                    if (index == 0) return@onPreviewKeyEvent false
                                    val prev = index - 1
                                    runBlocking { listState.scrollToItem(prev) }
                                    repeat(8) { attempt ->
                                        if (runCatching { slotFocuses[prev].requestFocus() }.isSuccess) {
                                            return@onPreviewKeyEvent true
                                        }
                                        if (attempt < 7) Thread.sleep(40)
                                    }
                                    false
                                }
                                Key.DirectionDown -> {
                                    if (index != 0 || homeLinks == null || homeCatalogRowIndex == null) {
                                        return@onPreviewKeyEvent false
                                    }
                                    runBlocking { homeLinks.prepareCatalogRow(homeCatalogRowIndex + 1) }
                                    homeLinks.focusDownFromRow(homeCatalogRowIndex)
                                }
                                Key.DirectionUp -> {
                                    if (index != 0 || homeLinks == null || homeCatalogRowIndex == null) {
                                        return@onPreviewKeyEvent false
                                    }
                                    if (homeCatalogRowIndex > 0) {
                                        runBlocking { homeLinks.prepareCatalogRow(homeCatalogRowIndex - 1) }
                                    }
                                    homeLinks.focusUpFromRow(homeCatalogRowIndex)
                                }
                                else -> false
                            }
                        }
                } else {
                    Modifier
                }
                Column(Modifier.width(136.dp)) {
                FocusCard(
                    onClick = { onOpen(item) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .then(tvFocusLinks)
                        .then(
                            when {
                                restoreHere -> Modifier.focusRequester(restoreRequester)
                                tv -> Modifier.focusRequester(posterFocus)
                                else -> Modifier
                            },
                        )
                        .then(rowTestTag),
                    shape = RoundedCornerShape(4.dp),
                    onFocus = {
                        homeMemory?.rowId = rowHash
                        homeMemory?.itemId = item.id
                        if (tv) {
                            rowScope.launch { listState.scrollToItem(index) }
                            if (homeCatalogRowIndex != null && homeLinks != null) {
                                rowScope.launch { homeLinks.prepareCatalogRow(homeCatalogRowIndex) }
                            }
                        }
                    },
                ) {
                    val urls = if (preview) {
                        emptyList()
                    } else if (show) {
                        container.backend.showPosterUrls(item)
                    } else {
                        container.backend.posterUrls(item)
                    }
                    ServerImage(urls, item.artworkSeed, headline, Modifier.fillMaxSize())
                }
                Text(headline, color = Color.White, fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                if (caption != null) Text(caption, color = Dim, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SeriesPage(container: AppContainer, navigator: Navigator, series: MediaItem, preview: Boolean, focusEpisodeId: String? = null) {
    val scope = rememberCoroutineScope()
    ThemeBed(container, series.id, enabled = !preview)
    val saved = remember(series.id) { if (preview) null else container.series.peek(series.id) }
    val clicked = focusEpisodeId?.let { container.cache.get(it) }?.takeIf { it.seriesId == null || it.seriesId == series.id }
    var seasons by remember(series.id) { mutableStateOf(saved?.seasons.orEmpty()) }
    var episodes by remember(series.id) {
        mutableStateOf(saved?.episodes?.takeIf { it.isNotEmpty() } ?: listOfNotNull(clicked))
    }
    var seasonNumber by remember(series.id) { mutableStateOf(openingSeason(episodes, focusEpisodeId) ?: clicked?.seasonNumber) }
    var current by remember(series.id) { mutableStateOf(saved?.series ?: series) }
    LaunchedEffect(series.id, preview) {
        if (preview) return@LaunchedEffect
        coroutineScope {
            val seriesJob = async { runCatching { container.backend.fetchItem(series.id) }.getOrNull() }
            val seasonJob = async { runCatching { container.backend.seasons(series.id) }.getOrDefault(emptyList()) }
            val episodeJob = async { runCatching { container.backend.episodes(series.id) }.getOrDefault(emptyList()) }
            seriesJob.await()?.let { current = it }
            val freshSeasons = seasonJob.await()
            val freshEpisodes = episodeJob.await()
            if (freshSeasons.isNotEmpty()) seasons = freshSeasons
            if (freshEpisodes.isNotEmpty()) episodes = freshEpisodes
            container.cache.remember(listOf(current) + seasons + episodes)
            container.series.save(tv.netsky.core.model.SeriesBundle(series.id, current, seasons, episodes))
        }
    }
    LaunchedEffect(seasonNumber) {
        navigator.sectionAtRoot = seasonNumber == null
        navigator.subBackHandler = if (seasonNumber != null) {
            { seasonNumber = null; true }
        } else {
            null
        }
    }
    val numbers = (seasons.mapNotNull { it.seasonNumber } + episodes.mapNotNull { it.seasonNumber }).distinct().sorted()
    val openSeason = seasonNumber
    val inSeason = episodes.filter { openSeason == null || it.seasonNumber == openSeason }
    var focusedId by remember(openSeason) { mutableStateOf<String?>(null) }
    var pinnedEpisode by remember(series.id) { mutableStateOf(focusEpisodeId) }
    LaunchedEffect(episodes) {
        if (episodes.isEmpty()) return@LaunchedEffect
        val pin = pinnedEpisode?.let { id -> episodes.firstOrNull { it.id == id } }
        if (pin != null) {
            seasonNumber = pin.seasonNumber
            return@LaunchedEffect
        }
        if (seasonNumber != null) return@LaunchedEffect
        val next = episodes.firstOrNull { (it.resumePositionMs ?: 0L) > 15_000 }
            ?: episodes.firstOrNull { !it.played }
            ?: episodes.firstOrNull()
        next?.seasonNumber?.let { seasonNumber = it }
    }
    LaunchedEffect(openSeason, episodes) {
        val season = openSeason ?: return@LaunchedEffect
        val pool = episodes.filter { it.seasonNumber == season }
        if (pool.isEmpty()) return@LaunchedEffect
        val pin = pinnedEpisode?.let { id -> pool.firstOrNull { it.id == id } }
        if (pin != null) {
            focusedId = pin.id
            return@LaunchedEffect
        }
        if (focusedId != null && pool.any { it.id == focusedId }) return@LaunchedEffect
        focusedId = pool.firstOrNull { (it.resumePositionMs ?: 0L) > 15_000 }?.id
            ?: pool.firstOrNull { !it.played }?.id
            ?: pool.first().id
    }
    val focused = inSeason.firstOrNull { it.id == focusedId } ?: inSeason.firstOrNull()
    val wide = LocalConfiguration.current.screenWidthDp >= 720
    var seriesCredits by remember(current.id) { mutableStateOf(current.people) }
    LaunchedEffect(current.id, current.people.size, preview) {
        seriesCredits = if (preview) current.people
        else runCatching { container.backend.itemCredits(current) }.getOrDefault(current.people)
    }
    val backdrop = if (preview) emptyList() else container.backend.backdropUrls(current)
    val logos = if (preview) emptyList() else container.backend.logoUrls(current)
    Box(Modifier.fillMaxSize().background(Ink)) {
        if (wide) {
            ServerImage(backdrop, current.artworkSeed, current.title, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Ink.copy(alpha = 0.96f), Ink.copy(alpha = 0.72f), Color.Transparent))))
        } else {
            ServerImage(backdrop, current.artworkSeed, current.title, Modifier.fillMaxWidth().height(200.dp))
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = if (wide) 36.dp else 16.dp,
                    top = if (wide) 22.dp else 212.dp,
                    end = if (wide) 36.dp else 16.dp,
                    bottom = 28.dp,
                ),
        ) {
            if (openSeason == null) {
                SeriesHeading(logos, current)
                val next = episodes.firstOrNull { (it.resumePositionMs ?: 0L) > 15_000 }
                    ?: episodes.firstOrNull { !it.played }
                    ?: episodes.firstOrNull()
                if (next != null && !preview) {
                    val at = next.resumePositionMs ?: 0L
                    Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        DetailDisc(Icons.Filled.PlayArrow, if (at > 15_000) "Resume" else "Play") {
                            scope.openAndPlay(container, navigator) {
                                container.backend.openItem(next, if (at > 15_000) at else 0L)
                            }
                        }
                        DetailDisc(Icons.Filled.Shuffle, "Shuffle") {
                            val pool = episodes.filter { !it.played }.ifEmpty { episodes }
                            val pick = pool.randomOrNull() ?: return@DetailDisc
                            scope.openAndPlay(container, navigator) { container.backend.openItem(pick, 0) }
                        }
                        DetailDisc(Icons.Filled.Visibility, if (current.played) "Mark unplayed" else "Mark watched") {
                            scope.launch {
                                runCatching { container.backend.setPlayed(current, !current.played) }.onSuccess { current = it }
                            }
                        }
                        DetailDisc(if (current.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, if (current.favorite) "Remove favorite" else "Favorite") {
                            scope.launch {
                                runCatching { container.backend.setFavorite(current, !current.favorite) }.onSuccess { current = it }
                            }
                        }
                    }
                }
                val episodesLeft = episodes.count { !it.played }
                Text(
                    "Seasons (${numbers.size.coerceAtLeast(seasons.size)})",
                    color = Mist,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 22.dp),
                )
                if (episodes.isNotEmpty()) {
                    WatchMeter(done = episodes.size - episodesLeft, total = episodes.size, compact = false)
                } else {
                    Spacer(Modifier.height(10.dp))
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.height(250.dp)) {
                    items(numbers, key = { it }) { number ->
                        val season = seasons.firstOrNull { it.seasonNumber == number }
                        val inThisSeason = episodes.filter { it.seasonNumber == number }
                        val count = season?.childCount ?: inThisSeason.size
                        val left = inThisSeason.count { !it.played }
                        val year = season?.year ?: current.year
                        Column(Modifier.width(124.dp)) {
                            FocusCard(onClick = { seasonNumber = number }, modifier = Modifier.fillMaxWidth().height(186.dp), shape = RoundedCornerShape(10.dp)) {
                                Box(Modifier.fillMaxSize()) {
                                    if (season != null && !preview) {
                                        ServerImage(container.backend.showPosterUrls(season).ifEmpty { container.backend.posterUrls(season) }, season.artworkSeed, current.title, Modifier.fillMaxSize())
                                    } else {
                                        TitlePlate(current.title, number, Modifier.fillMaxSize())
                                    }
                                    Text(
                                        count.toString(),
                                        color = Ink,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).background(Color.White, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(current.title, color = Mist, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                            if (inThisSeason.isNotEmpty()) {
                                WatchMeter(done = inThisSeason.size - left, total = inThisSeason.size, compact = true)
                            } else if (year != null) {
                                Text(year.toString(), color = Dim, fontSize = 13.sp, maxLines = 1)
                            }
                        }
                    }
                }
                CreditsBlock(seriesCredits, container, navigator, preview)
                DetailRelatedRows(container, navigator, current, preview)
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 4.dp),
                ) {
                    numbers.forEach { number ->
                        val season = seasons.firstOrNull { it.seasonNumber == number }
                        val label = season?.title ?: "Season $number"
                        val selected = number == openSeason
                        Text(
                            label,
                            color = if (selected) Mist else Dim,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            modifier = Modifier
                                .clickable { seasonNumber = number }
                                .padding(bottom = 8.dp)
                                .drawBehind {
                                    if (selected) {
                                        drawRect(FocusRing, topLeft = Offset(0f, size.height - 3.dp.toPx()), size = Size(size.width, 3.dp.toPx()))
                                    }
                                },
                        )
                    }
                }
                SeriesMark(logos, current)
                val episode = focused
                if (episode != null) {
                    Text(episode.title, color = Mist, fontSize = if (wide) 30.sp else 24.sp, fontWeight = FontWeight.Black, maxLines = 3, modifier = Modifier.padding(top = 8.dp).fillMaxWidth(if (wide) 0.72f else 1f))
                    Text(episodeMeta(episode, openSeason), color = Dim, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                    FactChips(episode)
                    Synopsis(episode.overview, tvLines = 3)
                }
                val episodeRow = rememberLazyListState()
                val episodeFocus = remember { FocusRequester() }
                var landedCount by remember(series.id) { mutableStateOf(-1) }
                LaunchedEffect(focusedId, inSeason.size) {
                    if (focusEpisodeId == null || landedCount == inSeason.size) return@LaunchedEffect
                    val index = inSeason.indexOfFirst { it.id == focusEpisodeId }
                    if (index < 0) return@LaunchedEffect
                    episodeRow.scrollToItem(index)
                    repeat(5) {
                        delay(40)
                        if (runCatching { episodeFocus.requestFocus() }.isSuccess) {
                            landedCount = inSeason.size
                            return@LaunchedEffect
                        }
                    }
                }
                LazyRow(state = episodeRow, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 14.dp).height(140.dp)) {
                    items(inSeason, key = { it.id }) { episode ->
                        val selected = episode.id == focused?.id
                        val landHere = focusEpisodeId != null && landedCount != inSeason.size && episode.id == focusEpisodeId
                        FocusCard(
                            onClick = {
                                focusedId = episode.id
                                if (!preview) {
                                    val at = episode.resumePositionMs ?: 0L
                                    scope.openAndPlay(container, navigator) {
                                        container.backend.openItem(episode, if (at > 15_000) at else 0L)
                                    }
                                }
                            },
                            onFocus = {
                                focusedId = episode.id
                                if (episode.id != pinnedEpisode) pinnedEpisode = null
                            },
                            modifier = Modifier
                                .width(236.dp)
                                .height(132.dp)
                                .then(if (landHere) Modifier.focusRequester(episodeFocus) else Modifier),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Box(Modifier.fillMaxSize().border(if (selected) 3.dp else 0.dp, Color(0xFFB388FF), RoundedCornerShape(10.dp))) {
                                if (!preview) {
                                    ServerImage(container.backend.posterUrls(episode), episode.artworkSeed, episode.title, Modifier.fillMaxSize())
                                } else {
                                    TitlePlate(episode.title, episode.episodeNumber ?: 0, Modifier.fillMaxSize())
                                }
                                if (episode.played) {
                                    Box(
                                        Modifier.align(Alignment.TopStart).padding(8.dp).size(22.dp).clip(CircleShape).background(Color(0xFFB388FF)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    "E${episode.episodeNumber ?: ""}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
                if (episode != null && !preview) {
                    val at = episode.resumePositionMs ?: 0L
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        DetailDisc(Icons.Filled.PlayArrow, if (at > 15_000) "Resume" else "Play") {
                            scope.openAndPlay(container, navigator) {
                                container.backend.openItem(episode, if (at > 15_000) at else 0L)
                            }
                        }
                        DetailDisc(Icons.Filled.Replay, "From start") {
                            scope.openAndPlay(container, navigator) { container.backend.openItem(episode, 0) }
                        }
                        DetailDisc(Icons.Filled.Visibility, if (episode.played) "Mark unplayed" else "Mark watched") {
                            scope.launch {
                                runCatching { container.backend.setPlayed(episode, !episode.played) }.onSuccess { updated ->
                                    episodes = episodes.map { if (it.id == updated.id) updated else it }
                                }
                            }
                        }
                        DetailDisc(if (episode.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, if (episode.favorite) "Remove favorite" else "Favorite") {
                            scope.launch {
                                runCatching { container.backend.setFavorite(episode, !episode.favorite) }.onSuccess { updated ->
                                    episodes = episodes.map { if (it.id == updated.id) updated else it }
                                }
                            }
                        }
                    }
                }
                val epCredits = episode ?: current
                var episodeCast by remember(epCredits.id) { mutableStateOf(epCredits.people) }
                LaunchedEffect(epCredits.id, epCredits.people.size, preview) {
                    episodeCast = if (preview) epCredits.people
                    else runCatching { container.backend.itemCredits(epCredits) }.getOrDefault(epCredits.people)
                }
                CreditsBlock(episodeCast, container, navigator, preview)
            }
        }
    }
}

@Composable
private fun Synopsis(text: String?, tvLines: Int) {
    val body = text?.trim().orEmpty()
    if (body.isEmpty()) return
    val wide = LocalConfiguration.current.screenWidthDp >= 720
    Text(
        body,
        color = Mist,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        maxLines = if (wide) tvLines else 18,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 10.dp).fillMaxWidth(if (wide) 0.62f else 1f),
    )
}

@Composable
private fun SeriesHeading(logos: List<String>, current: MediaItem) {
    SeriesMark(logos, current)
    val genres = genreLine(current.genres)
    if (genres.isNotBlank()) Text(genres, color = Dim, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
    Synopsis(current.overview, tvLines = 4)
}

@Composable
private fun SeriesMark(logos: List<String>, current: MediaItem) {
    ItemTitleLogo(logos, current.artworkSeed, current.title)
}

@Composable
private fun ItemTitleLogo(logos: List<String>, artworkSeed: Int, fallbackTitle: String) {
    if (logos.isEmpty()) {
        val wide = LocalConfiguration.current.screenWidthDp >= 720
        Text(
            fallbackTitle,
            color = Mist,
            fontSize = if (wide) 40.sp else 28.sp,
            fontWeight = FontWeight.Black,
            maxLines = 3,
        )
        return
    }
    val wide = LocalConfiguration.current.screenWidthDp >= 720
    val maxLogoHeight = if (wide) 120.dp else 96.dp
    BoxWithConstraints(
        Modifier
            .fillMaxWidth(if (wide) 0.68f else 1f)
            .heightIn(max = maxLogoHeight),
        contentAlignment = Alignment.CenterStart,
    ) {
        ServerImage(
            logos,
            artworkSeed,
            fallbackTitle,
            Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
private fun DetailDisc(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Box(
        Modifier
            .padding(end = 12.dp)
            .size(54.dp)
            .border(if (focused) 3.dp else 1.5.dp, if (focused) Color(0xFFB388FF) else Color.White.copy(alpha = 0.75f), CircleShape)
            .clip(CircleShape)
            .background(if (focused) Color.White else Color.White.copy(alpha = 0.16f))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = if (focused) Ink else Color.White, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun FactChips(item: MediaItem) {
    val chips = listOfNotNull(
        item.resolution,
        item.videoCodec,
        item.audioLabel,
        item.subtitleLabel?.let { label -> if (item.subtitleExtra > 0) "$label (+${item.subtitleExtra})" else label },
    )
    if (chips.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        chips.forEach { chip ->
            Text(
                chip,
                color = Mist,
                fontSize = 13.sp,
                modifier = Modifier.background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

private fun openPerson(navigator: Navigator, person: tv.netsky.core.model.Credit) {
    val tmdb = person.tmdbPersonId
        ?: person.id.removePrefix("tmdb:").takeIf { tv.netsky.core.tmdb.CreditsMerge.isTmdbOnly(person.id) }
    when {
        person.id.isNotBlank() && !tv.netsky.core.tmdb.CreditsMerge.isTmdbOnly(person.id) ->
            navigator.push(Route.Person(person.id, person.name, tmdb))
        !tmdb.isNullOrBlank() -> navigator.push(Route.Person("", person.name, tmdb))
        person.name.isNotBlank() -> navigator.push(Route.Person("", person.name, null))
    }
}

@Composable
private fun CreditsBlock(people: List<tv.netsky.core.model.Credit>, container: AppContainer, navigator: Navigator, preview: Boolean) {
    if (people.isEmpty()) return
    val organized = tv.netsky.core.catalog.PeopleCredits.organize(people)
    var showAllCast by remember(people) { mutableStateOf(false) }
    val narrow = LocalConfiguration.current.screenWidthDp < 720
    val castVisible = if (!narrow || showAllCast) organized.cast else organized.cast.take(18)
    if (organized.directors.isNotEmpty()) PeopleRow("Directors", organized.directors, container, navigator, preview)
    if (organized.writers.isNotEmpty()) PeopleRow("Writers", organized.writers, container, navigator, preview)
    if (organized.producers.isNotEmpty()) PeopleRow("Producers", organized.producers, container, navigator, preview)
    if (organized.composers.isNotEmpty()) PeopleRow("Composers", organized.composers, container, navigator, preview)
    if (organized.cinematographers.isNotEmpty()) PeopleRow("Cinematography", organized.cinematographers, container, navigator, preview)
    if (castVisible.isNotEmpty()) PeopleRow("Cast", castVisible, container, navigator, preview)
    if (narrow && organized.cast.size > castVisible.size) {
        ActionButton("See all cast (${organized.cast.size})") { showAllCast = true }
    }
}

@Composable
private fun PeopleRow(
    title: String,
    people: List<tv.netsky.core.model.Credit>,
    container: AppContainer,
    navigator: Navigator,
    preview: Boolean,
) {
    if (people.isEmpty()) return
    Text(title, color = Mist, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 10.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.height(164.dp)) {
        items(people, key = { "${it.id}:${it.name}:${it.role}" }) { person ->
            FocusCard(
                onClick = {
                    openPerson(navigator, person)
                },
                modifier = Modifier.width(96.dp),
                shape = CircleShape,
            ) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    val face = if (preview) emptyList() else container.backend.personUrls(person)
                    ServerImage(face, person.name.hashCode(), person.name, Modifier.size(78.dp).clip(CircleShape))
                    Text(person.name, color = Mist, fontSize = 12.sp, maxLines = 2, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                    person.role?.let {
                        Text(it, color = Dim, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRelatedRows(
    container: AppContainer,
    navigator: Navigator,
    item: MediaItem,
    preview: Boolean,
) {
    var similar by remember(item.id) { mutableStateOf<List<MediaItem>>(emptyList()) }
    var directorItems by remember(item.id) { mutableStateOf<List<MediaItem>>(emptyList()) }
    var producerItems by remember(item.id) { mutableStateOf<List<MediaItem>>(emptyList()) }
    val director = remember(item.people) { tv.netsky.core.catalog.PeopleCredits.primaryDirector(item.people) }
    val producer = remember(item.people) { tv.netsky.core.catalog.PeopleCredits.primaryProducer(item.people) }
    LaunchedEffect(item.id, item.people.size, preview) {
        if (preview) return@LaunchedEffect
        similar = runCatching { container.backend.similarItems(item.id) }.getOrDefault(emptyList())
        container.cache.remember(similar)
        val movies = item.type == MediaType.MOVIE
        director?.id?.takeIf { it.isNotBlank() }?.let { id ->
            directorItems = runCatching { container.backend.itemsFeaturingPerson(id, movies) }
                .getOrDefault(emptyList()).filter { it.id != item.id }
            container.cache.remember(directorItems)
        }
        producer?.id?.takeIf { it.isNotBlank() && it != director?.id }?.let { id ->
            producerItems = runCatching { container.backend.itemsFeaturingPerson(id, movies) }
                .getOrDefault(emptyList()).filter { it.id != item.id }
            container.cache.remember(producerItems)
        }
    }
    if (similar.isNotEmpty()) {
        PosterRow("More like this", similar, container, preview, sectionStart = 0.dp) {
            container.cache.remember(listOf(it))
            navigator.push(Route.Detail(it.id))
        }
    }
    director?.let { person ->
        if (directorItems.isNotEmpty()) {
            PosterRow("More from ${person.name}", directorItems, container, preview, sectionStart = 0.dp) {
                container.cache.remember(listOf(it))
                navigator.push(Route.Detail(it.id))
            }
        }
    }
    producer?.let { person ->
        if (producerItems.isNotEmpty()) {
            PosterRow("More from ${person.name}", producerItems, container, preview, sectionStart = 0.dp) {
                container.cache.remember(listOf(it))
                navigator.push(Route.Detail(it.id))
            }
        }
    }
}

private fun genreLine(genres: List<String>): String {
    if (genres.isEmpty()) return ""
    val shown = genres.take(4)
    val extra = genres.size - shown.size
    return shown.joinToString(", ") + if (extra > 0) ", +$extra" else ""
}

private fun episodeMeta(episode: MediaItem, seasonFallback: Int?): String {
    val at = episode.resumePositionMs ?: 0L
    val runtime = episode.runtimeMs
    val left = runtime?.takeIf { it > at }?.minus(at)
    val ends = left?.let { guideTime.format(java.util.Date(System.currentTimeMillis() + it)) }
    return listOfNotNull(
        "S${episode.seasonNumber ?: seasonFallback ?: 1} E${episode.episodeNumber ?: 1}",
        airedLabel(episode.premiere),
        runtime?.let { Durations.format(it) }?.takeIf { it.isNotEmpty() },
        left?.takeIf { at > 15_000 }?.let { "${Durations.format(it)} left" },
        Ratings.format(episode.communityRating)?.let { "$it★" },
        ends?.let { "Ends at $it" },
    ).joinToString("  ·  ")
}

private fun airedLabel(iso: String?): String? {
    val parts = iso?.split("-") ?: return null
    if (parts.size < 3) return null
    val day = parts[2].toIntOrNull() ?: return null
    val month = parts[1].toIntOrNull()?.minus(1)?.let { index ->
        arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec").getOrNull(index)
    } ?: return null
    return "$day $month ${parts[0]}"
}

private fun playSaved(container: AppContainer, navigator: Navigator, item: MediaItem) {
    val path = container.offline.location(item.id)
    playAndOpen(
        container,
        navigator,
        tv.netsky.app.data.PlaybackSpec(
            title = item.title,
            subtitle = "On this device",
            url = path,
            headers = emptyMap(),
            startMs = 0,
            kind = tv.netsky.core.model.PlayKind.ON_DEMAND,
            localFile = path,
        ),
    )
}

/** Season to show before the network answers. A clicked episode wins. */
private fun openingSeason(episodes: List<MediaItem>, focusEpisodeId: String?): Int? {
    val pin = focusEpisodeId?.let { id -> episodes.firstOrNull { it.id == id } }
    if (pin != null) return pin.seasonNumber
    if (focusEpisodeId != null) return null
    return episodes.firstOrNull { (it.resumePositionMs ?: 0L) > 15_000 }?.seasonNumber
        ?: episodes.firstOrNull { !it.played }?.seasonNumber
        ?: episodes.firstOrNull()?.seasonNumber
}

private fun seriesPlaceholder(container: AppContainer, seriesId: String, episodeId: String?): MediaItem? {
    val episode = episodeId?.let { container.cache.get(it) } ?: return null
    if (episode.seriesId != null && episode.seriesId != seriesId) return null
    return MediaItem(
        id = seriesId,
        title = episode.seriesName ?: episode.title,
        type = MediaType.SERIES,
        primaryTag = episode.seriesPrimaryTag,
        artworkSeed = episode.artworkSeed,
    )
}

private suspend fun warmNextUp(container: AppContainer, episodes: List<MediaItem>) {
    val gate = Semaphore(2)
    val ids = episodes.mapNotNull { it.seriesId }.distinct().take(12)
    coroutineScope {
        ids.map { seriesId ->
            async {
                if (container.series.peek(seriesId)?.episodes?.isNotEmpty() == true) return@async
                gate.withPermit {
                    val seasons = runCatching { container.backend.seasons(seriesId) }.getOrDefault(emptyList())
                    val found = runCatching { container.backend.episodes(seriesId) }.getOrDefault(emptyList())
                    val series = runCatching { container.backend.fetchItem(seriesId) }.getOrNull()
                    if (series != null) container.cache.remember(listOf(series))
                    container.cache.remember(seasons + found)
                    container.series.save(tv.netsky.core.model.SeriesBundle(seriesId, series, seasons, found))
                }
            }
        }.forEach { it.join() }
    }
}

internal fun episodeCaption(item: MediaItem): String {
    val code = if (item.seasonNumber != null && item.episodeNumber != null) {
        "S${item.seasonNumber} E${item.episodeNumber}"
    } else {
        null
    }
    val name = if (item.seriesName != null) item.title else null
    return listOfNotNull(code, name).joinToString("  ·  ").ifBlank { item.title }
}

@Composable
fun DetailScreen(container: AppContainer, navigator: Navigator, itemId: String, episodeId: String? = null) {
    val vault by container.session.vault.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var current by remember(itemId) {
        val stored = if (vault.preview || vault.offline) null else container.series.peek(itemId)?.series
        val local = if (vault.offline) container.offline.saved().firstOrNull { it.id == itemId } else null
        mutableStateOf(
            local
                ?: container.cache.get(itemId)
                ?: stored
                ?: seriesPlaceholder(container, itemId, episodeId)
                ?: if (vault.preview) ShowcaseCatalog.item(itemId) else null,
        )
    }
    LaunchedEffect(itemId, vault.preview, vault.offline) {
        if (vault.preview || vault.offline) return@LaunchedEffect
        val fresh = runCatching { container.backend.fetchItem(itemId) }.getOrNull() ?: return@LaunchedEffect
        current = fresh
        container.cache.remember(listOf(fresh))
    }
    val item = current
    if (item == null) {
        StatusLine("that title wandered off")
        return
    }
    var download by remember { mutableStateOf<String?>(null) }
    var downloadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val saved = container.offline.has(item.id)
    if (item.type == MediaType.SERIES) {
        SeriesPage(container, navigator, item, vault.preview, episodeId)
        return
    }
    MoviePage(
        container = container,
        navigator = navigator,
        item = item,
        preview = vault.preview,
        offline = vault.offline,
        saved = saved,
        download = download,
        downloading = downloadJob != null,
        onPlayed = { played ->
            scope.launch {
                runCatching { container.backend.setPlayed(item, played) }.onSuccess { updated ->
                    container.cache.remember(listOf(updated))
                    current = updated
                }
            }
        },
        onFavorite = { favorite ->
            scope.launch {
                runCatching { container.backend.setFavorite(item, favorite) }.onSuccess { updated ->
                    container.cache.remember(listOf(updated))
                    current = updated
                }
            }
        },
        onDownload = {
            container.offline.tryDirectory(container.settings.settings.value.playback.downloadDirectory)
            downloadJob = scope.launch {
                val (url, headers) = container.backend.downloadRequest(item)
                runCatching {
                    container.offline.download(
                        item.id,
                        item.title,
                        url,
                        headers,
                        container.http,
                        item.type,
                        item.overview,
                        item.year,
                        item.runtimeMs,
                        item.seriesName,
                        item.seasonNumber,
                        item.episodeNumber,
                    ) { fraction ->
                        download = "Saving ${(fraction * 100).toInt()}%"
                    }
                }.onSuccess { download = null }
                    .onFailure { if (it !is kotlinx.coroutines.CancellationException) download = explain(it) }
                downloadJob = null
            }
        },
        onCancelDownload = {
            container.offline.cancel(item.id)
            downloadJob?.cancel()
            downloadJob = null
            download = null
        },
    )
}

@Composable
private fun ThemeBed(container: AppContainer, itemId: String, enabled: Boolean) {
    if (!enabled || itemId.isBlank()) return
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.DisposableEffect(itemId) {
        val job = kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
            val request = withContext(Dispatchers.IO) {
                runCatching { container.backend.themeAudio(itemId) }.getOrNull()
            } ?: return@launch
            val (url, headers) = request
            val source = OkHttpDataSource.Factory(container.http).setDefaultRequestProperties(headers)
            val player = ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(source))
                .build()
            player.volume = 0.45f
            player.repeatMode = Player.REPEAT_MODE_ONE
            player.setMediaItem(ExoItem.fromUri(url))
            player.prepare()
            player.play()
            try {
                suspendCancellableCoroutine<Unit> { }
            } finally {
                player.release()
            }
        }
        onDispose { job.cancel() }
    }
}

@Composable
private fun MoviePage(
    container: AppContainer,
    navigator: Navigator,
    item: MediaItem,
    preview: Boolean,
    offline: Boolean,
    saved: Boolean,
    download: String?,
    downloading: Boolean,
    onPlayed: (Boolean) -> Unit,
    onFavorite: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val wide = LocalConfiguration.current.screenWidthDp >= 720
    ThemeBed(container, item.id, enabled = !preview && !offline)
    val urls = if (preview) emptyList() else container.backend.backdropUrls(item)
    val logos = if (preview) emptyList() else container.backend.logoUrls(item)
    val resume = item.resumePositionMs ?: 0L
    var credits by remember(item.id) { mutableStateOf(item.people) }
    LaunchedEffect(item.id, item.people.size, preview) {
        if (preview) {
            credits = item.people
        } else {
            credits = runCatching { container.backend.itemCredits(item) }.getOrDefault(item.people)
        }
    }
    Box(Modifier.fillMaxSize().background(Ink)) {
        if (wide) {
            ServerImage(urls, item.artworkSeed, item.title, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Ink.copy(alpha = 0.96f), Ink.copy(alpha = 0.72f), Color.Transparent))))
        } else {
            ServerImage(urls, item.artworkSeed, item.title, Modifier.fillMaxWidth().height(220.dp))
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = if (wide) 36.dp else 16.dp,
                    top = if (wide) 28.dp else 232.dp,
                    end = if (wide) 36.dp else 16.dp,
                    bottom = 28.dp,
                ),
        ) {
            if (preview) Text("PREVIEW  ·  art is a plate, not a poster", color = Gold, fontFamily = FontFamily.Monospace)
            SeriesMark(logos, item)
            val genres = genreLine(item.genres)
            if (genres.isNotBlank()) Text(genres, color = Dim, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            val meta = listOfNotNull(
                item.year?.toString(),
                item.runtimeMs?.let { Durations.format(it) }?.takeIf { it.isNotEmpty() },
                Ratings.format(item.communityRating)?.let { "$it★" },
                item.officialRating,
            ).joinToString("  ·  ")
            if (meta.isNotBlank()) Text(meta, color = Dim, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            FactChips(item)
            Synopsis(item.overview, tvLines = 4)
            if (!preview) {
                Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    DetailDisc(Icons.Filled.PlayArrow, if (offline) "Play" else if (resume > 15_000) "Resume" else "Play") {
                        if (offline) playSaved(container, navigator, item)
                        else scope.openAndPlay(container, navigator) { container.backend.openItem(item, if (resume > 15_000) resume else 0L) }
                    }
                    if (!offline && resume > 15_000) {
                        DetailDisc(Icons.Filled.Replay, "From start") {
                            scope.openAndPlay(container, navigator) { container.backend.openItem(item, 0) }
                        }
                    }
                    if (!offline) {
                        DetailDisc(Icons.Filled.Visibility, if (item.played) "Mark unplayed" else "Mark watched") {
                            onPlayed(!item.played)
                        }
                        DetailDisc(if (item.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, if (item.favorite) "Remove favorite" else "Favorite") {
                            onFavorite(!item.favorite)
                        }
                    }
                }
                if (!offline) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 14.dp)) {
                    if (saved) {
                        ActionButton("Play offline") { playSaved(container, navigator, item) }
                    } else if (downloading) {
                        ActionButton("Cancel") { onCancelDownload() }
                        Text(download ?: "Saving", color = Dim, modifier = Modifier.padding(top = 10.dp))
                    } else {
                        ActionButton(download ?: "Download") { onDownload() }
                    }
                    val seriesId = item.seriesId
                    if (item.type == MediaType.EPISODE && !seriesId.isNullOrBlank()) {
                        ActionButton("Series") {
                            scope.launch {
                                val series = runCatching { container.backend.fetchItem(seriesId) }.getOrNull()
                                if (series != null) {
                                    container.cache.remember(listOf(series))
                                    navigator.push(Route.Detail(series.id))
                                }
                            }
                        }
                    }
                }
            }
            CreditsBlock(credits, container, navigator, preview)
            DetailRelatedRows(container, navigator, item, preview)
        }
    }
}

@Composable
fun CollectionScreen(container: AppContainer, navigator: Navigator, name: String) {
    val vault by container.session.vault.collectAsStateWithLifecycle()
    var items by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var ready by remember(name) { mutableStateOf(false) }
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val christmasHub = name.equals("Christmas", ignoreCase = true)
    var christmasMenu by remember { mutableStateOf("TV") }
    val collectionName = if (christmasHub) {
        if (christmasMenu == "Movies") "Christmas Movies" else "Christmas TV"
    } else {
        name
    }
    LaunchedEffect(collectionName, vault.preview) {
        ready = false
        runCatching {
            if (vault.preview) previewCollection(collectionName, settings) else container.backend.collection(collectionName)
        }.onSuccess {
            items = it
            container.cache.remember(items)
            ready = true
        }.onFailure { error = explain(it) }
    }
    val heading = collectionHeading(collectionName)
    val rowTitle = if (christmasHub) collectionHeading(collectionName) else heading
    Column(Modifier.fillMaxSize().background(Ink).padding(28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ActionButton("Back") { navigator.back() }
            Spacer(Modifier.width(16.dp))
            Text(
                if (christmasHub) "Christmas" else heading,
                color = if (christmasHub || name.equals("Christmas", ignoreCase = true)) Gold else Mist,
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
            )
        }
        if (christmasHub) {
            Row(
                Modifier.padding(top = 10.dp, bottom = 4.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NavChip("TV", selected = christmasMenu == "TV") { christmasMenu = "TV" }
                NavChip("Movies", selected = christmasMenu == "Movies") { christmasMenu = "Movies" }
            }
        }
        Text(
            "Everything filed here, including titles you already watched this year.",
            color = Dim,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
        )
        if (!ready && error == null) {
            StatusLine("fetching $rowTitle")
        } else if (items.isEmpty()) {
            StatusLine(error ?: "nothing filed under $rowTitle")
        } else {
            PosterRow(
                rowTitle,
                items,
                container,
                vault.preview,
                seriesFace = collectionName.equals("Christmas TV", ignoreCase = true),
            ) { navigator.push(Route.Detail(it.id)) }
        }
    }
}

private fun collectionHeading(name: String): String = when {
    name.equals("Christmas TV", ignoreCase = true) -> "Christmas TV"
    name.equals("Christmas Movies", ignoreCase = true) -> "Christmas Movies"
    name.equals("Christmas", ignoreCase = true) -> "Christmas"
    name.equals("Halloween", ignoreCase = true) -> "Halloween"
    name.equals("Bonfire", ignoreCase = true) || name.equals("Bonfire Night", ignoreCase = true) -> "Bonfire Night"
    name.equals("Movies", ignoreCase = true) -> "Films"
    name.equals("TV", ignoreCase = true) -> "TV shows"
    name.startsWith("movie:") || name.startsWith("series:") -> name.substringAfter(":")
    else -> name
}

private fun previewCollection(name: String, settings: tv.netsky.core.model.NetSkySettings): List<MediaItem> {
    val all = ShowcaseCatalog.home(settings.onDemand).rows.flatMap { it.items }.distinctBy { it.id }
    val festive = ShowcaseCatalog.christmasPool()
    val dressed = (all + festive).distinctBy { it.id }
    return when {
        name.equals("Christmas TV", ignoreCase = true) -> Christmas.orderedTv(dressed)
        name.equals("Christmas Movies", ignoreCase = true) -> Christmas.orderedMovies(dressed)
        name.equals("Christmas", ignoreCase = true) -> Christmas.orderedTv(dressed) + Christmas.orderedMovies(dressed)
        name.equals("Halloween", ignoreCase = true) -> all.filter { Halloween.matches(it) }
        name.equals("Bonfire", ignoreCase = true) || name.equals("Bonfire Night", ignoreCase = true) -> all.filter { Bonfire.matches(it) }
        name.equals("Movies", ignoreCase = true) -> all.filter { it.type == MediaType.MOVIE }
        name.equals("TV", ignoreCase = true) -> all.filter { it.type == MediaType.SERIES }
        name.startsWith("movie:") -> all.filter { item ->
            item.type == MediaType.MOVIE && item.genres.any { it.equals(name.substringAfter(":"), ignoreCase = true) }
        }
        name.startsWith("series:") -> all.filter { item ->
            item.type == MediaType.SERIES && item.genres.any { it.equals(name.substringAfter(":"), ignoreCase = true) }
        }
        else -> all.filter { item -> item.genres.any { it.equals(name, ignoreCase = true) } }
    }
}

@Composable
private fun LiveScreen(
    container: AppContainer,
    navigator: Navigator,
    preview: Boolean,
    offline: Boolean,
    settings: tv.netsky.core.model.NetSkySettings,
    section: Section,
    touchLayout: Boolean,
) {
    var guide by remember {
        val saved = if (preview || offline) null else container.shelves.guide()
        val span = if (saved == null) 0L else saved.windowEndEpochSec - saved.windowStartEpochSec
        mutableStateOf(saved?.takeIf { span in 1..(22 * 3600L) })
    }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(preview, offline) {
        if (offline) return@LaunchedEffect
        if (preview) {
            guide = previewGuide(settings)
            return@LaunchedEffect
        }
        while (isActive) {
            runCatching { container.backend.guide() }
                .onSuccess {
                    error = null
                    guide = it
                    container.shelves.saveGuide(it)
                }
                .onFailure { if (guide == null) error = explain(it) }
            delay(90_000)
        }
    }
    if (offline) {
        Column(Modifier.fillMaxSize().padding(36.dp), verticalArrangement = Arrangement.Center) {
            Text("Live needs TVHeadend.", color = Mist, fontSize = 22.sp)
            Spacer(Modifier.height(16.dp))
            ActionButton("Try the saved servers") { navigator.push(Route.Reach) }
        }
        return
    }
    val snapshot = guide
    if (snapshot == null) {
        Column(Modifier.fillMaxSize().padding(36.dp), verticalArrangement = Arrangement.Center) {
            Text(error ?: "waiting on the guide", color = if (error == null) Dim else Coral, fontSize = 22.sp)
            if (error != null) {
                Spacer(Modifier.height(16.dp))
                ActionButton("Sign in to TVHeadend again") { navigator.push(Route.Setup) }
            }
        }
        return
    }
    val now = System.currentTimeMillis() / 1000
    val bouquets = snapshot.channels.flatMap { it.channel.bouquets }.distinct().sorted()
    var bouquet by remember { mutableStateOf(container.playback.guideBouquet?.takeIf { it in bouquets }) }
    val lanes = if (bouquet.isNullOrBlank()) snapshot.channels else snapshot.channels.filter { bouquet in it.channel.bouquets }
    val scroll = rememberScrollState()
    val listState = rememberLazyListState()
    val span = (snapshot.windowEndEpochSec - snapshot.windowStartEpochSec).coerceAtLeast(1L)
    val hourWidth = 240.dp
    val timelineWidth = hourWidth * (span / 3600f)
    val channelWidth = 168.dp
    var jump by remember { mutableIntStateOf(0) }
    var placed by remember(snapshot.windowStartEpochSec, jump) { mutableStateOf(false) }
    var followScroll by remember(snapshot.windowStartEpochSec, jump) { mutableStateOf(false) }
    LaunchedEffect(snapshot) { container.playback.liveGuide = snapshot }
    LaunchedEffect(snapshot.windowStartEpochSec, jump) {
        followScroll = false
        while (isActive && scroll.maxValue <= 0) delay(16)
        if (!isActive || scroll.maxValue <= 0) return@LaunchedEffect
        val saved = container.playback.guideEpochSec
        val focus = saved ?: now
        val frac = ((focus - snapshot.windowStartEpochSec).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        val lead = if (saved == null) scroll.viewportSize / 5 else 0
        val target = (scroll.maxValue * frac).toInt() - lead
        scroll.scrollTo(target.coerceIn(0, scroll.maxValue))
        placed = true
        delay(120)
        followScroll = true
    }
    LaunchedEffect(scroll, snapshot.windowStartEpochSec) {
        snapshotFlow { followScroll to placed to (scroll.value to scroll.maxValue) }.collect { (ready, pair) ->
            val (following, placedNow) = ready
            val (value, max) = pair
            if (!following || !placedNow || max <= 0) return@collect
            val frac = value.toFloat() / max.toFloat()
            container.playback.guideEpochSec = snapshot.windowStartEpochSec + (span * frac).toLong()
        }
    }
    val restoreId = container.playback.guideChannelId
    val rowFocus = remember { FocusRequester() }
    var restored by remember { mutableStateOf(restoreId == null) }
    LaunchedEffect(lanes) {
        if (restored) return@LaunchedEffect
        val id = restoreId ?: return@LaunchedEffect
        val index = lanes.indexOfFirst { it.channel.id == id }
        if (index < 0) {
            restored = true
            return@LaunchedEffect
        }
        repeat(8) {
            if (listState.layoutInfo.totalItemsCount > index) {
                listState.scrollToItem(index)
                return@repeat
            }
            delay(32)
        }
        repeat(8) {
            delay(40)
            if (runCatching { rowFocus.requestFocus() }.isSuccess) {
                restored = true
                return@LaunchedEffect
            }
        }
        restored = true
    }
    fun tune(lane: tv.netsky.core.model.GuideChannel, airing: tv.netsky.core.model.Airing?) {
        if (preview) return
        container.playback.guideChannelId = lane.channel.id
        container.playback.guideEpochSec = airing?.startEpochSec ?: now
        container.playback.guideBouquet = bouquet
        container.playback.liveGuide = snapshot
        container.playback.liveStops = lanes.map { entry ->
            ZapStop(entry.channel.id, entry.channel.name, entry.nowAndNext(now).now?.title)
        }
        playAndOpen(
            container,
            navigator,
            container.backend.livePlay(
                lane.channel.id,
                lane.channel.name,
                airing?.title,
                airing?.startEpochSec,
                airing?.endEpochSec,
            ),
        )
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavChip("All", selected = bouquet == null) {
                bouquet = null
                container.playback.guideBouquet = null
            }
            bouquets.forEach { name ->
                NavChip(name, selected = name == bouquet) {
                    bouquet = name
                    container.playback.guideBouquet = name
                }
            }
            NavChip("Now", selected = false) {
                container.playback.guideEpochSec = now
                jump += 1
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(channelWidth).padding(start = 8.dp)) {
                Text(snapshot.serverName, color = Dim, fontFamily = FontFamily.Monospace, fontSize = 12.sp, maxLines = 1)
                if (snapshot.preview) Text("sample", color = Gold, fontSize = 11.sp)
            }
            Box(Modifier.weight(1f).horizontalScroll(scroll)) {
                GuideRuler(snapshot.windowStartEpochSec, snapshot.windowEndEpochSec, timelineWidth, hourWidth, now)
            }
        }
        if (lanes.isEmpty()) {
            StatusLine("No channels in this bouquet")
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(lanes, key = { it.channel.id }) { lane ->
                val onNow = lane.nowAndNext(now).now
                Row(Modifier.fillMaxWidth().height(72.dp), verticalAlignment = Alignment.CenterVertically) {
                    FocusCard(
                        onClick = { tune(lane, onNow) },
                        onFocus = { if (restored) container.playback.guideChannelId = lane.channel.id },
                        modifier = Modifier
                            .width(channelWidth)
                            .fillMaxHeight()
                            .then(if (!restored && lane.channel.id == restoreId) Modifier.focusRequester(rowFocus) else Modifier),
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalArrangement = Arrangement.Center) {
                            if (settings.live.showChannelNumbers && lane.channel.numberLabel.isNotBlank()) {
                                Text(lane.channel.numberLabel, color = Sky, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            }
                            Text(lane.channel.name, color = Mist, fontWeight = FontWeight.Bold, maxLines = 2, fontSize = 14.sp)
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight().horizontalScroll(scroll)) {
                        Box(Modifier.width(timelineWidth).fillMaxHeight()) {
                            lane.airings.forEach { airing ->
                                val leftSec = (airing.startEpochSec - snapshot.windowStartEpochSec).coerceAtLeast(0L)
                                val rightSec = (airing.endEpochSec - snapshot.windowStartEpochSec).coerceAtMost(span)
                                if (rightSec <= leftSec) return@forEach
                                val left = timelineWidth * (leftSec.toFloat() / span.toFloat())
                                val width = (timelineWidth * ((rightSec - leftSec).toFloat() / span.toFloat())).coerceAtLeast(72.dp)
                                val current = now in airing.startEpochSec until airing.endEpochSec
                                FocusCard(
                                    onClick = { tune(lane, airing) },
                                    onFocus = { if (restored) container.playback.guideChannelId = lane.channel.id },
                                    modifier = Modifier.offset(x = left).width(width).fillMaxHeight().padding(vertical = 4.dp, horizontal = 2.dp),
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.Center) {
                                        Text(
                                            guideSpan(airing.startEpochSec, airing.endEpochSec),
                                            color = if (current) Gold else Dim,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                        )
                                        Text(airing.title, color = Mist, fontWeight = FontWeight.SemiBold, maxLines = 1, fontSize = 13.sp)
                                    }
                                }
                            }
                            if (lane.airings.isEmpty()) {
                                val leftSec = (now - snapshot.windowStartEpochSec).coerceIn(0L, span)
                                val left = timelineWidth * (leftSec.toFloat() / span.toFloat())
                                FocusCard(
                                    onClick = { tune(lane, null) },
                                    onFocus = { if (restored) container.playback.guideChannelId = lane.channel.id },
                                    modifier = Modifier.offset(x = left).width(220.dp).fillMaxHeight().padding(vertical = 4.dp, horizontal = 2.dp),
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center) {
                                        Text("No guide", color = Dim, fontSize = 11.sp)
                                        Text(lane.channel.name, color = Mist, fontWeight = FontWeight.SemiBold, maxLines = 1, fontSize = 13.sp)
                                    }
                                }
                            }
                            val nowFrac = ((now - snapshot.windowStartEpochSec).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                            Box(
                                Modifier
                                    .offset(x = timelineWidth * nowFrac)
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(Gold),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideRuler(startSec: Long, endSec: Long, width: androidx.compose.ui.unit.Dp, hourWidth: androidx.compose.ui.unit.Dp, nowSec: Long) {
    val span = (endSec - startSec).coerceAtLeast(1L)
    Box(Modifier.width(width).height(36.dp)) {
        var tick = startSec - java.lang.Math.floorMod(startSec, 1800L)
        var previousDay = ""
        while (tick < endSec) {
            if (tick >= startSec) {
                val day = guideDay.format(java.util.Date(tick * 1000))
                val label = if (day != previousDay) {
                    previousDay = day
                    guideClock.format(java.util.Date(tick * 1000))
                } else {
                    guideTime.format(java.util.Date(tick * 1000))
                }
                val left = hourWidth * ((tick - startSec).toFloat() / 3600f)
                Text(
                    label,
                    color = Dim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    modifier = Modifier.offset(x = left).width(hourWidth),
                )
            }
            tick += 1800
        }
        val nowFrac = ((nowSec - startSec).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        Box(Modifier.offset(x = width * nowFrac).width(2.dp).fillMaxHeight().background(Gold))
    }
}

@Composable
private fun RetroScreen(
    container: AppContainer,
    navigator: Navigator,
    preview: Boolean,
    offline: Boolean,
    settings: tv.netsky.core.model.NetSkySettings,
    section: Section,
    touchLayout: Boolean,
) {
    val savedSurf = remember { if (preview || offline) emptyList() else container.shelves.retro() }
    val staleSurf = remember {
        tv.netsky.core.catalog.SurfCatalogue.legacySavedLineup(savedSurf) ||
            tv.netsky.core.catalog.SurfCatalogue.earlyAlphabetStub(savedSurf)
    }
    var channels by remember { mutableStateOf(if (staleSurf) emptyList() else savedSurf) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var seenEpoch by remember { mutableStateOf(settings.retro.surfEpochMs) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(preview, offline, settings.retro.surfEpochMs) {
        if (offline) return@LaunchedEffect
        if (preview) {
            channels = previewRetro(settings)
            container.playback.surfChannels = channels
            return@LaunchedEffect
        }
        val epoch = settings.retro.surfEpochMs
        if (epoch != seenEpoch) {
            seenEpoch = epoch
            channels = emptyList()
            error = null
            status = "Loading every show"
        }
        while (isActive) {
            if (status == null) status = "Loading every show"
            runCatching { container.backend.retro { status = it } }
                .onSuccess {
                    error = null
                    status = null
                    if (tv.netsky.core.catalog.SurfCatalogue.acceptAfterReset(channels, it)) {
                        channels = it
                        container.playback.surfChannels = it
                        container.shelves.saveRetro(it)
                    }
                }
                .onFailure {
                    status = null
                    if (channels.isEmpty()) error = explain(it)
                }
            delay(15 * 60_000L)
        }
    }
    if (offline) {
        Column(Modifier.fillMaxSize().padding(36.dp), verticalArrangement = Arrangement.Center) {
            Text("Surf needs the library server.", color = Mist, fontSize = 22.sp)
            Spacer(Modifier.height(16.dp))
            ActionButton("Try the saved servers") { navigator.push(Route.Reach) }
        }
        return
    }
    if (channels.isEmpty()) {
        StatusLine(error ?: status ?: if (staleSurf) "Loading every show" else "Updating the channels")
        return
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }
    val surfOrigin = settings.retro.surfEpochMs
    val blockStart = SurfSchedule.blockStart(now, surfOrigin)
    val blockEnd = blockStart + SurfSchedule.BLOCK_MS
    val hourWidth = 150.dp
    val timelineWidth = hourWidth * 12
    val channelWidth = 168.dp
    val scroll = rememberScrollState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    var alignedBlock by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(blockStart) {
        if (alignedBlock == blockStart) return@LaunchedEffect
        val hourPx = with(density) { hourWidth.toPx() }
        val lead = with(density) { 28.dp.toPx() }
        val target = ((now - blockStart).toFloat() / 3_600_000f * hourPx - lead).toInt().coerceAtLeast(0)
        scroll.scrollTo(target)
        alignedBlock = blockStart
    }
    fun playSlot(channel: RetroChannel, slot: tv.netsky.core.model.BroadcastSlot) {
        if (preview) return
        container.playback.surfChannels = channels
        val offset = if (now in slot.startEpochMs until slot.endEpochMs) (now - slot.startEpochMs).coerceAtLeast(0L) else 0L
        scope.openAndPlay(container, navigator) {
            container.backend.openItem(slot.item, offset).copy(
                kind = tv.netsky.core.model.PlayKind.RETRO,
                subtitle = channel.name,
                upNext = null,
                surfChannel = channel.number,
                surfSlotStartMs = slot.startEpochMs,
            )
        }
    }
    Column(Modifier.fillMaxSize().background(Ink)) {
        Text(
            "SURF  ·  12 HOURS",
            color = Gold,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 28.dp, top = 14.dp, bottom = 2.dp),
        )
        if (status != null) {
            Text(status.orEmpty(), color = Dim, fontSize = 13.sp, modifier = Modifier.padding(start = 28.dp, bottom = 6.dp))
        } else {
            Spacer(Modifier.height(6.dp))
        }
        Row(Modifier.padding(horizontal = 12.dp)) {
            Spacer(Modifier.width(channelWidth))
            Box(Modifier.weight(1f).horizontalScroll(scroll)) {
                GuideRuler(blockStart / 1000, blockEnd / 1000, timelineWidth, hourWidth, now / 1000)
            }
        }
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
            items(channels, key = { it.number }) { channel ->
                val listings = SurfSchedule.guide(channel.items, channel.number, now, surfOrigin)
                val onAir = SurfSchedule.onAir(listings, now)
                val color = teletext(channel.color)
                Row(Modifier.fillMaxWidth().height(78.dp).padding(bottom = 4.dp)) {
                    FocusCard(
                        onClick = { onAir?.let { playSlot(channel, it) } },
                        modifier = Modifier.width(channelWidth).fillMaxHeight(),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalArrangement = Arrangement.Center) {
                            Text(
                                channel.number.toString().padStart(2, '0'),
                                color = color,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                            )
                            Text(channel.name, color = Mist, fontWeight = FontWeight.Bold, maxLines = 1, fontSize = 14.sp)
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight().horizontalScroll(scroll)) {
                        Box(Modifier.width(timelineWidth).fillMaxHeight()) {
                            listings.forEach { slot ->
                                val leftMs = (slot.startEpochMs - blockStart).coerceAtLeast(0L)
                                val rightMs = (slot.endEpochMs - blockStart).coerceAtMost(SurfSchedule.BLOCK_MS)
                                if (rightMs <= leftMs) return@forEach
                                val left = timelineWidth * (leftMs.toFloat() / SurfSchedule.BLOCK_MS.toFloat())
                                val width = (timelineWidth * ((rightMs - leftMs).toFloat() / SurfSchedule.BLOCK_MS.toFloat())).coerceAtLeast(88.dp)
                                val current = now in slot.startEpochMs until slot.endEpochMs
                                val title = slot.item.seriesName?.takeIf { slot.item.type == MediaType.EPISODE } ?: slot.item.title
                                Box(
                                    Modifier
                                        .offset(x = left)
                                        .width(width)
                                        .fillMaxHeight()
                                        .padding(vertical = 4.dp, horizontal = 2.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (current) Panel else InkDeep),
                                ) {
                                    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.Center) {
                                        Text(
                                            guideTime.format(java.util.Date(slot.startEpochMs)),
                                            color = if (current) color else Dim,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                        )
                                        Text(title, color = if (slot.endEpochMs <= now) Dim else Mist, fontWeight = FontWeight.SemiBold, maxLines = 1, fontSize = 13.sp)
                                    }
                                }
                            }
                            val nowFrac = ((now - blockStart).toFloat() / SurfSchedule.BLOCK_MS.toFloat()).coerceIn(0f, 1f)
                            Box(Modifier.offset(x = timelineWidth * nowFrac).width(2.dp).fillMaxHeight().background(Gold))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchMeter(done: Int, total: Int, compact: Boolean) {
    if (total <= 0) return
    val left = (total - done).coerceAtLeast(0)
    val fraction = (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 8.dp, bottom = if (compact) 0.dp else 10.dp)) {
        Text(
            when {
                left == 0 -> "All watched"
                compact -> "$left to watch"
                else -> "$left still to watch"
            },
            color = Mist,
            fontSize = if (compact) 13.sp else 16.sp,
            fontWeight = FontWeight.Medium,
        )
        if (!compact) {
            Text("$done of $total", color = Dim, fontSize = 13.sp)
        }
        Box(
            Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .height(if (compact) 4.dp else 6.dp)
                .background(Line, RoundedCornerShape(99.dp)),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .background(FocusRing, RoundedCornerShape(99.dp)),
            )
        }
    }
}

@Composable
private fun ThemeChoice(
    container: AppContainer,
    current: tv.netsky.core.model.ThemeStyle,
    style: tv.netsky.core.model.ThemeStyle,
    title: String,
    caption: String,
    ink: Color,
    mark: Color,
) {
    val scope = rememberCoroutineScope()
    val selected = current == style
    FocusCard(onClick = {
        scope.launch { container.settings.update { it.copy(theme = style) } }
    }, modifier = Modifier.width(240.dp).height(92.dp), shape = RoundedCornerShape(8.dp)) {
        Box(Modifier.fillMaxSize().background(ink).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(mark))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(if (selected) "Selected" else caption, color = Color(0xFFB3B3B3), fontSize = 13.sp)
                }
            }
        }
    }
}

private suspend fun moveHomeRow(container: AppContainer, ids: List<String>, index: Int, delta: Int) {
    val next = ids.toMutableList()
    val target = index + delta
    if (target !in next.indices) return
    val moved = next.removeAt(index)
    next.add(target, moved)
    container.settings.update { current ->
        current.copy(onDemand = current.onDemand.copy(homeOrder = next))
    }
}

@Composable
private fun SettingsScreen(container: AppContainer, navigator: Navigator, section: Section, touchLayout: Boolean) {
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val vault by container.session.vault.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var logo by remember(settings.live.freeLogoBaseUrl) { mutableStateOf(settings.live.freeLogoBaseUrl) }
    var xmltv by remember(settings.live.xmltvUrl) { mutableStateOf(settings.live.xmltvUrl) }
    var folder by remember(settings.playback.downloadDirectory) { mutableStateOf(settings.playback.downloadDirectory) }
    var folderNote by remember { mutableStateOf<String?>(null) }
    val folderContext = androidx.compose.ui.platform.LocalContext.current
    val browseFolder = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { folderContext.contentResolver.takePersistableUriPermission(uri, flags) }
        folder = uri.toString()
        val problem = container.offline.tryDirectory(folder)
        folderNote = problem ?: "Saving into the folder you picked."
        if (problem == null) {
            scope.launch {
                container.settings.update { current ->
                    current.copy(playback = current.playback.copy(downloadDirectory = folder))
                }
            }
        }
    }
    LazyColumn(
        Modifier
            .fillMaxSize()
            .then(if (touchLayout) Modifier.padding(36.dp) else Modifier.tvContentSafeArea(true).padding(horizontal = 36.dp)),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Settings", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black)
            Text(
                "${when (vault.jellyfin?.product) { "emby" -> "Emby"; "plex" -> "Plex"; else -> "Jellyfin" }}: ${vault.jellyfin?.serverName ?: "not connected"}    TVHeadend: ${vault.tvheadend?.serverName ?: "not connected"}",
                color = Dim,
                fontFamily = FontFamily.Monospace,
            )
        }
        item {
            val context = androidx.compose.ui.platform.LocalContext.current
            var updateNote by remember { mutableStateOf("Installed ${tv.netsky.app.BuildConfig.VERSION_NAME}") }
            var updating by remember { mutableStateOf(false) }
            Pill(if (updating) "Updating" else "Update NetSky") {
                if (!updating) {
                    updating = true
                    updateNote = "Checking for a newer build"
                    scope.launch {
                        try {
                            tv.netsky.app.data.AppUpdate(context, container.http).installLatest { updateNote = it }
                        } catch (_: Exception) {
                            updateNote = "The update did not start."
                        } finally {
                            updating = false
                        }
                    }
                }
            }
            Text(updateNote, color = Mist, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp).fillMaxWidth(0.8f))
        }
        item { Field("free logo folder", logo) { logo = it } }
        item { Field("xmltv address", xmltv) { xmltv = it } }
        item {
            Pill("keep those addresses") {
                scope.launch {
                    container.settings.update { current ->
                        current.copy(live = current.live.copy(freeLogoBaseUrl = logo.trim(), xmltvUrl = xmltv.trim()))
                    }
                }
            }
        }
        item {
            Text("Look", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Three colour themes for the app.", color = Dim, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ThemeChoice(container, settings.theme, tv.netsky.core.model.ThemeStyle.CINEMA, "Cinema", "Black and white", Color(0xFF141414), Color.White)
                ThemeChoice(container, settings.theme, tv.netsky.core.model.ThemeStyle.HARBOUR, "Harbour", "Blue and cyan", Color(0xFF07111C), Color(0xFF5CE1FF))
                ThemeChoice(container, settings.theme, tv.netsky.core.model.ThemeStyle.EMBER, "Ember", "Warm amber", Color(0xFF16110E), Color(0xFFE8A54B))
            }
        }
        item {
            Text("Home rows", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            Text("Move a row up or down. That includes Movies, Shows, and the seasonal rows.", color = Dim, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            val savedRows = container.shelves.home()?.rows.orEmpty()
            val ordered = OnDemandCatalog.arrange(savedRows, settings.onDemand.homeOrder)
            if (ordered.isEmpty()) {
                Text("Open Home once and the rows show up here.", color = Dim, fontSize = 14.sp)
            } else {
                ordered.forEachIndexed { index, row ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                        Text(row.title, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        if (index > 0) {
                            Pill("Up") {
                                scope.launch { moveHomeRow(container, ordered.map { it.id }, index, -1) }
                            }
                        }
                        if (index < ordered.lastIndex) {
                            Spacer(Modifier.width(8.dp))
                            Pill("Down") {
                                scope.launch { moveHomeRow(container, ordered.map { it.id }, index, 1) }
                            }
                        }
                    }
                }
            }
        }
        item {
            var surfNote by remember { mutableStateOf<String?>(null) }
            Pill("Reset Surf") {
                scope.launch {
                    container.shelves.forgetRetro()
                    container.playback.surfChannels = emptyList()
                    container.settings.update { current ->
                        current.copy(retro = current.retro.copy(surfEpochMs = System.currentTimeMillis()))
                    }
                    surfNote = "Cleared. Open Surf and it loads every show, then shuffles them."
                }
            }
            Text(
                surfNote ?: "Clears the saved channels, loads every show again, and shuffles the guide.",
                color = Dim,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item {
            Pill(if (settings.live.sort == ChannelSort.NUMBER) "guide sorted by number" else "guide sorted by name") {
                scope.launch {
                    container.settings.update { current ->
                        val next = if (current.live.sort == ChannelSort.NUMBER) ChannelSort.NAME else ChannelSort.NUMBER
                        current.copy(live = current.live.copy(sort = next))
                    }
                }
            }
        }
        item { Field("download folder, leave blank for app storage", folder) { folder = it } }
        item {
            Pill("browse for a folder") { browseFolder.launch(null) }
        }
        item {
            Pill("use this download folder") {
                val problem = container.offline.tryDirectory(folder)
                folderNote = problem ?: "Saving into ${container.offline.folder()}"
                if (problem == null) {
                    scope.launch {
                        container.settings.update { current ->
                            current.copy(playback = current.playback.copy(downloadDirectory = folder.trim()))
                        }
                    }
                }
            }
            folderNote?.let { Text(it, color = if (it.startsWith("Saving")) Good else Coral) }
        }
        item {
            Pill("sign in to the servers again") { navigator.push(Route.Setup) }
        }
        item {
            Pill("max stream ${settings.playback.maxBitrateMbps} Mbps") {
                scope.launch {
                    container.settings.update { current ->
                        val steps = listOf(40, 80, 120)
                        val index = steps.indexOf(current.playback.maxBitrateMbps).let { if (it < 0) 2 else it }
                        current.copy(playback = current.playback.copy(maxBitrateMbps = steps[(index + 1) % steps.size]))
                    }
                }
            }
        }
        item {
            Pill(if (settings.playback.preferDirectPlay) "direct play when the file allows" else "ask Jellyfin for a compatible stream") {
                scope.launch {
                    container.settings.update { current ->
                        current.copy(playback = current.playback.copy(preferDirectPlay = !current.playback.preferDirectPlay))
                    }
                }
            }
        }
        item {
            Pill("forget the saved servers") {
                container.session.update { it.copy(jellyfin = null, tvheadend = null, preview = false, offline = false) }
                navigator.replace(Route.Arrival)
            }
        }
        item {
            Pill("scan the network again") { navigator.replace(Route.Setup) }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(container: AppContainer, navigator: Navigator) {
    val spec = container.playback.current.collectAsStateWithLifecycle().value
    if (spec == null) {
        LaunchedEffect(Unit) { navigator.back() }
        return
    }
    DisposableEffect(Unit) {
        navigator.subBackHandler = null
        onDispose {
            navigator.subBackHandler = null
            container.catalog.onTrigger(tv.netsky.app.data.CatalogHub.Trigger.PLAYBACK_FINISHED)
        }
    }
    val context = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        val window = (view.context as? android.app.Activity)?.window
        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            view.keepScreenOn = false
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    val scope = rememberCoroutineScope()
    val surfLinear = !tv.netsky.core.catalog.SurfPlayback.allowsUserSeek(spec.kind)
    var playIntent by remember(spec.url) { mutableStateOf(true) }
    var preferSoftwareVideo by remember(spec.url) { mutableStateOf(false) }
    var recoveryState by remember(spec.url) { mutableStateOf(tv.netsky.core.playback.PlaybackRecovery.State()) }
    var ioRecoveryState by remember(spec.url) { mutableStateOf(PlaybackIoRecovery.State()) }
    var lastKnownGoodPositionMs by remember(spec.url) { mutableLongStateOf(0L) }
    var seekOnGeneration by remember(spec.url) { mutableLongStateOf(-1L) }
    var playerGeneration by remember(spec.url) { mutableIntStateOf(0) }
    var streamUrl by remember(spec.url) { mutableStateOf(spec.url) }
    var activeAudioIndex by remember(spec.url) { mutableStateOf(spec.audioStreamIndex) }
    var audioFallbackQueue by remember(spec.url) { mutableStateOf(spec.alternateAudioStreamIndices) }
    var skipSidecarSubtitles by remember(spec.url) { mutableStateOf(false) }
    val live = spec.kind == tv.netsky.core.model.PlayKind.LIVE
    val reportToBackend = tv.netsky.core.catalog.SurfPlayback.reportsPlaybackToBackend(spec.kind, spec.surfChannel)
    fun rebuildStreamWithoutOffset() {
        streamUrl = JellyfinUrls.withoutStartTimeTicks(streamUrl)
        if (spec.itemId != null && spec.directPlay) {
            val root = streamUrl.substringBefore("/Videos/")
            JellyfinPlayback.directStreamUrl(
                baseUrl = root,
                itemId = spec.itemId,
                mediaSourceId = spec.mediaSourceId,
                container = spec.container,
                startMs = 0L,
                audioStreamIndex = activeAudioIndex,
            )?.let { streamUrl = it }
        }
    }
    val player = remember(streamUrl, spec.localFile, preferSoftwareVideo, playerGeneration) {
        NetSkyHttpDataSource.factory(container.http, spec.headers).let { dataSource ->
            tv.netsky.app.playback.NetSkyExo.buildPlayer(
                context = context,
                dataSourceFactory = dataSource,
                live = live,
                preferSoftwareVideoDecoder = preferSoftwareVideo,
            )
        }
    }
    DisposableEffect(player) {
        val durationHint = spec.runtimeMs
        val resumeAt = PlaybackStartPosition.clampForStart(
            when {
                seekOnGeneration >= 0 -> seekOnGeneration.also { seekOnGeneration = -1L }
                spec.directPlay -> PlaybackStartPosition.directPlayResumeSeekMs(spec.startMs, durationHint)
                else -> spec.startMs
            },
            durationHint,
        )
        val subtitles = if (skipSidecarSubtitles) {
            emptyList()
        } else {
            spec.subtitles.map { track ->
                ExoItem.SubtitleConfiguration.Builder(android.net.Uri.parse(track.url))
                    .setMimeType(MimeTypes.TEXT_VTT)
                    .setLanguage(track.language)
                    .setLabel(track.label)
                    .build()
            }
        }
        val item = if (spec.localFile != null) {
            val path = spec.localFile
            val uri = if (path.startsWith("content:")) android.net.Uri.parse(path) else android.net.Uri.fromFile(java.io.File(path))
            ExoItem.fromUri(uri)
        } else {
            ExoItem.Builder().setUri(streamUrl).setSubtitleConfigurations(subtitles).build()
        }
        player.setMediaItem(item)
        if (resumeAt > 0) player.seekTo(resumeAt)
        player.prepare()
        player.playWhenReady = playIntent
        onDispose {
            val position = runCatching { player.currentPosition }.getOrDefault(spec.startMs)
            player.release()
            if (reportToBackend) {
                scope.launch { container.backend.reportPlayback(spec, PlaybackReportKind.STOP, position) }
            }
        }
    }
    LaunchedEffect(player, spec.itemId, reportToBackend) {
        if (!reportToBackend || spec.itemId == null || spec.localFile != null) return@LaunchedEffect
        container.backend.reportPlayback(spec, PlaybackReportKind.START, spec.startMs)
        while (isActive) {
            delay(10_000)
            val paused = !player.playWhenReady
            container.backend.reportPlayback(spec, PlaybackReportKind.PROGRESS, player.currentPosition, paused = paused)
        }
    }
    var manualSubtitle by remember(spec.url) { mutableStateOf<SubtitleSelection.ManualChoice?>(null) }
    var loadedSubtitles by remember(spec.url) { mutableStateOf<List<LoadedSubtitle>>(emptyList()) }
    var subsReady by remember(spec.url) { mutableStateOf(false) }
    val tunedAtMs = remember(spec.url) { System.currentTimeMillis() }
    var audioOpen by remember(spec.url) { mutableStateOf(false) }
    var subsOpen by remember(spec.url) { mutableStateOf(false) }
    var speedOpen by remember(spec.url) { mutableStateOf(false) }
    var chaptersOpen by remember(spec.url) { mutableStateOf(false) }
    var infoOpen by remember(spec.url) { mutableStateOf(false) }
    var statsOpen by remember(spec.url) { mutableStateOf(false) }
    var castOpen by remember(spec.url) { mutableStateOf(false) }
    var castPeople by remember(spec.itemId) { mutableStateOf<List<tv.netsky.core.model.Credit>>(emptyList()) }
    var castPerson by remember { mutableStateOf<tv.netsky.core.model.PersonProfile?>(null) }
    var guideOpen by remember(spec.url) { mutableStateOf(false) }
    var infoAiringId by remember(spec.url) { mutableStateOf<String?>(null) }
    var speed by remember(spec.url) { mutableStateOf(1f) }
    var chrome by remember(spec.url) { mutableStateOf(false) }
    var chromeTick by remember(spec.url) { mutableStateOf(0) }
    var playbackError by remember(spec.url) { mutableStateOf<String?>(null) }
    var videoDecoder by remember(spec.url) { mutableStateOf<String?>(null) }
    var audioDecoder by remember(spec.url) { mutableStateOf<String?>(null) }
    val pauseFocus = remember { FocusRequester() }
    val nextUpFocus = remember { FocusRequester() }
    var nextCountdown by remember(spec.url) { mutableIntStateOf(NextUpPrompt.COUNTDOWN_SECONDS) }
    var whoosh by remember { mutableStateOf<String?>(null) }
    var showEndSeasonWarning by remember(spec.url) { mutableStateOf(spec.endSeasonWarning != null) }
    LaunchedEffect(spec.url, spec.endSeasonWarning) {
        val level = spec.endSeasonWarning ?: return@LaunchedEffect
        showEndSeasonWarning = true
        kotlinx.coroutines.delay(EndSeasonWarning.DISPLAY_MS)
        showEndSeasonWarning = false
    }
    var nextHold by remember(spec.url) { mutableStateOf(false) }
    var ended by remember(spec.url) { mutableStateOf(false) }
    var segments by remember(spec.itemId) { mutableStateOf<List<tv.netsky.core.jellyfin.SegmentMark>>(emptyList()) }
    var position by remember { mutableStateOf(0L) }
    LaunchedEffect(spec.itemId) { segments = container.backend.segments(spec.itemId) }
    LaunchedEffect(player, manualSubtitle, loadedSubtitles, subsReady, spec.subtitles) {
        if (manualSubtitle == null) {
            val off = player.trackSelectionParameters.buildUpon()
                .also { tv.netsky.app.playback.NetSkyExo.subtitleOffDefaults(it) }
            player.trackSelectionParameters = off.build()
        } else {
            player.applyManualSubtitleChoice(manualSubtitle!!, loadedSubtitles, spec.subtitles)
        }
    }
    LaunchedEffect(player) {
        while (isActive) {
            val at = runCatching { player.currentPosition }.getOrDefault(0L)
            position = at
            if (player.playbackState == Player.STATE_READY && at > 0) {
                lastKnownGoodPositionMs = maxOf(lastKnownGoodPositionMs, at)
            }
            delay(500)
        }
    }
    val skip = segments.firstOrNull { position in it.startMs until it.endMs }
    val pickerOpen = audioOpen || subsOpen || speedOpen || chaptersOpen || infoOpen || guideOpen || statsOpen
    val picking = pickerOpen || castOpen
    LaunchedEffect(spec.itemId, castOpen) {
        if (!castOpen || spec.itemId.isNullOrBlank()) return@LaunchedEffect
        val item = runCatching { container.backend.fetchItem(spec.itemId!!) }.getOrNull() ?: return@LaunchedEffect
        castPeople = runCatching { container.backend.itemCredits(item) }.getOrDefault(item.people)
    }
    val credits = skip?.type?.contains("credit", ignoreCase = true) == true || skip?.type?.contains("outro", ignoreCase = true) == true
    val showNext = spec.upNext != null && spec.surfChannel == null && !nextHold && ended
    fun closePickers() {
        audioOpen = false
        subsOpen = false
        speedOpen = false
        chaptersOpen = false
        infoOpen = false
        statsOpen = false
        castOpen = false
        castPerson = null
        guideOpen = false
    }
    fun poke() {
        chrome = true
        chromeTick += 1
    }
    LaunchedEffect(chromeTick, pickerOpen) {
        if (!chrome || pickerOpen) return@LaunchedEffect
        delay(4_000)
        chrome = false
    }
    LaunchedEffect(showNext) {
        if (showNext) {
            chrome = false
            closePickers()
        }
    }
    LaunchedEffect(showNext, nextHold, spec.url) {
        if (!showNext || nextHold) return@LaunchedEffect
        nextCountdown = NextUpPrompt.COUNTDOWN_SECONDS
        delay(50)
        runCatching { nextUpFocus.requestFocus() }
        while (isActive && nextCountdown > 0 && showNext && !nextHold) {
            delay(1_000)
            nextCountdown -= 1
        }
        if (!isActive || nextHold || !showNext) return@LaunchedEffect
        val next = spec.upNext ?: return@LaunchedEffect
        val at = next.resumePositionMs ?: 0L
        try {
            container.playback.play(container.backend.openItem(next, if (at > 15_000) at else 0L))
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
        }
    }
    LaunchedEffect(ended, spec.url) {
        val number = spec.surfChannel ?: return@LaunchedEffect
        val started = spec.surfSlotStartMs ?: return@LaunchedEffect
        if (!ended) return@LaunchedEffect
        val channel = container.playback.surfChannels.firstOrNull { it.number == number }
            ?: container.shelves.retro().firstOrNull { it.number == number }
            ?: return@LaunchedEffect
        val origin = container.settings.settings.value.retro.surfEpochMs
        val next = SurfSchedule.following(channel.items, number, started, origin) ?: return@LaunchedEffect
        try {
            val follow = container.backend.openItem(next.item, 0L).copy(
                kind = tv.netsky.core.model.PlayKind.RETRO,
                subtitle = channel.name,
                upNext = null,
                surfChannel = number,
                surfSlotStartMs = next.startEpochMs,
            )
            container.playback.play(follow)
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                ended = state == Player.STATE_ENDED
                if (state == Player.STATE_READY) {
                    subsReady = true
                    loadedSubtitles = loadedSubtitles(player)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                loadedSubtitles = loadedSubtitles(player)
                if (tracks.groups.isNotEmpty()) subsReady = true
            }

            override fun onPlayerError(error: PlaybackException) {
                val failureAt = runCatching { player.currentPosition }.getOrDefault(spec.startMs)
                val durationHint = runCatching { player.duration }.getOrDefault(C.TIME_UNSET)
                    .takeIf { it > 0 && it != C.TIME_UNSET }
                    ?: spec.runtimeMs
                val httpStatus = error.httpStatusCode()
                if (PlaybackIoRecovery.shouldAttemptRecovery(playIntent, error.errorCode, httpStatus)) {
                    val (nextIo, ioDecision) = PlaybackIoRecovery.planRecovery(
                        state = ioRecoveryState,
                        lastKnownGoodMs = lastKnownGoodPositionMs,
                        failurePositionMs = failureAt,
                        durationMs = durationHint,
                    )
                    ioRecoveryState = nextIo
                    when (ioDecision) {
                        is PlaybackIoRecovery.Decision.Retry -> {
                            rebuildStreamWithoutOffset()
                            seekOnGeneration = ioDecision.resumePositionMs
                            playerGeneration += 1
                            return
                        }
                        PlaybackIoRecovery.Decision.GiveUp -> {
                            playbackError = error.userMessage()
                            player.pause()
                            playIntent = false
                            return
                        }
                    }
                }
                if (!tv.netsky.core.playback.PlaybackRecovery.shouldRecoverFromError(playIntent, error.errorCode)) {
                    if (error.errorCode == tv.netsky.core.playback.PlaybackRecovery.ERROR_AUDIO_TRACK_INIT_FAILED) {
                        val ordered = listOfNotNull(activeAudioIndex) + audioFallbackQueue
                        val nextAudio = DirectPlayAudio.nextFallback(ordered, activeAudioIndex)
                        if (nextAudio != null && spec.itemId != null) {
                            val root = streamUrl.substringBefore("/Videos/")
                            activeAudioIndex = nextAudio
                            audioFallbackQueue = ordered.filter { it != nextAudio }
                            streamUrl = JellyfinPlayback.directStreamUrl(
                                baseUrl = root,
                                itemId = spec.itemId,
                                mediaSourceId = spec.mediaSourceId,
                                container = spec.container,
                                startMs = 0L,
                                audioStreamIndex = nextAudio,
                            ) ?: streamUrl
                            seekOnGeneration = PlaybackStartPosition.clampForStart(failureAt, durationHint)
                            playerGeneration += 1
                            return
                        }
                    }
                    if (!skipSidecarSubtitles && spec.subtitles.isNotEmpty() &&
                        tv.netsky.core.playback.PlaybackRecovery.isRecoverableCodecError(error.errorCode)
                    ) {
                        rebuildStreamWithoutOffset()
                        skipSidecarSubtitles = true
                        seekOnGeneration = PlaybackStartPosition.clampForStart(failureAt, durationHint)
                        playerGeneration += 1
                        return
                    }
                    if (tv.netsky.core.playback.PlaybackRecovery.isRecoverableCodecError(error.errorCode) && !playIntent) {
                        return
                    }
                    playbackError = error.userMessage()
                    player.pause()
                    playIntent = false
                    return
                }
                val hwVideo = videoDecoder != null &&
                    !tv.netsky.core.playback.PlaybackRecovery.looksLikeSoftwareDecoder(videoDecoder!!)
                val (nextRecovery, decision) = tv.netsky.core.playback.PlaybackRecovery.planRecovery(
                    state = recoveryState,
                    nowMs = System.currentTimeMillis(),
                    failurePositionMs = failureAt,
                    videoDecoderName = videoDecoder,
                    hardwareDecoderFailed = hwVideo,
                )
                recoveryState = nextRecovery
                when (decision) {
                    tv.netsky.core.playback.PlaybackRecovery.Decision.GiveUp -> {
                        playbackError = error.userMessage()
                        player.pause()
                        playIntent = false
                    }
                    is tv.netsky.core.playback.PlaybackRecovery.Decision.Retry -> {
                        if (decision.preferSoftwareVideoDecoder) preferSoftwareVideo = true
                        rebuildStreamWithoutOffset()
                        seekOnGeneration = PlaybackStartPosition.clampForStart(decision.resumePositionMs, durationHint)
                        playerGeneration += 1
                    }
                }
            }
        }
        val analytics = object : androidx.media3.exoplayer.analytics.AnalyticsListener {
            override fun onVideoDecoderInitialized(
                eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                videoDecoder = decoderName
            }

            override fun onAudioDecoderInitialized(
                eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                audioDecoder = decoderName
            }
        }
        player.addListener(listener)
        player.addAnalyticsListener(analytics)
        onDispose {
            player.removeListener(listener)
            player.removeAnalyticsListener(analytics)
        }
    }
    fun retryPlaybackFromError() {
        playbackError = null
        ioRecoveryState = PlaybackIoRecovery.State()
        recoveryState = tv.netsky.core.playback.PlaybackRecovery.State()
        rebuildStreamWithoutOffset()
        seekOnGeneration = PlaybackStartPosition.clampForStart(
            lastKnownGoodPositionMs.takeIf { it > 0 } ?: spec.startMs,
            spec.runtimeMs,
        )
        playIntent = true
        playerGeneration += 1
    }
    BackHandler(enabled = true) {
        when {
            playbackError != null -> navigator.back()
            castPerson != null -> castPerson = null
            picking -> closePickers()
            showNext -> nextHold = true
            chrome -> chrome = false
            else -> navigator.back()
        }
    }
    fun seekBy(deltaMs: Long) {
        if (surfLinear) return
        val at = runCatching { player.currentPosition }.getOrDefault(0L)
        val duration = runCatching { player.duration }.getOrDefault(0L).takeIf { it > 0 && it != C.TIME_UNSET }
        val target = if (duration != null) (at + deltaMs).coerceIn(0L, duration) else (at + deltaMs).coerceAtLeast(0L)
        player.seekTo(target)
        val seconds = kotlin.math.abs(deltaMs / 1000)
        whoosh = if (deltaMs < 0) "◀  ${seconds}s" else "▶  ${seconds}s"
    }
    fun seekToFraction(fraction: Float) {
        if (surfLinear) return
        val start = spec.liveStartSec
        val end = spec.liveEndSec
        if (spec.kind == tv.netsky.core.model.PlayKind.LIVE && start != null && end != null && end > start) {
            val nowSec = System.currentTimeMillis() / 1000
            val target = (start + ((end - start) * fraction.toDouble()).toLong()).coerceAtMost(nowSec)
            val offsetMs = target * 1000 - tunedAtMs
            if (offsetMs < 0) {
                player.seekTo(0)
                whoosh = "Start of the live buffer"
            } else {
                player.seekTo(offsetMs)
                whoosh = guideTime.format(java.util.Date(target * 1000))
            }
            return
        }
        val duration = runCatching { player.duration }.getOrDefault(0L).takeIf { it > 0 && it != C.TIME_UNSET }
            ?: spec.runtimeMs?.takeIf { it > 0 }
            ?: return
        player.seekTo((duration * fraction).toLong().coerceIn(0L, duration))
    }
    LaunchedEffect(whoosh) {
        if (whoosh != null) {
            delay(900)
            whoosh = null
        }
    }
    LaunchedEffect(spec.url) { poke() }
    LaunchedEffect(chrome, showNext) {
        if (chrome && playbackError == null && !showNext) {
            delay(60)
            runCatching { pauseFocus.requestFocus() }
        }
    }
    val showNextActive = rememberUpdatedState(showNext)
    val keys = rememberUpdatedState { event: android.view.KeyEvent ->
        if (event.action != android.view.KeyEvent.ACTION_DOWN || playbackError != null) return@rememberUpdatedState false
        if (showNextActive.value) return@rememberUpdatedState false
        val showing = chrome || picking
        when (event.keyCode) {
            android.view.KeyEvent.KEYCODE_INFO -> {
                closePickers()
                infoOpen = true
                poke()
                true
            }
            android.view.KeyEvent.KEYCODE_DPAD_UP,
            android.view.KeyEvent.KEYCODE_DPAD_DOWN,
            android.view.KeyEvent.KEYCODE_MENU,
            -> {
                if (!showing) {
                    poke()
                    true
                } else {
                    false
                }
            }
            android.view.KeyEvent.KEYCODE_DPAD_LEFT,
            android.view.KeyEvent.KEYCODE_MEDIA_REWIND,
            -> if (showing || surfLinear) false else {
                seekBy(-10_000)
                true
            }
            android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
            android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
            -> if (showing || surfLinear) false else {
                seekBy(30_000)
                true
            }
            android.view.KeyEvent.KEYCODE_DPAD_CENTER,
            android.view.KeyEvent.KEYCODE_ENTER,
            android.view.KeyEvent.KEYCODE_NUMPAD_ENTER,
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY,
            android.view.KeyEvent.KEYCODE_MEDIA_PAUSE,
            -> {
                if (castOpen || showing || event.repeatCount > 0) false else {
                    if (player.isPlaying) {
                        player.pause()
                        playIntent = false
                    } else {
                        player.play()
                        playIntent = true
                    }
                    poke()
                    true
                }
            }
            else -> false
        }
    }
    DisposableEffect(Unit) {
        container.playerKeys.onKey = { keys.value(it) }
        onDispose { container.playerKeys.onKey = null }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { chrome = !chrome } }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Menu, Key.DirectionUp, Key.DirectionDown -> {
                        if (castOpen || chrome || picking) false else {
                            poke()
                            true
                        }
                    }
                    Key.DirectionLeft -> {
                        if (chrome || picking || surfLinear) false else {
                            seekBy(-10_000)
                            true
                        }
                    }
                    Key.DirectionRight -> {
                        if (chrome || picking || surfLinear) false else {
                            seekBy(30_000)
                            true
                        }
                    }
                    Key.DirectionCenter, Key.Enter -> {
                        if (showNext || chrome || picking) {
                            false
                        } else {
                            if (player.isPlaying) {
                                player.pause()
                                playIntent = false
                            } else {
                                player.play()
                                playIntent = true
                            }
                            true
                        }
                    }
                    else -> false
                }
            },
    ) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = false
                    subtitleView?.visibility = android.view.View.VISIBLE
                    isFocusable = false
                    isFocusableInTouchMode = false
                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    setOnKeyListener { _, _, _ -> false }
                    resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { view -> view.player = player },
            modifier = Modifier.fillMaxSize(),
        )
        val duration = runCatching { player.duration }.getOrDefault(0L).takeIf { it > 0 && it != C.TIME_UNSET } ?: (spec.runtimeMs ?: 0L)
        val liveStart = spec.liveStartSec
        val liveEnd = spec.liveEndSec
        val liveBar = spec.kind == tv.netsky.core.model.PlayKind.LIVE && liveStart != null && liveEnd != null && liveEnd > liveStart
        var scrub by remember(spec.url) { mutableStateOf<Float?>(null) }
        val playhead = if (liveBar && liveStart != null && liveEnd != null) {
            val at = tunedAtMs / 1000 + position / 1000
            ((at - liveStart).toFloat() / (liveEnd - liveStart).toFloat()).coerceIn(0f, 1f)
        } else if (duration > 0) {
            (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val fraction = scrub ?: playhead
        if (whoosh != null && !chrome) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(Color.White))
            }
        }
        if (!surfLinear && skip != null && !credits && !chrome) {
            ActionButton("Skip ${skip.type.lowercase()}", modifier = Modifier.align(Alignment.BottomEnd).padding(28.dp)) {
                player.seekTo(skip.endMs)
            }
        }
        val coming = spec.upNext
        if (showNext && coming != null) {
            val playLabel = if (nextCountdown > 0) "Play now (${nextCountdown}s)" else "Play now"
            Column(
                Modifier.align(Alignment.BottomEnd).padding(28.dp).background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(12.dp)).padding(16.dp),
            ) {
                Text("Up next", color = Dim, fontSize = 12.sp)
                Text(coming.title, color = Mist, fontWeight = FontWeight.Bold, maxLines = 1)
                if (nextCountdown > 0) {
                    Text("Starting in ${nextCountdown}s", color = Dim, fontSize = 12.sp)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton(
                        playLabel,
                        primary = true,
                        modifier = Modifier.focusRequester(nextUpFocus),
                    ) {
                        nextHold = true
                        val at = coming.resumePositionMs ?: 0L
                        scope.launch {
                            runCatching { container.playback.play(container.backend.openItem(coming, if (at > 15_000) at else 0L)) }
                        }
                    }
                    ActionButton("Cancel") { nextHold = true }
                }
            }
        }
        if (chrome) {
            val remain = (duration - position).coerceAtLeast(0L)
            val endsAt = java.text.SimpleDateFormat("HH:mm", java.util.Locale.UK).format(java.util.Date(System.currentTimeMillis() + remain))
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))),
                ).padding(start = 28.dp, end = 28.dp, bottom = 18.dp, top = 48.dp),
            ) {
                Text(spec.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 28.sp, maxLines = 1)
                spec.subtitle?.let { Text(it, color = Color.White.copy(alpha = 0.9f), fontSize = 16.sp, maxLines = 1) }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (liveBar && liveStart != null) guideTime.format(java.util.Date(liveStart * 1000)) else spokenTime(position),
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.width(if (liveBar) 52.dp else 72.dp),
                    )
                    val seekBarModifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .then(if (surfLinear) Modifier else Modifier.focusable())
                    BoxWithConstraints(
                        if (surfLinear) {
                            seekBarModifier
                        } else {
                            seekBarModifier
                                .onPreviewKeyEvent { event ->
                                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (event.key) {
                                        Key.DirectionLeft -> {
                                            seekBy(-30_000)
                                            poke()
                                            true
                                        }
                                        Key.DirectionRight -> {
                                            seekBy(30_000)
                                            poke()
                                            true
                                        }
                                        else -> false
                                    }
                                }
                                .pointerInput(spec.url, liveStart, liveEnd, duration) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            scrub = (start.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            poke()
                                        },
                                        onDragEnd = {
                                            scrub?.let { seekToFraction(it) }
                                            scrub = null
                                            poke()
                                        },
                                        onDragCancel = { scrub = null },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            scrub = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        },
                                    )
                                }
                                .pointerInput(spec.url, liveStart, liveEnd, duration) {
                                    detectTapGestures { tap ->
                                        val picked = (tap.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        seekToFraction(picked)
                                        poke()
                                    }
                                }
                        },
                    ) {
                        Box(Modifier.align(Alignment.CenterStart).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.35f)))
                        Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(fraction).height(4.dp).background(Color(0xFFE4D4FF)))
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = (maxWidth * fraction - 7.dp).coerceAtLeast(0.dp))
                                .size(14.dp)
                                .background(Color.White, CircleShape),
                        )
                    }
                    Column(Modifier.padding(start = 12.dp), horizontalAlignment = Alignment.End) {
                        if (liveBar && liveStart != null && liveEnd != null) {
                            Text(guideSpan(liveStart, liveEnd), color = Color.White, fontSize = 13.sp, maxLines = 1)
                        } else {
                            Text("Ends at $endsAt", color = Color.White, fontSize = 13.sp)
                            Text("-${spokenTime(remain)}", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (infoOpen) {
                    ProgrammeInfo(container, spec, infoAiringId) { infoAiringId = it }
                }
                if (guideOpen && spec.kind == tv.netsky.core.model.PlayKind.LIVE) {
                    MiniGuide(container, spec.channelId) { lane, airing ->
                        container.playback.guideChannelId = lane.channel.id
                        container.playback.play(
                            container.backend.livePlay(
                                lane.channel.id,
                                lane.channel.name,
                                airing?.title,
                                airing?.startEpochSec,
                                airing?.endEpochSec,
                            ),
                        )
                        guideOpen = false
                        poke()
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    PlayerDisc(Icons.Filled.Info, "Info") {
                        val open = !infoOpen
                        closePickers()
                        infoOpen = open
                        poke()
                    }
                    FocusCard(
                        onClick = {
                            val open = !statsOpen
                            closePickers()
                            statsOpen = open
                            poke()
                        },
                        modifier = Modifier.padding(horizontal = 5.dp).height(46.dp),
                        shape = RoundedCornerShape(23.dp),
                    ) {
                        Text("Stats", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp).align(Alignment.Center))
                    }
                    if (!spec.itemId.isNullOrBlank()) {
                        PlayerDisc(Icons.Filled.People, "Cast") {
                            val open = !castOpen
                            closePickers()
                            castOpen = open
                            castPerson = null
                            poke()
                        }
                    }
                    if (spec.kind == tv.netsky.core.model.PlayKind.LIVE) {
                        PlayerDisc(Icons.Filled.CalendarMonth, "Guide") {
                            val open = !guideOpen
                            closePickers()
                            guideOpen = open
                            poke()
                        }
                    }
                    PlayerDisc(Icons.Filled.Settings, "Options") {
                        val open = !speedOpen
                        closePickers(); speedOpen = open; poke()
                    }
                    Spacer(Modifier.weight(1f))
                    if (!surfLinear && spec.chapters.isNotEmpty()) {
                        PlayerDisc(Icons.Filled.SkipPrevious, "Previous chapter") {
                            val previous = spec.chapters.lastOrNull { it.startMs + 2_000 < position }
                            player.seekTo(previous?.startMs ?: 0L)
                            poke()
                        }
                    }
                    if (!surfLinear) {
                        PlayerDisc(Icons.Filled.FastRewind, "Back 10 seconds") { seekBy(-10_000); poke() }
                    }
                    PlayerDisc(
                        if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        "Pause",
                        large = true,
                        modifier = Modifier.focusRequester(pauseFocus),
                    ) {
                        if (player.isPlaying) {
                            player.pause()
                            playIntent = false
                        } else {
                            player.play()
                            playIntent = true
                        }
                        poke()
                    }
                    if (!surfLinear) {
                        PlayerDisc(Icons.Filled.FastForward, "Forward 30 seconds") { seekBy(30_000); poke() }
                    }
                    if (!surfLinear && spec.chapters.isNotEmpty()) {
                        PlayerDisc(Icons.Filled.SkipNext, "Next chapter") {
                            val next = spec.chapters.firstOrNull { it.startMs > position + 2_000 }
                            if (next != null) player.seekTo(next.startMs)
                            poke()
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    PlayerDisc(Icons.Filled.ClosedCaption, "Subtitles") {
                        val open = !subsOpen
                        closePickers(); subsOpen = open; poke()
                    }
                    PlayerDisc(Icons.AutoMirrored.Filled.VolumeUp, "Audio") {
                        val open = !audioOpen
                        closePickers(); audioOpen = open; poke()
                    }
                }
                if (audioOpen) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        spec.audio.forEach { track ->
                            ActionButton(track.label) {
                                player.trackSelectionParameters = player.trackSelectionParameters
                                    .buildUpon()
                                    .setPreferredAudioLanguage(track.language)
                                    .build()
                                poke()
                            }
                        }
                    }
                }
                if (subsOpen) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionButton(if (manualSubtitle == null) "● Off" else "Off") {
                            manualSubtitle = null
                            poke()
                        }
                        if (!subsReady && loadedSubtitles.isEmpty() && spec.subtitles.isEmpty()) {
                            Text("Loading subtitles", color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(8.dp))
                        }
                        if (loadedSubtitles.isNotEmpty()) {
                            loadedSubtitles.forEach { track ->
                                ActionButton(
                                    if (manualSubtitle?.label == track.label) "● ${track.label}" else track.label,
                                ) {
                                    manualSubtitle = SubtitleSelection.ManualChoice(
                                        label = track.label,
                                        embeddedTrackIndex = track.index,
                                    )
                                    poke()
                                }
                            }
                        } else {
                            spec.subtitles.forEach { track ->
                                ActionButton(
                                    if (manualSubtitle?.label == track.label) "● ${track.label}" else track.label,
                                ) {
                                    manualSubtitle = SubtitleSelection.ManualChoice(
                                        label = track.label,
                                        sidecarLanguage = track.language,
                                    )
                                    poke()
                                }
                            }
                        }
                        if (subsReady && loadedSubtitles.isEmpty() && spec.subtitles.isEmpty()) {
                            Text("No subtitles in this file", color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
                if (speedOpen && !surfLinear) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1f, 1.25f, 1.5f, 2f).forEach { rate ->
                            ActionButton(if (rate == 1f) "1×" else "${rate}×", primary = speed == rate) {
                                speed = rate
                                player.setPlaybackSpeed(rate)
                                poke()
                            }
                        }
                    }
                }
                if (speedOpen && surfLinear) {
                    Spacer(Modifier.height(8.dp))
                    Text("Surf plays at live speed — no skipping.", color = Color.White, fontSize = 14.sp)
                }
                if (chaptersOpen && !surfLinear) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        spec.chapters.forEach { chapter ->
                            ActionButton(chapter.name) {
                                player.seekTo(chapter.startMs)
                                chaptersOpen = false
                                poke()
                            }
                        }
                    }
                }
            }
        }
        if (statsOpen) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(start = 24.dp, end = 24.dp, top = 18.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(0.72f)
                    .background(Color.Black.copy(alpha = 0.9f), RoundedCornerShape(12.dp)),
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Text("Stats for nerds", color = Gold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    streamFacts(spec, player, videoDecoder, audioDecoder).forEach { line ->
                        Text(line, color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        if (castOpen) {
            PlayerCastPanel(
                container = container,
                people = castPeople,
                personDetail = castPerson,
                onPerson = { credit ->
                    scope.launch {
                        castPerson = runCatching {
                            container.backend.fetchPersonProfile(credit.id, credit.name, credit.tmdbPersonId)
                        }.getOrNull() ?: tv.netsky.core.model.PersonProfile(
                            credit.id.ifBlank { "tmdb:${credit.tmdbPersonId}" },
                            credit.name,
                            imageUrl = credit.imageUrl,
                            tmdbPersonId = credit.tmdbPersonId,
                        )
                    }
                },
                onClosePerson = { castPerson = null },
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(340.dp).background(Color.Black.copy(alpha = 0.88f)),
            )
        }
        if (whoosh != null) {
            Text(
                whoosh.orEmpty(),
                color = Mist,
                fontSize = 42.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.45f)).padding(24.dp),
            )
        }
        if (showEndSeasonWarning && spec.endSeasonWarning != null) {
            EndSeasonWarningOverlay(
                level = spec.endSeasonWarning,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        playbackError?.let { message ->
            Column(
                Modifier.align(Alignment.Center).padding(32.dp).background(Color.Black.copy(alpha = 0.86f), RoundedCornerShape(16.dp)).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Could not play this", color = Coral, fontSize = 28.sp, fontWeight = FontWeight.Black)
                Text(message, color = Mist, fontSize = 18.sp, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionButton("Retry", primary = true) { retryPlaybackFromError() }
                    ActionButton("Back") { navigator.back() }
                }
            }
        }
    }
}

@Composable
private fun PlayerCastPanel(
    container: AppContainer,
    people: List<tv.netsky.core.model.Credit>,
    personDetail: tv.netsky.core.model.PersonProfile?,
    onPerson: (tv.netsky.core.model.Credit) -> Unit,
    onClosePerson: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val organized = tv.netsky.core.catalog.PeopleCredits.organize(people)
    val groups = listOfNotNull(
        "Directors" to organized.directors,
        "Writers" to organized.writers,
        "Producers" to organized.producers,
        "Composers" to organized.composers,
        "Cinematography" to organized.cinematographers,
        "Cast" to organized.cast,
    ).filter { it.second.isNotEmpty() }
    Column(
        modifier
            .padding(16.dp)
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Cast & Crew", color = Mist, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (personDetail != null) {
            Spacer(Modifier.height(8.dp))
            ActionButton("Back to cast") { onClosePerson() }
            Spacer(Modifier.height(8.dp))
            val face = tv.netsky.core.model.Credit(
                personDetail.id,
                personDetail.name,
                imageTag = personDetail.imageTag,
                tmdbPersonId = personDetail.tmdbPersonId,
                imageUrl = personDetail.imageUrl,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                ServerImage(container.backend.personUrls(face), personDetail.name.hashCode(), personDetail.name, Modifier.size(72.dp).clip(CircleShape))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(personDetail.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    personDetail.overview?.let { Text(it, color = Dim, fontSize = 13.sp, maxLines = 8) }
                }
            }
        } else {
            Spacer(Modifier.height(10.dp))
            groups.forEach { (label, group) ->
                Text(label, color = Dim, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp))
                group.forEach { person ->
                    FocusCard(
                        onClick = { onPerson(person) },
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Row(Modifier.fillMaxSize().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            ServerImage(container.backend.personUrls(person), person.name.hashCode(), person.name, Modifier.size(48.dp).clip(CircleShape))
                            Column(Modifier.padding(start = 10.dp)) {
                                Text(person.name, color = Mist, fontSize = 14.sp, maxLines = 1)
                                person.role?.let { Text(it, color = Dim, fontSize = 12.sp, maxLines = 1) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EndSeasonWarningOverlay(level: EndSeasonWarning.Level, modifier: Modifier = Modifier) {
    val message = EndSeasonWarning.message(level)
    val pulse = rememberInfiniteTransition(label = "endSeasonPulse").animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(700), repeatMode = RepeatMode.Reverse),
        label = "endSeasonAlpha",
    )
    val widthFrac = when (level) {
        EndSeasonWarning.Level.PENULTIMATE -> 0.62f
        EndSeasonWarning.Level.SEASON_FINALE -> 0.78f
        EndSeasonWarning.Level.SERIES_FINALE -> 0.94f
    }
    val borderWidth = when (level) {
        EndSeasonWarning.Level.PENULTIMATE -> 2.dp
        EndSeasonWarning.Level.SEASON_FINALE -> 4.dp
        EndSeasonWarning.Level.SERIES_FINALE -> 6.dp
    }
    val corner = when (level) {
        EndSeasonWarning.Level.PENULTIMATE -> 14.dp
        EndSeasonWarning.Level.SEASON_FINALE -> 16.dp
        EndSeasonWarning.Level.SERIES_FINALE -> 20.dp
    }
    val padH = when (level) {
        EndSeasonWarning.Level.PENULTIMATE -> 28.dp
        EndSeasonWarning.Level.SEASON_FINALE -> 32.dp
        EndSeasonWarning.Level.SERIES_FINALE -> 40.dp
    }
    val padV = when (level) {
        EndSeasonWarning.Level.PENULTIMATE -> 20.dp
        EndSeasonWarning.Level.SEASON_FINALE -> 24.dp
        EndSeasonWarning.Level.SERIES_FINALE -> 36.dp
    }
    val titleSize = when (level) {
        EndSeasonWarning.Level.PENULTIMATE -> 22.sp
        EndSeasonWarning.Level.SEASON_FINALE -> 28.sp
        EndSeasonWarning.Level.SERIES_FINALE -> 34.sp
    }
    val iconSize = when (level) {
        EndSeasonWarning.Level.PENULTIMATE -> 36.dp
        EndSeasonWarning.Level.SEASON_FINALE -> 48.dp
        EndSeasonWarning.Level.SERIES_FINALE -> 64.dp
    }
    val borderColor = when (level) {
        EndSeasonWarning.Level.PENULTIMATE -> Gold.copy(alpha = 0.85f)
        EndSeasonWarning.Level.SEASON_FINALE -> Ember.copy(alpha = pulse.value)
        EndSeasonWarning.Level.SERIES_FINALE -> Coral.copy(alpha = pulse.value)
    }
    val bgColor = when (level) {
        EndSeasonWarning.Level.PENULTIMATE -> Color(0xE6121212)
        EndSeasonWarning.Level.SEASON_FINALE -> Color(0xEE2A0F0A)
        EndSeasonWarning.Level.SERIES_FINALE -> Color(0xF0100505)
    }
    val textColor = when (level) {
        EndSeasonWarning.Level.PENULTIMATE -> Mist
        EndSeasonWarning.Level.SEASON_FINALE -> Color(0xFFFFE4C4)
        EndSeasonWarning.Level.SERIES_FINALE -> Color.White
    }
    Column(
        modifier
            .fillMaxWidth(widthFrac)
            .background(bgColor, RoundedCornerShape(corner))
            .border(borderWidth, borderColor, RoundedCornerShape(corner))
            .padding(horizontal = padH, vertical = padV),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (level != EndSeasonWarning.Level.PENULTIMATE) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = borderColor, modifier = Modifier.size(iconSize))
            }
            Text(
                message,
                color = textColor,
                fontSize = titleSize,
                fontWeight = FontWeight.Black,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (level != EndSeasonWarning.Level.PENULTIMATE) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = borderColor, modifier = Modifier.size(iconSize))
            }
        }
    }
}

@Composable
fun ServerImage(
    urls: List<String>,
    seed: Int,
    title: String,
    modifier: Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    crossfade: Boolean = false,
) {
    var index by remember(urls) { mutableStateOf(0) }
    if (urls.isEmpty() || index >= urls.size) {
        TitlePlate(title, seed, modifier)
    } else {
        val context = LocalContext.current
        val density = LocalDensity.current
        BoxWithConstraints(modifier) {
            val w = with(density) { maxWidth.roundToPx().coerceAtLeast(1) }
            val h = with(density) { maxHeight.roundToPx().coerceAtLeast(1) }
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(urls[index])
                    .size(w, h)
                    .crossfade(crossfade)
                    .build(),
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
                onError = { _ -> index += 1 },
            )
        }
    }
}

@Composable
fun TitlePlate(title: String, seed: Int, modifier: Modifier) {
    Box(modifier.background(plateBrush(seed)), contentAlignment = Alignment.BottomStart) {
        Text(
            title,
            color = Mist,
            fontWeight = FontWeight.Black,
            fontSize = 14.sp,
            modifier = Modifier.padding(8.dp),
            maxLines = 3,
        )
    }
}

@Composable
internal fun StatusLine(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = Dim, fontFamily = FontFamily.Monospace, fontSize = 20.sp)
    }
}

@Composable
private fun ProgrammeInfo(
    container: AppContainer,
    spec: tv.netsky.app.data.PlaybackSpec,
    selectedId: String?,
    onSelect: (String?) -> Unit,
) {
    val guide = container.playback.liveGuide
    val lane = guide?.channels?.firstOrNull { it.channel.id == spec.channelId }
    val airings = lane?.airings.orEmpty()
    val now = System.currentTimeMillis() / 1000
    val selected = airings.firstOrNull { it.id == selectedId }
        ?: airings.firstOrNull { now in it.startEpochSec until it.endEpochSec }
        ?: airings.firstOrNull { it.startEpochSec == spec.liveStartSec }
        ?: airings.firstOrNull()
    val index = if (selected == null) -1 else airings.indexOf(selected)
    Column(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).background(Color(0xCC06101C), RoundedCornerShape(12.dp)).padding(14.dp),
    ) {
        Text(lane?.channel?.name ?: spec.title, color = Sky, fontSize = 13.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
        Text(selected?.title ?: spec.subtitle ?: "No guide", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 2)
        selected?.let { Text(guideSpan(it.startEpochSec, it.endEpochSec), color = Gold, fontSize = 13.sp, fontFamily = FontFamily.Monospace) }
        selected?.subtitle?.let { Text(it, color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp, maxLines = 1) }
        val body = selected?.description?.takeIf { it.isNotBlank() }
            ?: if (spec.kind == tv.netsky.core.model.PlayKind.LIVE && selected == null) "No listing for this channel." else null
        if (!body.isNullOrBlank()) Text(body, color = Mist, fontSize = 14.sp, maxLines = 4, modifier = Modifier.padding(top = 4.dp))
        selected?.genre?.let { Text(it, color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)) }
        if (index >= 0 && airings.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                if (index > 0) ActionButton("Earlier") { onSelect(airings[index - 1].id) }
                if (index < airings.lastIndex) ActionButton("Later") { onSelect(airings[index + 1].id) }
            }
        }
    }
}

@Composable
private fun MiniGuide(
    container: AppContainer,
    currentChannelId: String?,
    onTune: (tv.netsky.core.model.GuideChannel, tv.netsky.core.model.Airing?) -> Unit,
) {
    val guide = container.playback.liveGuide
    if (guide == null) {
        Text("The guide has not loaded yet.", color = Mist, modifier = Modifier.padding(bottom = 8.dp))
        return
    }
    val bouquet = container.playback.guideBouquet
    val lanes = if (bouquet.isNullOrBlank()) guide.channels else guide.channels.filter { bouquet in it.channel.bouquets }
    val now = System.currentTimeMillis() / 1000
    val listState = rememberLazyListState()
    LaunchedEffect(currentChannelId, lanes.size) {
        val index = lanes.indexOfFirst { it.channel.id == currentChannelId }
        if (index > 0) listState.scrollToItem((index - 1).coerceAtLeast(0))
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth().height(250.dp).padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(lanes, key = { it.channel.id }) { lane ->
            val pair = lane.nowAndNext(now)
            val here = lane.channel.id == currentChannelId
            FocusCard(
                onClick = { onTune(lane, pair.now) },
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(8.dp),
            ) {
                Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        lane.channel.name,
                        color = if (here) Gold else Mist,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 2,
                        modifier = Modifier.width(150.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        val current = pair.now
                        Text(
                            if (current == null) "No guide" else "${guideTime.format(java.util.Date(current.startEpochSec * 1000))}  ${current.title}",
                            color = Mist,
                            maxLines = 1,
                            fontSize = 13.sp,
                        )
                        val following = pair.next
                        if (following != null) {
                            Text(
                                "${guideTime.format(java.util.Date(following.startEpochSec * 1000))}  ${following.title}",
                                color = Dim,
                                maxLines = 1,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerDisc(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    large: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val disc = if (large) 64.dp else 46.dp
    FocusCard(onClick = onClick, modifier = modifier.padding(horizontal = 5.dp).size(disc), shape = CircleShape) {
        Box(
            Modifier.fillMaxSize().background(if (large) Color(0xFF7C4DFF) else Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(if (large) 32.dp else 22.dp))
        }
    }
}

@OptIn(UnstableApi::class)
private fun streamFacts(
    spec: tv.netsky.app.data.PlaybackSpec,
    player: ExoPlayer,
    videoDecoder: String?,
    audioDecoder: String?,
): List<String> {
    val lines = mutableListOf<String>()
    lines += "kind ${spec.kind}"
    lines += spec.title
    spec.subtitle?.let { lines += it }
    lines += safeStreamUrl(spec.url)
    spec.channelId?.let { lines += "channel $it" }
    lines += "direct ${spec.directPlay}    start ${spec.startMs}ms"
    lines += "state ${player.playbackState}    playing ${player.isPlaying}    volume ${player.volume}"
    player.playerError?.let { lines += "error ${it.errorCodeName}: ${it.message.orEmpty()}" }
    val video = player.videoFormat
    lines += "video ${formatFact(video)}    decoder ${videoDecoder ?: "none"}"
    val size = player.videoSize
    if (size.width > 0) lines += "frame ${size.width}x${size.height}"
    lines += "audio decoder ${audioDecoder ?: "none"}"
    val selectedAudio = player.audioFormat
    lines += "audio out ${formatFact(selectedAudio)}"
    player.currentTracks.groups.forEach { group ->
        val kind = when (group.type) {
            C.TRACK_TYPE_AUDIO -> "audio"
            C.TRACK_TYPE_VIDEO -> "video"
            C.TRACK_TYPE_TEXT -> "text"
            else -> return@forEach
        }
        for (index in 0 until group.length) {
            val format = group.getTrackFormat(index)
            val marks = listOfNotNull(
                if (group.isTrackSelected(index)) "SELECTED" else null,
                if (!group.isTrackSupported(index)) "UNSUPPORTED" else "supported",
            ).joinToString(" ")
            lines += "$kind[$index] $marks ${formatFact(format)}"
        }
    }
    if (player.currentTracks.groups.none { it.type == C.TRACK_TYPE_AUDIO }) lines += "audio tracks: none"
    return lines
}

private fun formatFact(format: androidx.media3.common.Format?): String {
    if (format == null) return "none"
    val parts = mutableListOf<String>()
    format.sampleMimeType?.let { parts += it }
    format.codecs?.let { parts += it }
    format.label?.let { parts += it }
    format.language?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }?.let { parts += it }
    if (format.width > 0 && format.height > 0) parts += "${format.width}x${format.height}"
    if (format.frameRate > 0) parts += "${format.frameRate.toInt()}fps"
    if (format.channelCount > 0) parts += "${format.channelCount}ch"
    if (format.sampleRate > 0) parts += "${format.sampleRate}Hz"
    if (format.bitrate > 0) parts += "${format.bitrate / 1000}kbps"
    return parts.joinToString(" ").ifBlank { "unknown" }
}

private fun safeStreamUrl(url: String): String {
    val path = url.substringBefore('?')
    val query = url.substringAfter('?', "")
    if (query.isEmpty()) return path
    val hidden = setOf("api_key", "apikey", "token", "access_token", "password")
    val kept = query.split('&').filter { part ->
        part.substringBefore('=').lowercase() !in hidden
    }
    return if (kept.isEmpty()) path else "$path?${kept.joinToString("&")}"
}

private val guideTime = java.text.SimpleDateFormat("HH:mm", java.util.Locale.UK)
private val guideClock = java.text.SimpleDateFormat("EEE d MMM HH:mm", java.util.Locale.UK)
private val guideDay = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.UK)

private fun guideSpan(startSec: Long, endSec: Long): String {
    val start = java.util.Date(startSec * 1000)
    val end = java.util.Date(endSec * 1000)
    val today = guideDay.format(java.util.Date())
    val opening = if (guideDay.format(start) == today) guideTime.format(start) else guideClock.format(start)
    val closing = if (guideDay.format(start) == guideDay.format(end)) guideTime.format(end) else guideClock.format(end)
    return "$opening–$closing"
}

private data class LoadedSubtitle(
    val label: String,
    val group: androidx.media3.common.TrackGroup,
    val index: Int,
)

@UnstableApi
private fun Player.applyManualSubtitleChoice(
    choice: SubtitleSelection.ManualChoice,
    loaded: List<LoadedSubtitle>,
    sidecars: List<tv.netsky.core.jellyfin.RemoteSubtitle>,
) {
    val embedded = loaded.firstOrNull { it.label == choice.label }
    if (embedded != null) {
        trackSelectionParameters = trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setIgnoredTextSelectionFlags(SubtitleSelection.ignoredFlagsWhenOn())
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .addOverride(TrackSelectionOverride(embedded.group, embedded.index))
            .build()
        return
    }
    val language = choice.sidecarLanguage
        ?: sidecars.firstOrNull { it.label == choice.label }?.language
    trackSelectionParameters = trackSelectionParameters.buildUpon()
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        .setIgnoredTextSelectionFlags(SubtitleSelection.ignoredFlagsWhenOn())
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        .apply {
            if (!language.isNullOrBlank()) setPreferredTextLanguage(language)
        }
        .build()
}

private fun loadedSubtitles(player: Player): List<LoadedSubtitle> {
    val found = mutableListOf<LoadedSubtitle>()
    player.currentTracks.groups.forEach { group ->
        if (group.type != C.TRACK_TYPE_TEXT) return@forEach
        for (index in 0 until group.length) {
            val format = group.getTrackFormat(index)
            val label = format.label?.takeIf { it.isNotBlank() }
                ?: format.language?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
                ?: "Subtitle ${found.size + 1}"
            found += LoadedSubtitle(label, group.mediaTrackGroup, index)
        }
    }
    return found
}

private fun spokenTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m ${seconds}s"
}

private fun DrawScope.dress(look: HouseLook) {
    when (look) {
        HouseLook.CHRISTMAS -> Unit
        HouseLook.HALLOWEEN -> {
            bat(Offset(36f, 18f))
            bat(Offset(size.width - 80f, 16f))
            pumpkin(Offset(size.width * 0.5f, 10f))
        }
        HouseLook.BONFIRE -> {
            listOf(40f, size.width * 0.33f, size.width * 0.66f, size.width - 50f).forEach { x ->
                drawCircle(Color(0xFFFF6A2A), radius = 4f, center = Offset(x, 12f))
                drawCircle(Color(0xFFF2C14E), radius = 2f, center = Offset(x + 10f, 22f))
            }
        }
        HouseLook.ORDINARY -> Unit
    }
}

private fun DrawScope.bat(at: Offset) {
    drawCircle(Color(0xFF2A2438), radius = 6f, center = at + Offset(16f, 10f))
    drawOval(Color(0xFF2A2438), topLeft = at, size = Size(18f, 8f))
    drawOval(Color(0xFF2A2438), topLeft = at + Offset(16f, 0f), size = Size(18f, 8f))
}

private fun DrawScope.pumpkin(at: Offset) {
    drawCircle(Color(0xFFE06A12), radius = 10f, center = at + Offset(12f, 14f))
    drawOval(Color(0xFF3E7A32), topLeft = at + Offset(9f, 0f), size = Size(6f, 8f))
}

private fun teletext(color: TeletextColor): Color = when (color) {
    TeletextColor.YELLOW -> Color(0xFFFFFF55)
    TeletextColor.CYAN -> Color(0xFF55FFFF)
    TeletextColor.GREEN -> Color(0xFF55FF55)
    TeletextColor.MAGENTA -> Color(0xFFFF55FF)
    TeletextColor.WHITE -> Color.White
    TeletextColor.RED -> Color(0xFFFF5555)
    TeletextColor.BLUE -> Color(0xFF5555FF)
}
