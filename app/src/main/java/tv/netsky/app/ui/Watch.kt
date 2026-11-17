package tv.netsky.app.ui

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem as ExoItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import androidx.compose.runtime.rememberCoroutineScope
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import tv.netsky.app.AppContainer
import tv.netsky.app.data.ZapStop
import tv.netsky.core.catalog.Bonfire
import tv.netsky.core.catalog.Christmas
import tv.netsky.core.catalog.Halloween
import tv.netsky.core.catalog.HouseCalendar
import tv.netsky.core.catalog.HouseLook
import tv.netsky.core.catalog.Whoosh
import tv.netsky.core.catalog.WhooshBurst
import tv.netsky.core.jellyfin.PlaybackReportKind
import tv.netsky.app.data.explain
import tv.netsky.app.data.previewGuide
import tv.netsky.app.data.previewHome
import tv.netsky.app.data.previewRetro
import tv.netsky.core.NetSkyInfo
import tv.netsky.core.artwork.Pictures
import tv.netsky.core.catalog.RetroPlanner
import tv.netsky.core.catalog.TeletextBuffer
import tv.netsky.core.catalog.TeletextPages
import tv.netsky.core.catalog.VirtualBroadcast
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

@Composable
fun HomeScreen(container: AppContainer, navigator: Navigator, section: Section) {
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val vault by container.session.vault.collectAsStateWithLifecycle()
    val clock = java.util.Calendar.getInstance()
    val look = HouseCalendar.look(clock.get(java.util.Calendar.MONTH) + 1, clock.get(java.util.Calendar.DAY_OF_MONTH))
    Column(Modifier.fillMaxSize().background(houseInk(look)).drawBehind { dress(look) }) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("NET", color = Mist, fontWeight = FontWeight.Black, fontSize = 22.sp)
            Text("SKY", color = houseAccent(look), fontWeight = FontWeight.Black, fontSize = 22.sp)
            Spacer(Modifier.weight(1f))
            Section.entries.forEach { entry ->
                NavChip(entry.label, selected = entry == section) { navigator.section(entry) }
            }
            NavChip("Search", selected = false) { navigator.push(Route.Search) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (section) {
                Section.HOME -> DemandScreen(container, navigator, vault.preview, settings)
                Section.SHOWS -> BrowseScreen(container, navigator, vault.preview, settings, movies = false)
                Section.MOVIES -> BrowseScreen(container, navigator, vault.preview, settings, movies = true)
                Section.LIST -> ListScreen(container, navigator, vault.preview)
                Section.LIVE -> LiveScreen(container, navigator, vault.preview, settings)
                Section.RETRO -> RetroScreen(container, navigator, vault.preview, settings)
                Section.SETTINGS -> SettingsScreen(container, navigator)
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
        Section.RETRO -> "Retro"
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
    settings: tv.netsky.core.model.NetSkySettings,
) {
    var home by remember { mutableStateOf(if (preview) null else container.shelves.home()) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(preview) {
        if (preview) {
            home = previewHome(settings)
            return@LaunchedEffect
        }
        while (isActive) {
            runCatching { container.backend.onDemand() }
                .onSuccess { snapshot ->
                    error = null
                    if (snapshot != home) {
                        home = snapshot
                        container.shelves.saveHome(snapshot)
                        snapshot.rows.forEach { container.cache.remember(it.items) }
                    }
                }
                .onFailure { if (home == null) error = explain(it) }
            delay(90_000)
        }
    }
    val snapshot = home
    if (snapshot == null) {
        StatusLine(error ?: "Updating your libraries")
        return
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            val saved = container.offline.saved()
            if (saved.isNotEmpty()) {
                PosterRow("On this device", saved, container, preview = true) { item ->
                    val file = container.offline.video(item.id)
                    playAndOpen(
                        container,
                        navigator,
                        tv.netsky.app.data.PlaybackSpec(
                            title = item.title,
                            subtitle = "On this device",
                            url = file.toURI().toString(),
                            headers = emptyMap(),
                            startMs = 0,
                            kind = tv.netsky.core.model.PlayKind.ON_DEMAND,
                            localFile = file.absolutePath,
                        ),
                    )
                }
            }
        }
        item {
            Row(Modifier.padding(start = 28.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Christmas", "Halloween", "Bonfire Night").forEach { name ->
                    NavChip(name, selected = false) { navigator.push(Route.Collection(name)) }
                }
            }
        }
        item {
            val hero = snapshot.rows.firstOrNull { it.id !in SEASONAL_ROWS }?.items?.firstOrNull()
                ?: snapshot.rows.firstOrNull()?.items?.firstOrNull()
            if (hero != null) Hero(container, navigator, hero, preview)
        }
        items(snapshot.rows, key = { it.id }) { row ->
            PosterRow(
                title = row.title,
                items = row.items,
                container = container,
                preview = preview,
                seriesFace = row.id == "nextup" || row.id == "resume",
                onTitle = {
                    if (row.id in SEASONAL_ROWS) navigator.push(Route.Collection(row.title))
                },
            ) { navigator.push(Route.Detail(it.id)) }
        }
    }
}

private val SEASONAL_ROWS = setOf("christmas", "halloween", "bonfire")

@Composable
private fun LetterKey(mark: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Text(
        mark,
        color = if (selected || focused) Ink else Dim,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        modifier = Modifier
            .padding(vertical = 2.dp)
            .clip(shape)
            .border(if (focused) 3.dp else 1.dp, if (focused) Sky else Color.White.copy(alpha = 0.25f), shape)
            .background(if (selected || focused) Color.White else Color.Transparent)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun NavChip(label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val lit = selected || focused
    Text(
        label,
        color = if (lit) Ink else Mist,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
            .padding(start = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(if (focused) 3.dp else 1.dp, if (focused) Color.White else Color.White.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
            .background(if (lit) Color.White else Color.Transparent)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun BrowseScreen(
    container: AppContainer,
    navigator: Navigator,
    preview: Boolean,
    settings: tv.netsky.core.model.NetSkySettings,
    movies: Boolean,
) {
    var library by remember(movies) { mutableStateOf(if (preview) emptyList() else container.shelves.browse(movies)) }
    var error by remember { mutableStateOf<String?>(null) }
    var letter by remember { mutableStateOf("All") }
    var genre by remember { mutableStateOf("All") }
    LaunchedEffect(movies, preview) {
        if (preview) {
            library = ShowcaseCatalog.home(settings.onDemand).rows.flatMap { it.items }
                .filter { if (movies) it.type == MediaType.MOVIE else it.type == MediaType.SERIES }
                .distinctBy { it.id }
            return@LaunchedEffect
        }
        while (isActive) {
            runCatching { container.backend.shelf(if (movies) "Movie" else "Series") }
                .onSuccess { items ->
                    error = null
                    if (items != library) {
                        library = items
                        container.cache.remember(items)
                        container.shelves.saveBrowse(movies, items)
                    }
                }
                .onFailure { if (library.isEmpty()) error = explain(it) }
            delay(90_000)
        }
    }
    val genres = listOf("All") + library.flatMap { it.genres }.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    val shown = library.filter { item ->
        (letter == "All" || tv.netsky.core.catalog.ShelfIndex.letter(item.title) == letter) &&
            (genre == "All" || item.genres.any { it.equals(genre, ignoreCase = true) })
    }
    if (library.isEmpty()) {
        StatusLine(error ?: if (movies) "Updating the films" else "Updating the shows")
        return
    }
    Row(Modifier.fillMaxSize()) {
        Column(
            Modifier.width(56.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            tv.netsky.core.catalog.ShelfIndex.letters.forEach { mark ->
                LetterKey(mark, mark == letter) { letter = mark }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            androidx.compose.foundation.lazy.LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(genres) { name ->
                    NavChip(name, selected = name == genre) { genre = name }
                }
            }
            if (shown.isEmpty()) {
                StatusLine(error ?: "Nothing filed under $letter")
            } else {
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(128.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    gridItems(shown, key = { it.id }) { item ->
                        FocusCard(onClick = { navigator.push(Route.Detail(item.id)) }, modifier = Modifier.height(210.dp)) {
                            val urls = if (preview) emptyList() else container.backend.posterUrls(item)
                            ServerImage(urls, item.artworkSeed, item.title, Modifier.fillMaxSize())
                            Text(
                                item.title,
                                color = Mist,
                                fontSize = 13.sp,
                                maxLines = 2,
                                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ListScreen(container: AppContainer, navigator: Navigator, preview: Boolean) {
    var items by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(preview) {
        val saved = container.offline.saved()
        val favs = runCatching {
            if (preview) emptyList() else container.backend.favorites()
        }.onFailure { error = explain(it) }.getOrDefault(emptyList())
        items = (saved + favs).distinctBy { it.id }
        container.cache.remember(items)
    }
    if (items.isEmpty()) {
        StatusLine(error ?: "Nothing on your list yet. Mark a title as a favorite and it lands here.")
        return
    }
    PosterRow("My List", items, container, preview) {
        navigator.push(Route.Detail(it.id))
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
                    if (vault.preview) ShowcaseCatalog.search(query) else container.backend.search(query)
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
    Box(Modifier.fillMaxWidth().height(240.dp)) {
        ServerImage(urls, item.artworkSeed, item.title, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color.Transparent, Ink.copy(alpha = 0.2f), Ink),
                ),
            ),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 48.dp, vertical = 28.dp)) {
            if (look != HouseLook.ORDINARY) Text(look.label, color = houseAccent(look), fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            Text(
                if (show) item.seriesName ?: item.title else item.title,
                color = Mist,
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
            if (show) Text(episodeCaption(item), color = Dim, fontSize = 16.sp)
            Text(item.overview.orEmpty().take(140), color = Mist.copy(alpha = 0.9f), fontSize = 16.sp, maxLines = 2)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton(if (resume > 15_000) "Resume" else "Play", primary = true) {
                    scope.launch {
                        if (preview) navigator.push(Route.Detail(item.id))
                        else playAndOpen(container, navigator, container.backend.openItem(item, if (resume > 15_000) resume else 0L))
                    }
                }
                ActionButton("More") { navigator.push(Route.Detail(item.id)) }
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
    seriesFace: Boolean = false,
    onTitle: () -> Unit = {},
    onOpen: (MediaItem) -> Unit,
) {
    val tone = when (title) {
        "Christmas" -> Gold
        "Halloween" -> Ember
        "Bonfire Night" -> Ember
        else -> Mist
    }
    val listState = rememberLazyListState()
    var burst by remember { mutableStateOf<WhooshBurst?>(null) }
    var lastIndex by remember { mutableStateOf(0) }
    var flying by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.padding(start = 28.dp)) {
        Text(
            if (title == "Christmas") "Christmas  ·  shows and films" else title,
            color = tone,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable { onTitle() },
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(state = listState, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                FocusCard(
                    onClick = { onOpen(item) },
                    modifier = Modifier.width(168.dp).height(252.dp),
                    onFocus = {
                        if (flying) {
                            lastIndex = index
                        } else {
                            val direction = when {
                                index > lastIndex -> 1
                                index < lastIndex -> -1
                                else -> 0
                            }
                            lastIndex = index
                            if (direction != 0) {
                                val next = Whoosh.burst(burst, direction, System.currentTimeMillis())
                                burst = next
                                val stride = Whoosh.stride(next)
                                if (stride > 1) {
                                    val target = (index + direction * (stride - 1)).coerceIn(0, items.lastIndex)
                                    flying = true
                                    scope.launch {
                                        listState.animateScrollToItem(target)
                                        flying = false
                                    }
                                }
                            }
                        }
                    },
                ) {
                    val show = seriesFace && item.type == MediaType.EPISODE
                    val urls = if (preview) {
                        emptyList()
                    } else if (show) {
                        container.backend.showPosterUrls(item)
                    } else {
                        container.backend.posterUrls(item)
                    }
                    val headline = if (show) item.seriesName ?: item.title else item.title
                    val caption = if (show) episodeCaption(item) else headline
                    ServerImage(urls, item.artworkSeed, headline, Modifier.fillMaxSize())
                    Text(
                        caption,
                        color = Mist,
                        fontSize = 13.sp,
                        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

private fun episodeCaption(item: MediaItem): String {
    val code = if (item.seasonNumber != null && item.episodeNumber != null) {
        "S${item.seasonNumber} E${item.episodeNumber}"
    } else {
        null
    }
    val name = if (item.seriesName != null) item.title else null
    return listOfNotNull(code, name).joinToString("  ·  ").ifBlank { item.title }
}

@Composable
fun DetailScreen(container: AppContainer, navigator: Navigator, itemId: String) {
    val vault by container.session.vault.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var current by remember(itemId) {
        mutableStateOf(container.cache.get(itemId) ?: if (vault.preview) ShowcaseCatalog.item(itemId) else null)
    }
    LaunchedEffect(itemId, vault.preview) {
        if (current == null && !vault.preview) {
            current = runCatching { container.backend.fetchItem(itemId) }.getOrNull()
            current?.let { container.cache.remember(listOf(it)) }
        }
    }
    val item = current
    if (item == null) {
        StatusLine("that title wandered off")
        return
    }
    var episodes by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var download by remember { mutableStateOf<String?>(null) }
    var downloadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val saved = container.offline.has(item.id)
    LaunchedEffect(item.id) {
        if (item.type == MediaType.SERIES) {
            episodes = runCatching {
                if (vault.preview) ShowcaseCatalog.episodesOf(item.id) else container.backend.episodes(item.id)
            }.getOrDefault(emptyList())
            container.cache.remember(episodes)
        }
    }
    val urls = if (vault.preview) emptyList() else container.backend.backdropUrls(item)
    val resume = item.resumePositionMs ?: 0L
    Box(Modifier.fillMaxSize().background(Ink)) {
        ServerImage(urls, item.artworkSeed, item.title, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Ink.copy(alpha = 0.92f), Ink.copy(alpha = 0.35f))),
            ),
        )
        Column(Modifier.padding(48.dp).fillMaxHeight(), verticalArrangement = Arrangement.Bottom) {
            if (vault.preview) Text("PREVIEW  ·  art is a plate, not a poster", color = Gold, fontFamily = FontFamily.Monospace)
            item.genres.take(3).joinToString("  ·  ").takeIf { it.isNotBlank() }?.let {
                Text(it, color = Sky, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
            }
            Text(item.title, color = Mist, fontSize = 52.sp, fontWeight = FontWeight.Black)
            val meta = listOfNotNull(
                item.year?.toString(),
                item.runtimeMs?.let { Durations.format(it) }?.takeIf { it.isNotEmpty() },
                Ratings.format(item.communityRating),
                item.officialRating,
            ).joinToString("   ")
            if (meta.isNotBlank()) Text(meta, color = Dim, fontFamily = FontFamily.Monospace)
            Text(item.overview.orEmpty(), color = Mist, modifier = Modifier.padding(top = 12.dp, bottom = 18.dp).fillMaxWidth(0.62f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (item.type == MediaType.SERIES && episodes.isNotEmpty() && !vault.preview) {
                    val next = episodes.firstOrNull { (it.resumePositionMs ?: 0L) > 15_000 }
                        ?: episodes.firstOrNull { !it.played }
                        ?: episodes.first()
                    val resumeNext = next.resumePositionMs ?: 0L
                    ActionButton(
                        if (resumeNext > 15_000) "Resume S${next.seasonNumber ?: 1} E${next.episodeNumber ?: 1}" else "Play",
                        primary = true,
                    ) {
                        scope.launch {
                            playAndOpen(container, navigator, container.backend.openItem(next, if (resumeNext > 15_000) resumeNext else 0L))
                        }
                    }
                }
                if (item.type != MediaType.SERIES && !vault.preview) {
                    if (resume > 15_000) {
                        ActionButton("Resume ${Durations.format(resume)}", primary = true) {
                            scope.launch { playAndOpen(container, navigator, container.backend.openItem(item, resume)) }
                        }
                        ActionButton("Play from start") {
                            scope.launch { playAndOpen(container, navigator, container.backend.openItem(item, 0)) }
                        }
                    } else {
                        ActionButton("Play", primary = true) {
                            scope.launch { playAndOpen(container, navigator, container.backend.openItem(item, 0)) }
                        }
                    }
                    if (saved) {
                        ActionButton("Play offline") {
                            val file = container.offline.video(item.id)
                            playAndOpen(
                                container,
                                navigator,
                                tv.netsky.app.data.PlaybackSpec(
                                    title = item.title,
                                    subtitle = "On this device",
                                    url = file.toURI().toString(),
                                    headers = emptyMap(),
                                    startMs = 0,
                                    kind = tv.netsky.core.model.PlayKind.ON_DEMAND,
                                    localFile = file.absolutePath,
                                ),
                            )
                        }
                    } else if (downloadJob != null) {
                        Text(download ?: "Saving", color = Dim, modifier = Modifier.padding(top = 10.dp))
                        ActionButton("Cancel") {
                            container.offline.cancel(item.id)
                            downloadJob?.cancel()
                            downloadJob = null
                            download = null
                        }
                    } else {
                        ActionButton(download ?: "Download") {
                            container.offline.tryDirectory(container.settings.settings.value.playback.downloadDirectory)
                            downloadJob = scope.launch {
                                val (url, headers) = container.backend.downloadRequest(item)
                                runCatching {
                                    container.offline.download(item.id, item.title, url, headers, container.http) { fraction ->
                                        download = "Saving ${(fraction * 100).toInt()}%"
                                    }
                                }.onSuccess { download = null }
                                    .onFailure { if (it !is kotlinx.coroutines.CancellationException) download = explain(it) }
                                downloadJob = null
                            }
                        }
                    }
                }
                if (!vault.preview) {
                    ActionButton(if (item.played) "Mark unplayed" else "Mark watched") {
                        scope.launch {
                            runCatching { container.backend.setPlayed(item, !item.played) }.onSuccess { updated ->
                                container.cache.remember(listOf(updated))
                                current = updated
                            }
                        }
                    }
                    ActionButton(if (item.favorite) "Remove favorite" else "Favorite") {
                        scope.launch {
                            runCatching { container.backend.setFavorite(item, !item.favorite) }.onSuccess { updated ->
                                container.cache.remember(listOf(updated))
                                current = updated
                            }
                        }
                    }
                }
                val seriesId = item.seriesId
                if (item.type == MediaType.EPISODE && !seriesId.isNullOrBlank() && !vault.preview) {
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
                ActionButton("Back") { navigator.back() }
            }
            if (episodes.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                val seasons = episodes.mapNotNull { it.seasonNumber }.distinct().sorted()
                var season by remember(item.id) { mutableStateOf(seasons.firstOrNull()) }
                if (seasons.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(seasons) { number ->
                            NavChip("Season $number", selected = number == season) { season = number }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                val inSeason = episodes.filter { season == null || it.seasonNumber == season }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(inSeason, key = { it.id }) { episode ->
                        val watched = episode.played
                        val resumeAt = episode.resumePositionMs ?: 0L
                        FocusCard(
                            onClick = {
                                if (vault.preview) {
                                    navigator.push(Route.Detail(episode.id))
                                } else {
                                    scope.launch {
                                        playAndOpen(
                                            container,
                                            navigator,
                                            container.backend.openItem(episode, if (resumeAt > 15_000) resumeAt else 0L),
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.width(320.dp).height(96.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.Center) {
                                Text(
                                    "S${episode.seasonNumber ?: 1} E${episode.episodeNumber ?: 1}" + if (watched) "  ·  watched" else "",
                                    color = if (watched) Dim else Sky,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                )
                                Text(episode.title, color = Mist, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(
                                    if (resumeAt > 15_000) "Resume ${Durations.format(resumeAt)}" else episode.overview.orEmpty(),
                                    color = Dim,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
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
    LaunchedEffect(name, vault.preview) {
        ready = false
        runCatching {
            if (vault.preview) previewCollection(name, settings) else container.backend.collection(name)
        }.onSuccess {
            items = it
            container.cache.remember(items)
            ready = true
        }.onFailure { error = explain(it) }
    }
    val heading = collectionHeading(name)
    Column(Modifier.fillMaxSize().background(Ink).padding(28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ActionButton("Back") { navigator.back() }
            Spacer(Modifier.width(16.dp))
            Text(
                heading,
                color = if (name.equals("Christmas", ignoreCase = true)) Gold else Mist,
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Text(
            "Everything filed here, including titles you already watched this year.",
            color = Dim,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
        )
        if (!ready && error == null) {
            StatusLine("fetching $heading")
        } else if (items.isEmpty()) {
            StatusLine(error ?: "nothing filed under $heading")
        } else {
            PosterRow(heading, items, container, vault.preview) { navigator.push(Route.Detail(it.id)) }
        }
    }
}

private fun collectionHeading(name: String): String = when {
    name.equals("Christmas", ignoreCase = true) -> "Christmas shows and films"
    name.equals("Halloween", ignoreCase = true) -> "Halloween"
    name.equals("Bonfire", ignoreCase = true) || name.equals("Bonfire Night", ignoreCase = true) -> "Bonfire Night"
    name.equals("Movies", ignoreCase = true) -> "Films"
    name.equals("TV", ignoreCase = true) -> "TV shows"
    name.startsWith("movie:") || name.startsWith("series:") -> name.substringAfter(":")
    else -> name
}

private fun previewCollection(name: String, settings: tv.netsky.core.model.NetSkySettings): List<MediaItem> {
    val all = ShowcaseCatalog.home(settings.onDemand).rows.flatMap { it.items }.distinctBy { it.id }
    return when {
        name.equals("Christmas", ignoreCase = true) -> all.filter { Christmas.matches(it) }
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
    settings: tv.netsky.core.model.NetSkySettings,
) {
    var guide by remember { mutableStateOf(if (preview) null else container.shelves.guide()) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(preview) {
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
            delay(120_000)
        }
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
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(snapshot.serverName, color = Dim, fontFamily = FontFamily.Monospace)
            if (snapshot.preview) Text("sample guide · no broadcaster logos", color = Gold, fontSize = 13.sp)
        }
        items(snapshot.channels, key = { it.channel.id }) { lane ->
            val pair = lane.nowAndNext(now)
            FocusCard(onClick = {
                if (!preview) {
                    container.playback.liveStops = snapshot.channels.map { entry ->
                        val onNow = entry.nowAndNext(now)
                        ZapStop(entry.channel.id, entry.channel.name, onNow.now?.title)
                    }
                    playAndOpen(
                        container,
                        navigator,
                        container.backend.livePlay(lane.channel.id, lane.channel.name, pair.now?.title),
                    )
                }
            }, modifier = Modifier.fillMaxWidth().height(78.dp), shape = RoundedCornerShape(10.dp)) {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier.width(168.dp).fillMaxHeight().background(Color(0xFF0A1626)).padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (settings.live.showChannelNumbers) {
                            Text(lane.channel.numberLabel, color = Sky, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        }
                        Text(lane.channel.name, color = Mist, fontWeight = FontWeight.Bold, maxLines = 1, fontSize = 16.sp)
                    }
                    Column(Modifier.weight(1.4f).fillMaxHeight().padding(horizontal = 14.dp), verticalArrangement = Arrangement.Center) {
                        Text("NOW", color = Gold, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Text(pair.now?.title ?: "Off air", color = Mist, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Box(Modifier.fillMaxWidth().height(3.dp).background(Line)) {
                            Box(
                                Modifier.fillMaxWidth(pair.now?.progress(now) ?: 0f).height(3.dp).background(Gold),
                            )
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 14.dp), verticalArrangement = Arrangement.Center) {
                        Text("NEXT", color = Dim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Text(pair.next?.title ?: "—", color = Dim, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun RetroScreen(
    container: AppContainer,
    navigator: Navigator,
    preview: Boolean,
    settings: tv.netsky.core.model.NetSkySettings,
) {
    var channels by remember { mutableStateOf(if (preview) emptyList() else container.shelves.retro()) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(preview) {
        if (preview) {
            channels = previewRetro(settings)
            return@LaunchedEffect
        }
        while (isActive) {
            runCatching { container.backend.retro() }
                .onSuccess {
                    error = null
                    if (it != channels) {
                        channels = it
                        container.shelves.saveRetro(it)
                    }
                }
                .onFailure { if (channels.isEmpty()) error = explain(it) }
            delay(120_000)
        }
    }
    if (channels.isEmpty()) {
        StatusLine(error ?: "Updating the channels")
        return
    }
    val now = System.currentTimeMillis()
    Column(Modifier.fillMaxSize().background(Ink)) {
        Text(
            "RETRO  ·  NOW AND NEXT",
            color = Gold,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 28.dp, top = 14.dp, bottom = 6.dp),
        )
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            items(channels, key = { it.number }) { channel ->
                val slot = VirtualBroadcast.onAir(channel.items, now, NetSkyInfo.BROADCAST_ORIGIN_MS)
                val next = VirtualBroadcast.upNext(channel.items, now, NetSkyInfo.BROADCAST_ORIGIN_MS)
                val span = ((slot?.endEpochMs ?: 0L) - (slot?.startEpochMs ?: 0L)).coerceAtLeast(1L)
                val progress = ((now - (slot?.startEpochMs ?: now)).toFloat() / span).coerceIn(0f, 1f)
                val color = teletext(channel.color)
                FocusCard(modifier = Modifier.padding(bottom = 8.dp).fillMaxWidth(), onClick = {
                    val onAir = slot ?: return@FocusCard
                    if (preview) return@FocusCard
                    scope.launch {
                        playAndOpen(container, navigator, container.backend.openItem(onAir.item, onAir.offsetMs))
                    }
                }) {
                    Row(Modifier.fillMaxWidth().height(76.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            channel.number.toString().padStart(2, '0'),
                            color = color,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 22.sp,
                            modifier = Modifier.width(56.dp).padding(start = 10.dp),
                        )
                        Column(Modifier.width(180.dp).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                            Text(channel.name, color = Mist, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(channel.tagline, color = Dim, fontSize = 12.sp, maxLines = 1)
                        }
                        Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 14.dp), verticalArrangement = Arrangement.Center) {
                            Text("NOW", color = color, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            Text(slot?.item?.title ?: "Off air", color = Mist, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Box(Modifier.fillMaxWidth().height(3.dp).background(Line)) {
                                Box(Modifier.fillMaxWidth(progress).height(3.dp).background(color))
                            }
                        }
                        Column(Modifier.weight(1f).fillMaxHeight().padding(end = 14.dp), verticalArrangement = Arrangement.Center) {
                            Text("NEXT", color = Dim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            Text(next?.title ?: "—", color = Dim, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(container: AppContainer, navigator: Navigator) {
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val vault by container.session.vault.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var logo by remember(settings.live.freeLogoBaseUrl) { mutableStateOf(settings.live.freeLogoBaseUrl) }
    var xmltv by remember(settings.live.xmltvUrl) { mutableStateOf(settings.live.xmltvUrl) }
    var folder by remember(settings.playback.downloadDirectory) { mutableStateOf(settings.playback.downloadDirectory) }
    var folderNote by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize().padding(36.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("the knobs", color = Mist, fontSize = 36.sp, fontWeight = FontWeight.Black)
            Text(
                "Jellyfin: ${vault.jellyfin?.serverName ?: "not connected"}    TVHeadend: ${vault.tvheadend?.serverName ?: "not connected"}",
                color = Dim,
                fontFamily = FontFamily.Monospace,
            )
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
                container.session.update { it.copy(jellyfin = null, tvheadend = null, preview = false) }
                navigator.replace(Route.Setup)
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val player = remember(spec.url, spec.localFile) {
        val dataSource = OkHttpDataSource.Factory(container.http).setDefaultRequestProperties(spec.headers)
        val live = spec.kind == tv.netsky.core.model.PlayKind.LIVE
        val load = if (live) {
            androidx.media3.exoplayer.DefaultLoadControl.Builder()
                .setBufferDurationsMs(8_000, 30_000, 1_500, 3_000)
                .build()
        } else {
            androidx.media3.exoplayer.DefaultLoadControl.Builder()
                .setBufferDurationsMs(30_000, 120_000, 2_500, 5_000)
                .setTargetBufferBytes(48 * 1024 * 1024)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        }
        ExoPlayer.Builder(context)
            .setLoadControl(load)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
            .build()
            .also { it.videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT }
    }
    DisposableEffect(player, spec.url) {
        val subtitles = spec.subtitles.map { track ->
            ExoItem.SubtitleConfiguration.Builder(android.net.Uri.parse(track.url))
                .setMimeType(MimeTypes.TEXT_VTT)
                .setLanguage(track.language)
                .setLabel(track.label)
                .build()
        }
        val item = if (spec.localFile != null) {
            ExoItem.fromUri(android.net.Uri.fromFile(java.io.File(spec.localFile)))
        } else {
            ExoItem.Builder().setUri(spec.url).setSubtitleConfigurations(subtitles).build()
        }
        player.setMediaItem(item)
        val resumeAt = if (spec.directPlay && spec.startMs > 15_000) spec.startMs - 10_000 else spec.startMs
        if (resumeAt > 0) player.seekTo(resumeAt)
        player.prepare()
        player.playWhenReady = true
        onDispose {
            val position = runCatching { player.currentPosition }.getOrDefault(spec.startMs)
            player.release()
            scope.launch { container.backend.reportPlayback(spec, PlaybackReportKind.STOP, position) }
        }
    }
    LaunchedEffect(player, spec.itemId) {
        if (spec.itemId == null || spec.localFile != null) return@LaunchedEffect
        container.backend.reportPlayback(spec, PlaybackReportKind.START, spec.startMs)
        while (isActive) {
            delay(10_000)
            container.backend.reportPlayback(spec, PlaybackReportKind.PROGRESS, player.currentPosition)
        }
    }
    var caption by remember(spec.url) { mutableStateOf<String?>(null) }
    var audioOpen by remember(spec.url) { mutableStateOf(false) }
    var subsOpen by remember(spec.url) { mutableStateOf(false) }
    var speedOpen by remember(spec.url) { mutableStateOf(false) }
    var chaptersOpen by remember(spec.url) { mutableStateOf(false) }
    var speed by remember(spec.url) { mutableStateOf(1f) }
    var chrome by remember(spec.url) { mutableStateOf(false) }
    var chromeTick by remember(spec.url) { mutableStateOf(0) }
    var whoosh by remember { mutableStateOf<String?>(null) }
    var nextHold by remember(spec.url) { mutableStateOf(false) }
    var ended by remember(spec.url) { mutableStateOf(false) }
    var segments by remember(spec.itemId) { mutableStateOf<List<tv.netsky.core.jellyfin.SegmentMark>>(emptyList()) }
    var position by remember { mutableStateOf(0L) }
    LaunchedEffect(spec.itemId) { segments = container.backend.segments(spec.itemId) }
    LaunchedEffect(player) {
        while (isActive) {
            position = runCatching { player.currentPosition }.getOrDefault(0L)
            delay(500)
        }
    }
    val skip = segments.firstOrNull { position in it.startMs until it.endMs }
    val picking = audioOpen || subsOpen || speedOpen || chaptersOpen
    val credits = skip?.type?.contains("credit", ignoreCase = true) == true || skip?.type?.contains("outro", ignoreCase = true) == true
    val nearEnd = spec.upNext != null && (spec.runtimeMs ?: 0L) > 0L && position >= (spec.runtimeMs ?: 0L) - 20_000
    val showNext = spec.upNext != null && !nextHold && (ended || credits || nearEnd)
    fun closePickers() {
        audioOpen = false
        subsOpen = false
        speedOpen = false
        chaptersOpen = false
    }
    fun poke() {
        chrome = true
        chromeTick += 1
    }
    LaunchedEffect(chromeTick, picking) {
        if (!chrome || picking) return@LaunchedEffect
        delay(4_000)
        chrome = false
    }
    LaunchedEffect(showNext, spec.url) {
        if (!showNext) return@LaunchedEffect
        delay(10_000)
        val next = spec.upNext
        if (next == null) return@LaunchedEffect
        val at = next.resumePositionMs ?: 0L
        playAndOpen(container, navigator, container.backend.openItem(next, if (at > 15_000) at else 0L))
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                ended = state == Player.STATE_ENDED
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    BackHandler(enabled = chrome || picking || showNext) {
        when {
            picking -> closePickers()
            showNext -> nextHold = true
            else -> chrome = false
        }
    }
    fun seekBy(deltaMs: Long) {
        val live = spec.kind == tv.netsky.core.model.PlayKind.LIVE
        val stops = container.playback.liveStops
        if (live && stops.size > 1) {
            val index = stops.indexOfFirst { it.id == spec.channelId }.let { if (it < 0) 0 else it }
            val nextStop = stops[Whoosh.neighbor(index, stops.size, if (deltaMs < 0) -1 else 1)]
            whoosh = if (deltaMs < 0) "◀  ${nextStop.name}" else "▶  ${nextStop.name}"
            container.playback.play(container.backend.livePlay(nextStop.id, nextStop.name, nextStop.programme))
            return
        }
        val duration = runCatching { player.duration }.getOrDefault(0L).takeIf { it > 0 } ?: Long.MAX_VALUE
        val at = runCatching { player.currentPosition }.getOrDefault(0L)
        player.seekTo((at + deltaMs).coerceIn(0L, duration))
        val seconds = kotlin.math.abs(deltaMs / 1000)
        whoosh = if (deltaMs < 0) "◀  ${seconds}s" else "▶  ${seconds}s"
    }
    LaunchedEffect(whoosh) {
        if (whoosh != null) {
            delay(900)
            whoosh = null
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { chrome = !chrome } }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Menu, Key.DirectionUp -> {
                        poke()
                        true
                    }
                    Key.DirectionLeft -> {
                        if (picking) false else {
                            seekBy(-10_000)
                            true
                        }
                    }
                    Key.DirectionRight -> {
                        if (picking) false else {
                            seekBy(30_000)
                            true
                        }
                    }
                    Key.DirectionCenter, Key.Enter -> {
                        if (chrome || picking) {
                            false
                        } else {
                            if (player.isPlaying) player.pause() else player.play()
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
        val duration = runCatching { player.duration }.getOrDefault(0L).takeIf { it > 0 } ?: (spec.runtimeMs ?: 0L)
        val fraction = if (duration > 0) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
        if (whoosh != null && !chrome) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(Color.White))
            }
        }
        if (skip != null && !credits && !chrome) {
            ActionButton("Skip ${skip.type.lowercase()}", modifier = Modifier.align(Alignment.BottomEnd).padding(28.dp)) {
                player.seekTo(skip.endMs)
            }
        }
        val coming = spec.upNext
        if (showNext && coming != null) {
            Column(
                Modifier.align(Alignment.BottomEnd).padding(28.dp).background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(12.dp)).padding(16.dp),
            ) {
                Text("Up next", color = Dim, fontSize = 12.sp)
                Text(coming.title, color = Mist, fontWeight = FontWeight.Bold, maxLines = 1)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton("Play", primary = true) {
                        nextHold = true
                        scope.launch {
                            val at = coming.resumePositionMs ?: 0L
                            playAndOpen(container, navigator, container.backend.openItem(coming, if (at > 15_000) at else 0L))
                        }
                    }
                    ActionButton("Cancel") { nextHold = true }
                }
            }
        }
        if (chrome) {
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(alpha = 0.78f)).padding(20.dp),
            ) {
                Text(spec.title, color = Mist, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1)
                spec.subtitle?.let { Text(it, color = Dim, fontSize = 14.sp, maxLines = 1) }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.25f))) {
                    Box(Modifier.fillMaxWidth(fraction).height(6.dp).background(Color.White))
                }
                Text(
                    "${Durations.format(position)}  /  ${Durations.format(duration)}",
                    color = Dim,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton(if (player.isPlaying) "Pause" else "Play", primary = true) {
                        if (player.isPlaying) player.pause() else player.play()
                        poke()
                    }
                    ActionButton("Back 10s") { seekBy(-10_000); poke() }
                    ActionButton("Forward 30s") { seekBy(30_000); poke() }
                    ActionButton(if (audioOpen) "Hide audio" else "Audio") {
                        val open = !audioOpen
                        closePickers(); audioOpen = open; poke()
                    }
                    ActionButton(if (subsOpen) "Hide subs" else "Subtitles") {
                        val open = !subsOpen
                        closePickers(); subsOpen = open; poke()
                    }
                    ActionButton(if (speed == 1f) "Speed" else "${speed}×") {
                        val open = !speedOpen
                        closePickers(); speedOpen = open; poke()
                    }
                    if (spec.chapters.isNotEmpty()) {
                        ActionButton(if (chaptersOpen) "Hide chapters" else "Chapters") {
                            val open = !chaptersOpen
                            closePickers(); chaptersOpen = open; poke()
                        }
                    }
                    if (skip != null) {
                        ActionButton("Skip ${skip.type.lowercase()}") { player.seekTo(skip.endMs); poke() }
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionButton("Off") {
                            player.trackSelectionParameters = player.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                .build()
                            caption = null
                            poke()
                        }
                        spec.subtitles.forEach { track ->
                            ActionButton(if (caption == track.label) "● ${track.label}" else track.label) {
                                player.trackSelectionParameters = player.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setPreferredTextLanguage(track.language)
                                    .build()
                                caption = track.label
                                poke()
                            }
                        }
                    }
                }
                if (speedOpen) {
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
                if (chaptersOpen) {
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
        if (whoosh != null) {
            Text(
                whoosh.orEmpty(),
                color = Mist,
                fontSize = 42.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.45f)).padding(24.dp),
            )
        }
    }
}

@Composable
fun ServerImage(urls: List<String>, seed: Int, title: String, modifier: Modifier) {
    var index by remember(urls) { mutableStateOf(0) }
    if (urls.isEmpty() || index >= urls.size) {
        TitlePlate(title, seed, modifier)
    } else {
        AsyncImage(
            model = urls[index],
            contentDescription = title,
            modifier = modifier,
            contentScale = ContentScale.Crop,
            onError = { _ -> index += 1 },
        )
    }
}

@Composable
fun TitlePlate(title: String, seed: Int, modifier: Modifier) {
    Box(modifier.background(plateBrush(seed)), contentAlignment = Alignment.BottomStart) {
        Text(
            title,
            color = Mist,
            fontWeight = FontWeight.Black,
            fontSize = 18.sp,
            modifier = Modifier.padding(10.dp),
            maxLines = 3,
        )
    }
}

@Composable
private fun StatusLine(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = Dim, fontFamily = FontFamily.Monospace, fontSize = 20.sp)
    }
}

private fun DrawScope.dress(look: HouseLook) {
    when (look) {
        HouseLook.CHRISTMAS -> {
            holly(Offset(24f, 8f))
            holly(Offset(size.width - 92f, 6f))
            holly(Offset(size.width * 0.46f, 4f))
            drawCircle(Color(0xFFFFF6D8), radius = 3f, center = Offset(size.width * 0.3f, 22f))
            drawCircle(Color(0xFFFFF6D8), radius = 2.5f, center = Offset(size.width * 0.62f, 14f))
        }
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

private fun DrawScope.holly(at: Offset) {
    drawOval(Color(0xFF1F8A4C), topLeft = at, size = Size(34f, 16f))
    drawOval(Color(0xFF146B38), topLeft = at + Offset(18f, 8f), size = Size(32f, 15f))
    drawCircle(Color(0xFFD7263D), radius = 4.5f, center = at + Offset(20f, 14f))
    drawCircle(Color(0xFFD7263D), radius = 3.5f, center = at + Offset(28f, 18f))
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
