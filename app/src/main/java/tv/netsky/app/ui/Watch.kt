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
import androidx.compose.ui.graphics.Color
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
import tv.netsky.core.catalog.Christmas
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
    Column(Modifier.fillMaxSize().background(Ink)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("NET", color = Mist, fontWeight = FontWeight.Black, fontSize = 28.sp)
            Text("SKY", color = Sky, fontWeight = FontWeight.Black, fontSize = 28.sp)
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
            val hero = snapshot.rows.firstOrNull { it.id != "christmas" }?.items?.firstOrNull()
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
            PosterRow(row.title, row.items, container, preview, onTitle = {
                if (!preview && (row.id == "christmas" || row.id.startsWith("genre-"))) {
                    navigator.push(Route.Collection(row.title))
                }
            }) { navigator.push(Route.Detail(it.id)) }
        }
    }
}

@Composable
private fun Hero(container: AppContainer, navigator: Navigator, item: MediaItem, preview: Boolean) {
    val scope = rememberCoroutineScope()
    val urls = if (preview) emptyList() else container.backend.backdropUrls(item)
    val resume = item.resumePositionMs ?: 0L
    val festive = Christmas.inSeason(java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1)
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
            if (festive) Text("DECEMBER", color = Gold, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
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
    onTitle: () -> Unit = {},
    onOpen: (MediaItem) -> Unit,
) {
    val festive = title == "Christmas"
    Column(Modifier.padding(start = 36.dp)) {
        Text(
            if (festive) "Christmas  ·  shows and films" else title,
            color = if (festive) Gold else Mist,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable { onTitle() },
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(items, key = { it.id }) { item ->
                FocusCard(onClick = { onOpen(item) }, modifier = Modifier.width(168.dp).height(252.dp)) {
                    val urls = if (preview) emptyList() else container.backend.posterUrls(item)
                    ServerImage(urls, item.artworkSeed, item.title, Modifier.fillMaxSize())
                    Text(
                        item.title,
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

@Composable
fun DetailScreen(container: AppContainer, navigator: Navigator, itemId: String) {
    val vault by container.session.vault.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val item = container.cache.get(itemId) ?: if (vault.preview) ShowcaseCatalog.item(itemId) else null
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
    LaunchedEffect(name) {
        runCatching {
            if (vault.preview) emptyList() else container.backend.collection(name)
        }.onSuccess {
            items = if (name.equals("Christmas", ignoreCase = true)) it.filter { item -> Christmas.matches(item) } else it
            container.cache.remember(items)
        }.onFailure { error = explain(it) }
    }
    Column(Modifier.fillMaxSize().background(Ink).padding(28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ActionButton("Back") { navigator.back() }
            Spacer(Modifier.width(16.dp))
            Text(
                if (name.equals("Christmas", ignoreCase = true)) "Christmas shows and films" else name,
                color = if (name.equals("Christmas", ignoreCase = true)) Gold else Mist,
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
            )
        }
        if (items.isEmpty()) {
            StatusLine(error ?: "fetching $name")
        } else {
            PosterRow(name, items, container, vault.preview) { navigator.push(Route.Detail(it.id)) }
        }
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("zap −") {
                RetroPlanner.zap(channels, channel.number, -1)?.let { next -> index = channels.indexOf(next) }
            }
            Pill("zap +") {
                RetroPlanner.zap(channels, channel.number, 1)?.let { next -> index = channels.indexOf(next) }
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
    Box(Modifier.fillMaxSize().background(Color.Black)) {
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
            ActionButton("Close") { navigator.back() }
            if (spec.subtitles.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton(if (caption == null) "Subtitles off" else "Subtitles") {
                        player.trackSelectionParameters = player.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()
                        caption = null
                    }
                    spec.subtitles.take(4).forEach { track ->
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
