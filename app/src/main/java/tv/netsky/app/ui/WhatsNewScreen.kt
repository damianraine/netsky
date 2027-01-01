package tv.netsky.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import tv.netsky.app.AppContainer
import tv.netsky.core.whatsnew.LibraryMatcher
import tv.netsky.core.whatsnew.PreviewCastMember
import tv.netsky.core.whatsnew.PreviewDetail
import tv.netsky.core.whatsnew.PreviewItem
import tv.netsky.core.whatsnew.PreviewKind
import tv.netsky.core.whatsnew.TmdbUrls
import tv.netsky.core.whatsnew.TvmazeParser
import tv.netsky.core.whatsnew.WishlistEntry

@Composable
fun WhatsNewScreen(container: AppContainer, navigator: Navigator) {
    val snapshot by container.whatsNew.snapshot.collectAsStateWithLifecycle()
    val loading by container.whatsNew.loading.collectAsStateWithLifecycle()
    var onlyMissing by remember { mutableStateOf(true) }
    val movies by container.catalog.movies.collectAsStateWithLifecycle()
    val shows by container.catalog.shows.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        navigator.sectionAtRoot = true
        navigator.subBackHandler = null
        container.whatsNew.warm()
        container.catalog.onTrigger(tv.netsky.app.data.CatalogHub.Trigger.SECTION_WHATS_NEW)
    }
    LaunchedEffect(movies, shows) {
        container.whatsNew.refresh(force = false)
    }
    val wishlistItems = container.wishlist.all().map { entry ->
        snapshot?.rows?.flatMap { it.items }?.find { it.tmdbId == entry.tmdbId && it.kind == entry.kind }
            ?: PreviewItem(entry.kind, entry.tmdbId, title = entry.title, year = entry.year, posterPath = entry.posterPath)
    }
    if (snapshot == null && loading) {
        StatusLine("Loading what's new")
        return
    }
    val snap = snapshot ?: return
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Column(Modifier.padding(start = 36.dp, top = 12.dp, end = 24.dp)) {
                Text("What's New", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black)
                Text("Films and TV not on your server yet — or recently out.", color = Dim, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
                snap.note?.let {
                    Text(it, color = Mist, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp).fillMaxWidth(0.9f))
                }
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip("Not in library", selected = onlyMissing) { onlyMissing = true }
                    Spacer(Modifier.width(10.dp))
                    FilterChip("Everything", selected = !onlyMissing) { onlyMissing = false }
                }
            }
        }
        if (wishlistItems.isNotEmpty()) {
            item {
                PreviewItemRow("My wishlist", wishlistItems, onlyMissing = false, onOpen = { openPreview(navigator, it) })
            }
        }
        items(snap.rows, key = { it.id }) { row ->
            val items = LibraryMatcher.sortNotInLibraryFirst(row.items, onlyMissing)
            if (items.isEmpty()) return@items
            PreviewItemRow(row.title, items, onlyMissing, onOpen = { openPreview(navigator, it) })
        }
    }
}

