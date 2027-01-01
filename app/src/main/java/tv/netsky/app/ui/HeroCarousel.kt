package tv.netsky.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import tv.netsky.app.AppContainer
import tv.netsky.core.catalog.HeroSlide
import tv.netsky.core.catalog.HeroSlideKind
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.text.Durations
import kotlin.math.absoluteValue

private const val AUTO_MS = 8_000L
private const val PAUSE_MS = 15_000L

@Composable
fun HeroCarousel(
    slides: List<HeroSlide>,
    container: AppContainer,
    navigator: Navigator,
    preview: Boolean,
    slideIndex: Int,
    onSlideIndexChange: (Int) -> Unit,
    onOpenDetail: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (slides.isEmpty()) return
    val wide = LocalConfiguration.current.screenWidthDp >= 720
    val bannerHeight = if (wide) 340.dp else 280.dp
    var index by remember(slides) { mutableIntStateOf(slideIndex.coerceIn(0, slides.lastIndex)) }
    LaunchedEffect(slideIndex) {
        if (slideIndex in slides.indices) index = slideIndex
    }
    LaunchedEffect(index) { onSlideIndexChange(index) }
    var heroFocused by remember { mutableStateOf(false) }
    var pauseUntil by remember { mutableLongStateOf(0L) }
    val playRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    fun bumpPause() {
        pauseUntil = System.currentTimeMillis() + PAUSE_MS
    }

    fun step(delta: Int) {
        if (slides.isEmpty()) return
        index = (index + delta).mod(slides.size)
        bumpPause()
    }

    LaunchedEffect(slides.size, heroFocused, pauseUntil) {
        while (true) {
            delay(500)
            val now = System.currentTimeMillis()
            if (!heroFocused && now >= pauseUntil) {
                delay(AUTO_MS)
                if (!heroFocused && System.currentTimeMillis() >= pauseUntil) {
                    index = (index + 1).mod(slides.size)
                }
            }
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(bannerHeight)
            .focusable()
            .onFocusChanged { heroFocused = it.hasFocus }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        step(-1)
                        true
                    }
                    Key.DirectionRight -> {
                        step(1)
                        true
                    }
                    else -> false
                }
            }
            .pointerInput(slides.size) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragEnd = {
                        when {
                            total > 48f -> step(-1)
                            total < -48f -> step(1)
                        }
                        total = 0f
                    },
                    onDragCancel = { total = 0f },
                    onHorizontalDrag = { _, drag -> total += drag },
                )
            },
    ) {
        Crossfade(targetState = index, animationSpec = tween(450), label = "hero") { page ->
            val slide = slides[page]
            HeroSlideView(slide, container, preview, wide)
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Ink.copy(alpha = 0.85f))))
                .padding(horizontal = if (wide) 48.dp else 16.dp, vertical = if (wide) 24.dp else 16.dp),
        ) {
            val slide = slides[index]
            HeroCopy(slide, wide)
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val resume = slide.item.resumePositionMs ?: 0L
                ActionButton(
                    if (resume > 15_000) "Resume" else "Play",
                    primary = true,
                    modifier = Modifier.focusRequester(playRequester),
                ) {
                    if (preview) onOpenDetail(slide.item)
                    else scope.openAndPlay(container, navigator) {
                        container.backend.openItem(slide.item, if (resume > 15_000) resume else 0L)
                    }
                }
                ActionButton("More info") { onOpenDetail(slide.item) }
            }
            if (slide.kind == HeroSlideKind.CONTINUE && (slide.item.resumePositionMs ?: 0L) > 15_000) {
                val runtime = slide.item.runtimeMs ?: return@Column
                val frac = ((slide.item.resumePositionMs ?: 0L).toFloat() / runtime).coerceIn(0.05f, 1f)
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth(0.55f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f))) {
                    Box(Modifier.fillMaxWidth(frac).height(4.dp).background(FocusRing))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                slides.indices.forEach { dot ->
                    val on = dot == index
                    Box(
                        Modifier
                            .size(if (on) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (on) Color.White else Color.White.copy(alpha = 0.35f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSlideView(slide: HeroSlide, container: AppContainer, preview: Boolean, wide: Boolean) {
    val item = slide.item
    val show = item.type == MediaType.EPISODE
    val urls = when {
        preview -> emptyList()
        show -> container.backend.showBackdropUrls(item)
        else -> container.backend.backdropUrls(item)
    }
    Box(Modifier.fillMaxSize()) {
        ServerImage(urls, item.artworkSeed, item.title, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Ink.copy(alpha = 0.15f), Ink.copy(alpha = 0.55f))),
            ),
        )
        val logos = if (preview) emptyList() else container.backend.logoUrls(item)
        if (logos.isNotEmpty()) {
            ServerImage(
                logos,
                item.artworkSeed,
                item.title,
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = if (wide) 48.dp else 16.dp, top = if (wide) 28.dp else 18.dp)
                    .height(if (wide) 72.dp else 52.dp)
                    .width(if (wide) 280.dp else 200.dp),
            )
        }
    }
}

@Composable
private fun HeroCopy(slide: HeroSlide, wide: Boolean) {
    val item = slide.item
    val headline = if (item.type == MediaType.EPISODE) item.seriesName ?: item.title else item.title
    val eyebrow = when (slide.kind) {
        HeroSlideKind.CONTINUE -> "Continue Watching"
        HeroSlideKind.BECAUSE_YOU_WATCHED -> slide.becauseOfTitle?.let { "Because you watched $it" } ?: "Recommended for you"
        HeroSlideKind.NEWLY_ADDED -> "Newly added"
    }
    Text(eyebrow, color = Dim, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    Text(headline, color = Mist, fontSize = if (wide) 40.sp else 28.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (item.type == MediaType.EPISODE) {
        Text(episodeCaption(item), color = Dim, fontSize = 14.sp, maxLines = 1)
    }
    val runtime = item.runtimeMs?.let { Durations.format(it) }
    val meta = listOfNotNull(runtime).joinToString("  ·  ")
    if (meta.isNotBlank()) Text(meta, color = Dim, fontSize = 13.sp)
    Text(
        item.overview.orEmpty().take(if (wide) 140 else 90),
        color = Mist.copy(alpha = 0.9f),
        fontSize = 15.sp,
        lineHeight = 21.sp,
        maxLines = if (wide) 2 else 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 6.dp),
    )
}