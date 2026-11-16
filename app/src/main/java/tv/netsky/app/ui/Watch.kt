package tv.netsky.app.ui

import android.view.ViewGroup
import androidx.compose.foundation.background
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
import kotlinx.coroutines.launch
import tv.netsky.app.AppContainer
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
            val hero = snapshot.rows.firstOrNull()?.items?.firstOrNull()
            if (hero != null) Hero(container, hero, preview) { navigator.push(Route.Detail(hero.id)) }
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
            PosterRow(row.title, row.items, container, preview) { navigator.push(Route.Detail(it.id)) }
        }
    }
}

@Composable
private fun Hero(container: AppContainer, item: MediaItem, preview: Boolean, onOpen: () -> Unit) {
    val urls = if (preview) emptyList() else container.backend.backdropUrls(item)
    Box(Modifier.fillMaxWidth().height(360.dp).padding(horizontal = 36.dp)) {
        ServerImage(urls, item.artworkSeed, item.title, Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)))
        Column(Modifier.align(Alignment.BottomStart).padding(28.dp)) {
            Text(item.title, color = Mist, fontSize = 42.sp, fontWeight = FontWeight.Black)
            Text(item.overview.orEmpty().take(160), color = Mist.copy(alpha = 0.85f), fontSize = 16.sp)
            Spacer(Modifier.height(12.dp))
            Pill("open") { onOpen() }
        }
    }
}

@Composable
private fun PosterRow(
    title: String,
    items: List<MediaItem>,
    container: AppContainer,
    preview: Boolean,
    onOpen: (MediaItem) -> Unit,
) {
    Column(Modifier.padding(start = 36.dp)) {
        Text(title, color = Mist, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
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
    val item = container.cache.get(itemId) ?: if (vault.preview) ShowcaseCatalog.item(itemId) else null
    if (item == null) {
        StatusLine("that title wandered off")
        return
    }
    var episodes by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    LaunchedEffect(item.id) {
        if (item.type == MediaType.SERIES) {
            episodes = runCatching {
                if (vault.preview) ShowcaseCatalog.episodesOf(item.id) else container.backend.episodes(item.id)
            }.getOrDefault(emptyList())
            container.cache.remember(episodes)
        }
    }
    val urls = if (vault.preview) emptyList() else container.backend.backdropUrls(item)
    Box(Modifier.fillMaxSize().background(Ink)) {
        ServerImage(urls, item.artworkSeed, item.title, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Ink.copy(alpha = 0.55f)))
        Column(Modifier.padding(48.dp).fillMaxHeight(), verticalArrangement = Arrangement.Bottom) {
            if (vault.preview) Text("PREVIEW  ·  art is a plate, not a poster", color = Gold, fontFamily = FontFamily.Monospace)
            Text(item.title, color = Mist, fontSize = 52.sp, fontWeight = FontWeight.Black)
            val meta = listOfNotNull(
                item.year?.toString(),
                item.runtimeMs?.let { Durations.format(it) }?.takeIf { it.isNotEmpty() },
                Ratings.format(item.communityRating),
                item.officialRating,
            ).joinToString("   ")
            if (meta.isNotBlank()) Text(meta, color = Sky, fontFamily = FontFamily.Monospace)
            Text(item.overview.orEmpty(), color = Mist, modifier = Modifier.padding(top = 12.dp, bottom = 18.dp).fillMaxWidth(0.62f))
            Row {
                if (item.type != MediaType.SERIES) {
                    Pill("play") {
                        if (vault.preview) return@Pill
                        playAndOpen(container, navigator, container.backend.jellyfinPlay(item, item.resumePositionMs ?: 0L))
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Pill("back") { navigator.back() }
            }
            if (episodes.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                PosterRow("Episodes", episodes, container, vault.preview) { episode ->
                    if (!vault.preview) {
                        playAndOpen(container, navigator, container.backend.jellyfinPlay(episode, episode.resumePositionMs ?: 0L))
                    }
                }
            }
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
            }, modifier = Modifier.fillMaxWidth().height(86.dp)) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    val icons = if (preview || !settings.live.showLogos) {
                        emptyList()
                    } else {
                        Pictures.channelIcons(
                            container.session.vault.value.tvheadend?.baseUrl.orEmpty(),
                            lane.channel,
                            settings.live.freeLogoBaseUrl,
                        )
                    }
                    Box(Modifier.width(72.dp).height(54.dp)) {
                        ServerImage(icons, lane.channel.name.hashCode(), lane.channel.name, Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.width(16.dp))
                    if (settings.live.showChannelNumbers) {
                        Text(lane.channel.numberLabel, color = Sky, fontFamily = FontFamily.Monospace, fontSize = 20.sp)
                        Spacer(Modifier.width(14.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(lane.channel.name, color = Mist, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text(pair.now?.title ?: "Off air", color = Dim, fontSize = 15.sp)
                    }
                    Text(
                        pair.now?.let {
                            Clocks.formatRange(
                                it.startEpochSec,
                                it.endEpochSec,
                                settings.hour12,
                                java.util.TimeZone.getDefault().rawOffset / 1000,
                            )
                        } ?: "",
                        color = Gold,
                        fontFamily = FontFamily.Monospace,
                    )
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
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("zap +") {
                RetroPlanner.zap(channels, channel.number, 1)?.let { next -> index = channels.indexOf(next) }
            }
            Pill("zap -") {
                RetroPlanner.zap(channels, channel.number, -1)?.let { next -> index = channels.indexOf(next) }
            }
            (0..9).forEach { digit ->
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
            if (!preview && slot != null) {
                Pill("watch") {
                    playAndOpen(container, navigator, container.backend.jellyfinPlay(slot.item, slot.offsetMs))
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
    val player = remember(spec.url) {
        val dataSource = OkHttpDataSource.Factory(container.http).setDefaultRequestProperties(spec.headers)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
            .build()
    }
    DisposableEffect(player, spec.url) {
        player.setMediaItem(ExoItem.fromUri(spec.url))
        player.prepare()
        player.playWhenReady = true
        onDispose { player.release() }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = false
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(28.dp)) {
            Text(spec.title, color = Mist, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            spec.subtitle?.let { Text(it, color = Dim) }
            Spacer(Modifier.height(8.dp))
            Pill("close") { navigator.back() }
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