private fun openPreview(navigator: Navigator, item: PreviewItem) {
    val id = item.tmdbId
    if (id != null) {
        navigator.push(Route.WhatsNewDetail(item.kind, id, item.title))
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FocusCard(
        onClick = onClick,
        modifier = Modifier.height(44.dp),
        shape = RoundedCornerShape(999.dp),
    ) {
        Box(
            Modifier
                .background(if (selected) FocusRing.copy(alpha = 0.25f) else Color.Transparent)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

@Composable
private fun PreviewItemRow(
    title: String,
    items: List<PreviewItem>,
    onlyMissing: Boolean,
    onOpen: (PreviewItem) -> Unit,
) {
    Column(Modifier.padding(start = 36.dp, top = 8.dp)) {
        Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items, key = { it.stableId }) { item ->
                PreviewCard(item, onClick = { onOpen(item) })
            }
        }
    }
}

@Composable
private fun PreviewCard(item: PreviewItem, onClick: () -> Unit) {
    val touch = (LocalConfiguration.current.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK) !=
        android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
    val minHeight = if (touch) 200.dp else 200.dp
    Column(Modifier.width(136.dp)) {
        FocusCard(onClick = onClick, modifier = Modifier.fillMaxWidth().height(minHeight), shape = RoundedCornerShape(4.dp)) {
            val url = posterUrl(item)
            AsyncImage(
                model = url,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            val badge = if (item.inLibrary) "In library" else "Not in library"
            Text(
                badge,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
        Text(item.title, color = Color.White, fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
        item.releaseLabel?.let {
            Text(it, color = Dim, fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
fun WhatsNewDetailScreen(
    container: AppContainer,
    navigator: Navigator,
    kind: PreviewKind,
    tmdbId: Int,
    titleHint: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val movies by container.catalog.movies.collectAsStateWithLifecycle()
    val shows by container.catalog.shows.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    var detail by remember(tmdbId, kind) { mutableStateOf<PreviewDetail?>(null) }
    var wishlisted by remember(tmdbId, kind) {
        mutableStateOf(container.wishlist.contains(kind, tmdbId))
    }
    var requestNote by remember { mutableStateOf<String?>(null) }
    var requestStatus by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        navigator.sectionAtRoot = false
        navigator.subBackHandler = {
            navigator.back()
            true
        }
    }
    val seedItem = remember(kind, tmdbId, titleHint) {
        PreviewItem(kind, tmdbId, title = titleHint.ifBlank { "…" })
    }
    LaunchedEffect(tmdbId, kind, movies, shows) {
        detail = container.whatsNew.loadDetail(seedItem, movies, shows)
        if (settings.whatsNew.jellyseerrUrl.isNotBlank() && settings.whatsNew.jellyseerrApiKey.isNotBlank()) {
            requestStatus = container.whatsNew.requestStatus(kind == PreviewKind.MOVIE, tmdbId)
        }
    }
    val d = detail
    if (d == null) {
        StatusLine("Loading preview")
        return
    }
    val item = d.item
    val wide = LocalConfiguration.current.screenWidthDp >= 720
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Box(Modifier.fillMaxWidth().height(if (wide) 320.dp else 220.dp)) {
                val backdrop = backdropUrl(item)
                AsyncImage(backdrop, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Ink))),
                )
                Row(Modifier.align(Alignment.BottomStart).padding(36.dp)) {
                    AsyncImage(
                        posterUrl(item),
                        null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(120.dp).height(180.dp).clip(RoundedCornerShape(6.dp)),
                    )
                    Column(Modifier.padding(start = 20.dp).weight(1f)) {
                        Text(item.title, color = Color.White, fontSize = if (wide) 34.sp else 26.sp, fontWeight = FontWeight.Black)
                        val meta = listOfNotNull(item.year?.toString(), d.releaseLabel, d.runtimeMinutes?.let { "${it} min" }, d.seasonCount?.let { "$it seasons" })
                            .joinToString(" · ")
                        if (meta.isNotBlank()) Text(meta, color = Mist, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                        if (d.genres.isNotEmpty()) Text(d.genres.joinToString(", "), color = Dim, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                        d.rating?.let {
                            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Star, null, tint = Gold, modifier = Modifier.size(18.dp))
                                Text(String.format("%.1f", it), color = Mist, fontSize = 15.sp, modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                        Text(
                            if (item.inLibrary) "In your library" else "Not in library",
                            color = if (item.inLibrary) Gold else Ember,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 36.dp, vertical = 16.dp)) {
                d.overview?.let {
                    Text(it, color = Mist, fontSize = 16.sp, lineHeight = 24.sp, modifier = Modifier.padding(bottom = 14.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val libraryId = item.libraryItemId
                    if (item.inLibrary && libraryId != null) {
                        ActionButton("Play / open in library") {
                            navigator.push(Route.Detail(libraryId))
                        }
                    }
                    d.youtubeTrailerKey?.let { key ->
                        ActionButton("Watch trailer") {
                            openYoutube(context, key)
                        }
                    }
                    if (item.tmdbId != null) {
                        val onWish = wishlisted
                        ActionButton(if (onWish) "On wishlist" else "Add to wishlist") {
                            val entry = WishlistEntry(item.kind, item.tmdbId!!, item.title, item.posterPath, item.year)
                            wishlisted = container.wishlist.toggle(entry)
                        }
                    }
                    val seerr = settings.whatsNew
                    if (!item.inLibrary && item.tmdbId != null && seerr.jellyseerrUrl.isNotBlank() && seerr.jellyseerrApiKey.isNotBlank()) {
                        ActionButton("Request") {
                            scope.launch {
                                val result = container.whatsNew.submitRequest(item.kind == PreviewKind.MOVIE, item.tmdbId!!)
                                requestNote = result.message ?: result.statusLabel
                                requestStatus = container.whatsNew.requestStatus(item.kind == PreviewKind.MOVIE, item.tmdbId!!)
                            }
                        }
                    }
                }
                requestStatus?.let {
                    Text("Request status: $it", color = Dim, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                }
                requestNote?.let {
                    Text(it, color = Mist, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                }
                if (d.cast.isNotEmpty()) {
                    Text("Cast", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 10.dp))
                    CastRow(d.cast)
                }
            }
        }
    }
}

@Composable
private fun CastRow(cast: List<PreviewCastMember>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.height(164.dp)) {
        items(cast, key = { it.name + (it.role ?: "") }) { person ->
            FocusCard(onClick = {}, modifier = Modifier.width(96.dp), shape = CircleShape) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(
                        TmdbUrls.profileUrl(person.profilePath),
                        person.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(78.dp).clip(CircleShape),
                    )
                    Text(person.name, color = Mist, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                    person.role?.let { Text(it, color = Dim, fontSize = 11.sp, maxLines = 1) }
                }
            }
        }
    }
}

private fun posterUrl(item: PreviewItem): String? {
    TvmazeParser.tvmazeImageUrl(item.posterPath)?.let { return it }
    return TmdbUrls.posterUrl(item.posterPath)
}

private fun backdropUrl(item: PreviewItem): String? {
    TvmazeParser.tvmazeImageUrl(item.backdropPath)?.let { return it }
    return TmdbUrls.backdropUrl(item.backdropPath ?: item.posterPath)
}

private fun openYoutube(context: android.content.Context, key: String) {
    val app = Uri.parse("vnd.youtube:$key")
    val web = Uri.parse("https://www.youtube.com/watch?v=$key")
    val intent = Intent(Intent.ACTION_VIEW, app).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (intent.resolveActivity(context.packageManager) != null) {
        context.startActivity(intent)
    } else {
        context.startActivity(Intent(Intent.ACTION_VIEW, web).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}