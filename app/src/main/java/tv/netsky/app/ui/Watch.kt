package tv.netsky.app.ui

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
    Column(Modifier.fillMaxSize().background(houseInk(look))) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("NET", color = Mist, fontWeight = FontWeight.Black, fontSize = 28.sp)
            Text("SKY", color = houseAccent(look), fontWeight = FontWeight.Black, fontSize = 28.sp)
            if (look != HouseLook.ORDINARY) {
                Spacer(Modifier.width(14.dp))
                Text(look.label, color = houseAccent(look), fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            }
            if (vault.preview) {
                Spacer(Modifier.width(16.dp))
                Text("PREVIEW", color = Gold, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
            }
            Spacer(Modifier.weight(1f))
            Section.entries.forEach { entry ->
                Pill(entry.label, modifier = Modifier.padding(start = 8.dp)) {
                    navigator.section(entry)
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (section) {
                Section.ON_DEMAND -> DemandScreen(container, navigator, vault.preview, settings)
                Section.LIVE -> LiveScreen(container, navigator, vault.preview, settings)
                Section.RETRO -> RetroScreen(container, navigator, vault.preview, settings)
                Section.SETTINGS -> SettingsScreen(container, navigator)
            }
        }
    }
}

private val Section.label: String
    get() = when (this) {
        Section.ON_DEMAND -> "on demand"
        Section.LIVE -> "live"
        Section.RETRO -> "retro"
        Section.SETTINGS -> "settings"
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
    var home by remember { mutableStateOf<OnDemandHome?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    LaunchedEffect(preview) {
        val loaded = runCatching {
            if (preview) previewHome(settings) else container.backend.onDemand()
        }
        loaded.onSuccess { snapshot ->
            home = snapshot
            snapshot.rows.forEach { container.cache.remember(it.items) }
        }.onFailure { error = explain(it) }
    }
    val snapshot = home
    if (snapshot == null) {
        StatusLine(error ?: "pulling the shelves")
        return
    }
    Row(Modifier.fillMaxSize()) {
        GenreRail(snapshot, navigator)
        LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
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
            val hero = snapshot.rows.firstOrNull { it.id !in SEASONAL_ROWS }?.items?.firstOrNull()
                ?: snapshot.rows.firstOrNull()?.items?.firstOrNull()
            if (hero != null) Hero(container, navigator, hero, preview)
        }
        item {
            Field("search your libraries", query) { query = it }
            LaunchedEffect(query) {
                if (query.length < 2) {
                    results = emptyList()
                } else {
                    results = runCatching {
                        if (preview) ShowcaseCatalog.search(query) else container.backend.search(query)
                    }.getOrDefault(emptyList())
                    container.cache.remember(results)
                }
            }
            if (results.isNotEmpty()) PosterRow("Search", results, container, preview) { navigator.push(Route.Detail(it.id)) }
        }
        items(snapshot.rows, key = { it.id }) { row ->
            PosterRow(
                title = row.title,
                items = row.items,
                container = container,
                preview = preview,
                seriesFace = row.id == "nextup",
                onTitle = {
                    if (row.id in SEASONAL_ROWS) navigator.push(Route.Collection(row.title))
                },
            ) { navigator.push(Route.Detail(it.id)) }
        }
        }
    }
}

private val SEASONAL_ROWS = setOf("christmas", "halloween", "bonfire")

@Composable
private fun GenreRail(home: OnDemandHome, navigator: Navigator) {
    Column(
        Modifier.width(210.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("SEASONS", color = Gold, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        listOf("Christmas", "Halloween", "Bonfire Night").forEach { name ->
            RailLink(name, if (name == "Christmas") Gold else Mist) { navigator.push(Route.Collection(name)) }
        }
        Spacer(Modifier.height(12.dp))
        Text("MOVIES", color = Sky, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        RailLink("All films", Mist) { navigator.push(Route.Collection("Movies")) }
        home.movieGenres.take(16).forEach { genre ->
            RailLink(genre, Dim) { navigator.push(Route.Collection("movie:$genre")) }
        }
        Spacer(Modifier.height(12.dp))
        Text("TV", color = Sky, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        RailLink("All shows", Mist) { navigator.push(Route.Collection("TV")) }
        home.showGenres.take(16).forEach { genre ->
            RailLink(genre, Dim) { navigator.push(Route.Collection("series:$genre")) }
        }
    }
}

@Composable
private fun RailLink(label: String, color: Color, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Text(
        label,
        color = if (focused) Mist else color,
        fontSize = 15.sp,
        fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

@Composable
private fun Hero(container: AppContainer, navigator: Navigator, item: MediaItem, preview: Boolean) {
    val scope = rememberCoroutineScope()
    val urls = if (preview) emptyList() else container.backend.backdropUrls(item)
    val resume = item.resumePositionMs ?: 0L
    val clock = java.util.Calendar.getInstance()
    val look = HouseCalendar.look(clock.get(java.util.Calendar.MONTH) + 1, clock.get(java.util.Calendar.DAY_OF_MONTH))
    Box(Modifier.fillMaxWidth().height(420.dp)) {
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
            Text(item.title, color = Mist, fontSize = 52.sp, fontWeight = FontWeight.Black)
            Text(item.overview.orEmpty().take(140), color = Mist.copy(alpha = 0.9f), fontSize = 16.sp)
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
                    val urls = if (preview) {
                        emptyList()
                    } else if (seriesFace) {
                        container.backend.showPosterUrls(item)
                    } else {
                        container.backend.posterUrls(item)
                    }
                    val headline = if (seriesFace) item.seriesName ?: item.title else item.title
                    val caption = if (seriesFace) episodeCaption(item) else headline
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
                    } else {
                        ActionButton(download ?: "Download") {
                            if (download != null) return@ActionButton
                            scope.launch {
                                val (url, headers) = container.backend.downloadRequest(item)
                                runCatching {
                                    container.offline.download(item.id, item.title, url, headers, container.http) { fraction ->
                                        download = "Saving ${(fraction * 100).toInt()}%"
                                    }
                                }.onSuccess { download = null }
                                    .onFailure { download = explain(it) }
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
                PosterRow("Episodes", episodes, container, vault.preview) { episode ->
                    navigator.push(Route.Detail(episode.id))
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
    var guide by remember { mutableStateOf<GuideSnapshot?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(preview) {
        runCatching { if (preview) previewGuide(settings) else container.backend.guide() }
            .onSuccess { guide = it }
            .onFailure { error = explain(it) }
    }
    val snapshot = guide
    if (snapshot == null) {
        StatusLine(error ?: "waiting on the guide")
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
    var channels by remember { mutableStateOf<List<RetroChannel>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var index by remember { mutableStateOf(0) }
    val buffer = remember { TeletextBuffer() }
    var typed by remember { mutableStateOf("") }
    LaunchedEffect(preview) {
        runCatching { if (preview) previewRetro(settings) else container.backend.retro() }
            .onSuccess { channels = it }
            .onFailure { error = explain(it) }
    }
    if (channels.isEmpty()) {
        StatusLine(error ?: "building the channels")
        return
    }
    val channel = channels[index.coerceIn(channels.indices)]
    val slot = VirtualBroadcast.onAir(channel.items, System.currentTimeMillis(), NetSkyInfo.BROADCAST_ORIGIN_MS)
    val color = teletext(channel.color)
    Column(Modifier.fillMaxSize().background(Color.Black).padding(28.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("P${channel.page}", color = color, fontFamily = FontFamily.Monospace, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("NETSKY RETRO", color = Color(0xFFFFFF55), fontFamily = FontFamily.Monospace, fontSize = 22.sp)
            Text(if (typed.isEmpty()) "---" else typed.padEnd(3, '-'), color = color, fontFamily = FontFamily.Monospace, fontSize = 28.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text(channel.name.uppercase(), color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 40.sp, fontWeight = FontWeight.Bold)
        Text(channel.tagline, color = color, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(20.dp))
        Text(slot?.item?.title ?: "HOLDING SLIDE", color = Color(0xFF55FF55), fontFamily = FontFamily.Monospace, fontSize = 32.sp)
        Text(slot?.item?.overview.orEmpty().take(220), color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 16.sp)
        Spacer(Modifier.weight(1f))
        val scope = rememberCoroutineScope()
        var burst by remember { mutableStateOf<WhooshBurst?>(null) }
        var whoosh by remember { mutableStateOf<String?>(null) }
        if (whoosh != null) {
            Text(whoosh.orEmpty(), color = Color(0xFFFFFF55), fontFamily = FontFamily.Monospace, fontSize = 22.sp)
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("whoosh −") {
                val nextBurst = Whoosh.burst(burst, -1, System.currentTimeMillis())
                burst = nextBurst
                whoosh = "◀  whoosh  ${nextBurst.steps}"
                var number = channel.number
                var landed = channel
                repeat(nextBurst.steps) {
                    val step = RetroPlanner.zap(channels, number, -1) ?: return@repeat
                    landed = step
                    number = step.number
                }
                index = channels.indexOf(landed).coerceAtLeast(0)
            }
            Pill("whoosh +") {
                val nextBurst = Whoosh.burst(burst, 1, System.currentTimeMillis())
                burst = nextBurst
                whoosh = "▶  whoosh  ${nextBurst.steps}"
                var number = channel.number
                var landed = channel
                repeat(nextBurst.steps) {
                    val step = RetroPlanner.zap(channels, number, 1) ?: return@repeat
                    landed = step
                    number = step.number
                }
                index = channels.indexOf(landed).coerceAtLeast(0)
            }
            if (!preview && slot != null) {
                Pill("watch") {
                    val onAir = slot
                    scope.launch {
                        playAndOpen(container, navigator, container.backend.openItem(onAir.item, onAir.offsetMs))
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        listOf(listOf(1, 2, 3, 4, 5), listOf(6, 7, 8, 9, 0)).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                row.forEach { digit ->
                    Pill(digit.toString()) {
                        val page = buffer.push(digit)
                        typed = buffer.partial().ifEmpty { page?.toString().orEmpty() }
                        if (page != null && TeletextPages.isValid(page)) {
                            val found = RetroPlanner.byPage(channels, page)
                            if (found != null) index = channels.indexOf(found)
                            typed = ""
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
        item {
            Pill("max stream ${settings.playback.maxBitrateMbps} Mbps") {
                scope.launch {
                    container.settings.update { current ->
                        val steps = listOf(4, 8, 20, 40, 80)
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
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
            .build()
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
        if (spec.directPlay && spec.startMs > 0) player.seekTo(spec.startMs)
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
    var audioLabel by remember(spec.url) { mutableStateOf<String?>(null) }
    var tracksOpen by remember(spec.url) { mutableStateOf(false) }
    var speed by remember(spec.url) { mutableStateOf(1f) }
    var burst by remember { mutableStateOf<WhooshBurst?>(null) }
    var whoosh by remember { mutableStateOf<String?>(null) }
    fun whoosh(direction: Int) {
        val live = spec.kind == tv.netsky.core.model.PlayKind.LIVE
        val stops = container.playback.liveStops
        if (live && stops.size > 1) {
            val index = stops.indexOfFirst { it.id == spec.channelId }.let { if (it < 0) 0 else it }
            val nextStop = stops[Whoosh.neighbor(index, stops.size, direction)]
            whoosh = if (direction < 0) "◀  ${nextStop.name}" else "▶  ${nextStop.name}"
            container.playback.play(container.backend.livePlay(nextStop.id, nextStop.name, nextStop.programme))
            return
        }
        val next = Whoosh.burst(burst, direction, System.currentTimeMillis())
        burst = next
        val duration = runCatching { player.duration }.getOrDefault(0L).takeIf { it > 0 } ?: Long.MAX_VALUE
        val position = runCatching { player.currentPosition }.getOrDefault(0L)
        player.seekTo((position + next.skipMs).coerceIn(0L, duration))
        whoosh = Whoosh.label(next)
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
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        whoosh(-1)
                        true
                    }
                    Key.DirectionRight -> {
                        whoosh(1)
                        true
                    }
                    else -> false
                }
            },
    ) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = true
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        Column(Modifier.align(Alignment.TopStart).padding(20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton("Close") { navigator.back() }
                ActionButton("Whoosh back") { whoosh(-1) }
                ActionButton("Whoosh on") { whoosh(1) }
                ActionButton(if (tracksOpen) "Hide tracks" else "Audio and subtitles") { tracksOpen = !tracksOpen }
                listOf(1f, 1.25f, 1.5f).forEach { rate ->
                    ActionButton(if (rate == 1f) "1×" else "${rate}×", primary = speed == rate) {
                        speed = rate
                        player.setPlaybackSpeed(rate)
                    }
                }
            }
            if (tracksOpen) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    spec.audio.forEach { track ->
                        ActionButton(if (audioLabel == track.label) track.label else track.label) {
                            player.trackSelectionParameters = player.trackSelectionParameters
                                .buildUpon()
                                .setPreferredAudioLanguage(track.language)
                                .build()
                            audioLabel = track.label
                        }
                    }
                    ActionButton(if (caption == null) "Subtitles off" else "Subtitles off") {
                        player.trackSelectionParameters = player.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()
                        caption = null
                    }
                    spec.subtitles.forEach { track ->
                        ActionButton(track.label) {
                            player.trackSelectionParameters = player.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setPreferredTextLanguage(track.language)
                                .build()
                            caption = track.label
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

private fun teletext(color: TeletextColor): Color = when (color) {
    TeletextColor.YELLOW -> Color(0xFFFFFF55)
    TeletextColor.CYAN -> Color(0xFF55FFFF)
    TeletextColor.GREEN -> Color(0xFF55FF55)
    TeletextColor.MAGENTA -> Color(0xFFFF55FF)
    TeletextColor.WHITE -> Color.White
    TeletextColor.RED -> Color(0xFFFF5555)
    TeletextColor.BLUE -> Color(0xFF5555FF)
}
