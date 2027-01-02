package tv.netsky.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Surfing
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.border
import tv.netsky.core.ui.DeviceFormFactor

data class NavEntry(
    val label: String,
    val icon: ImageVector,
    val section: Section? = null,
    val search: Boolean = false,
)

private val NAV_ENTRIES = listOf(
    NavEntry("Home", Icons.Filled.Home, Section.HOME),
    NavEntry("Movies", Icons.Filled.Movie, Section.MOVIES),
    NavEntry("Shows", Icons.Filled.Tv, Section.SHOWS),
    NavEntry("What's New", Icons.Filled.NewReleases, Section.WHATS_NEW),
    NavEntry("My List", Icons.AutoMirrored.Filled.List, Section.LIST),
    NavEntry("Live", Icons.Filled.LiveTv, Section.LIVE),
    NavEntry("Surf", Icons.Filled.Surfing, Section.RETRO),
    NavEntry("Search", Icons.Filled.Search, search = true),
    NavEntry("Settings", Icons.Filled.Settings, Section.SETTINGS),
)

val SideRailWidth = 56.dp
private val DrawerWidth = 268.dp

/** TV: move focus to the side rail; pass a lambda to restore content focus on Right. */
typealias EnterSideRail = (restoreContent: () -> Unit) -> Unit

/** TV: request focus on the persistent icon rail (D-pad Left from content). */
val LocalEnterSideRail = compositionLocalOf<EnterSideRail> { { _ -> } }

/** Touch phones and tablets: hamburger + drawer. Fire TV and leanback keep the icon rail. */
@Composable
fun rememberTouchLayout(): Boolean {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val pm = context.packageManager
    val touchscreen = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    val television = televisionFeatures(pm, config)
    return DeviceFormFactor.useTouchNavigation(touchscreen, television)
}

@Composable
fun SideNavShell(
    navigator: Navigator,
    current: Section,
    wide: Boolean,
    touchLayout: Boolean,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    onSearch: () -> Unit,
    onSection: (Section) -> Unit,
    content: @Composable () -> Unit,
) {
    val landscapeTablet = wide && LocalConfiguration.current.screenHeightDp < LocalConfiguration.current.screenWidthDp
    val persistentRail = landscapeTablet && !touchLayout
    val density = LocalDensity.current
    val edgeWidthPx = with(density) { 28.dp.toPx() }
    val drawerFocus = rememberDrawerSectionFocus(current, menuOpen, enabled = touchLayout || (!touchLayout && menuOpen))
    val railFocusRequesters = remember { List(NAV_ENTRIES.size) { FocusRequester() } }
    val railFocusState = rememberTvRailFocusState()
    var pendingRailFocus by remember { mutableIntStateOf(-1) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val enterSideRail: EnterSideRail = remember(current, railFocusRequesters, railFocusState, focusManager) {
        { restoreContent ->
            railFocusState.restoreContentFocus = restoreContent
            railFocusState.railFocusEnabled = true
            railFocusState.railFocused = true
            val idx = NAV_ENTRIES.indexOfFirst { it.section == current }.takeIf { it >= 0 }
                ?: NAV_ENTRIES.indexOfFirst { it.section == Section.HOME }
            pendingRailFocus = idx
        }
    }
    SideEffect {
        if (railFocusState.railFocusEnabled && pendingRailFocus >= 0) {
            val idx = pendingRailFocus
            if (runCatching { railFocusRequesters[idx].requestFocus() }.isSuccess) {
                pendingRailFocus = -1
            }
        }
    }
    androidx.compose.runtime.LaunchedEffect(railFocusState.railFocusEnabled, pendingRailFocus) {
        if (!railFocusState.railFocusEnabled || pendingRailFocus < 0) return@LaunchedEffect
        repeat(12) {
            if (pendingRailFocus < 0) return@LaunchedEffect
            if (runCatching { railFocusRequesters[pendingRailFocus].requestFocus() }.isSuccess) {
                pendingRailFocus = -1
                return@LaunchedEffect
            }
            kotlinx.coroutines.delay(32)
        }
    }
    androidx.compose.runtime.LaunchedEffect(enterSideRail) {
        navigator.leanbackEnterRail = if (!touchLayout) {{ enterSideRail({}) }} else {{}}
        navigator.leanbackRailFocused = if (!touchLayout) {{ railFocusState.railFocused }} else {{ false }}
    }
    Box(
        Modifier
            .fillMaxSize()
            .then(
                if (touchLayout && !menuOpen) {
                    Modifier.pointerInput(Unit) {
                        var fromEdge = false
                        detectHorizontalDragGestures(
                            onDragStart = { offset -> fromEdge = offset.x <= edgeWidthPx },
                            onDragEnd = { fromEdge = false },
                            onDragCancel = { fromEdge = false },
                            onHorizontalDrag = { _, drag ->
                                if (fromEdge && drag > 36f) {
                                    onMenuOpenChange(true)
                                    fromEdge = false
                                }
                            },
                        )
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        CompositionLocalProvider(
            LocalEnterSideRail provides enterSideRail,
            LocalTvRailFocused provides railFocusState.railFocused,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (persistentRail || (!touchLayout && !menuOpen)) {
                            if (!touchLayout) TvLayout.contentInsetStart else SideRailWidth
                        } else {
                            0.dp
                        },
                    )
                    .tvContentSafeArea(enabled = !touchLayout)
                    .then(if (!touchLayout) Modifier.tvContentFocusClearsRail(railFocusState) else Modifier),
            ) {
                content()
            }
        }
        if (touchLayout && !menuOpen) {
            MenuTap(
                open = menuOpen,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .zIndex(2f)
                    .statusBarsPadding()
                    .padding(start = 8.dp, top = 6.dp),
                onClick = { onMenuOpenChange(true) },
            )
        }
        if (!touchLayout) {
            SideRail(
                current = current,
                expanded = menuOpen,
                railFocusRequesters = railFocusRequesters,
                railFocusState = railFocusState,
                railFocusScope = scope,
                onOpenMenu = { onMenuOpenChange(true) },
                onPick = { entry ->
                    when {
                        entry.search -> onSearch()
                        entry.section != null -> onSection(entry.section)
                    }
                    onMenuOpenChange(false)
                },
            )
        }
        if (menuOpen && (touchLayout || !persistentRail)) {
            val scrimAlpha by animateFloatAsState(if (touchLayout) 0.55f else 0.35f, tween(200), label = "scrim")
            Box(
                Modifier
                    .fillMaxSize()
                    .alpha(scrimAlpha)
                    .background(Color.Black)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        onMenuOpenChange(false)
                    },
            )
            if (touchLayout) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .width(DrawerWidth)
                        .background(Panel)
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { _, drag ->
                                if (drag < -24f) onMenuOpenChange(false)
                            }
                        },
                ) {
                    DrawerPanel(current, menuOpen, onMenuOpenChange, onSearch, onSection, drawerFocus)
                }
            }
        }
        if (menuOpen && !touchLayout && !persistentRail) {
            Box(
                Modifier
                    .zIndex(5f)
                    .fillMaxHeight()
                    .width(DrawerWidth)
                    .background(Panel.copy(alpha = 0.97f)),
            ) {
                DrawerPanel(current, menuOpen, onMenuOpenChange, onSearch, onSection, drawerFocus)
            }
        }
        if (persistentRail && menuOpen) {
            Box(
                Modifier
                    .zIndex(5f)
                    .fillMaxHeight()
                    .width(DrawerWidth)
                    .background(InkDeep),
            ) {
                DrawerPanel(current, menuOpen, onMenuOpenChange, onSearch, onSection, drawerFocus)
            }
        }
    }
}

@Composable
private fun MenuTap(open: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .size(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Ink.copy(alpha = 0.72f))
            .focusProperties { canFocus = false }
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Menu,
            contentDescription = "Menu",
            tint = if (focused) Color.White else Mist,
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
private fun SideRail(
    current: Section,
    expanded: Boolean,
    railFocusRequesters: List<FocusRequester>,
    railFocusState: TvRailFocusState,
    railFocusScope: kotlinx.coroutines.CoroutineScope,
    onOpenMenu: () -> Unit,
    onPick: (NavEntry) -> Unit,
) {
    Column(
        Modifier
            .padding(start = TvSafeArea.railInsetStart)
            .width(SideRailWidth)
            .fillMaxHeight()
            .background(InkDeep)
            .padding(vertical = 10.dp)
            .focusProperties { canFocus = false },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (railFocusState.railFocused) {
            Box(Modifier.size(0.dp).testTag("rail-focus-active"))
        }
        NAV_ENTRIES.forEachIndexed { index, entry ->
            val selected = entry.section == current
            val railLit = railFocusState.railFocused && selected
            SideIcon(
                entry.icon,
                selected,
                railLit = railLit,
                onClick = {
                    if (expanded) onPick(entry) else if (entry.search) onPick(entry) else {
                        entry.section?.let { onPick(entry) } ?: onOpenMenu()
                    }
                },
                modifier = Modifier
                    .testTag(
                        "side-rail-" + entry.label.lowercase().replace(' ', '-').replace("'", ""),
                    )
                    .focusRequester(railFocusRequesters[index])
                    .focusProperties {
                        canFocus = true
                        down = FocusRequester.Cancel
                        up = FocusRequester.Cancel
                    }
                    .tvRailIconFocus(railFocusState, index)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        if (event.key == Key.DirectionRight) {
                            railFocusState.railFocusEnabled = false
                            railFocusState.railFocused = false
                            val restore = railFocusState.restoreContentFocus
                            railFocusState.restoreContentFocus = null
                            railFocusScope.launch {
                                repeat(10) {
                                    kotlinx.coroutines.yield()
                                    if (restore != null && runCatching { restore() }.isSuccess) return@launch
                                    kotlinx.coroutines.delay(16)
                                }
                                restore?.invoke()
                            }
                            true
                        } else {
                            false
                        }
                    },
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SideIcon(
    icon: ImageVector,
    selected: Boolean,
    railLit: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val showRing = focused || railLit
    Box(
        modifier
            .size(44.dp)
            .padding(4.dp)
            .border(
                2.dp,
                if (showRing) FocusRing else Color.Transparent,
                RoundedCornerShape(10.dp),
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .drawBehind {
                if (selected && !focused) {
                    drawRect(
                        Color.White.copy(alpha = 0.35f),
                        topLeft = Offset(0f, size.height * 0.12f),
                        size = Size(3.dp.toPx(), size.height * 0.76f),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = when {
                focused -> Color.White
                selected -> Mist
                else -> Dim
            },
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun DrawerPanel(
    current: Section,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    onSearch: () -> Unit,
    onSection: (Section) -> Unit,
    drawerFocus: FocusRequester,
) {
    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 24.dp)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Back, Key.Escape, Key.DirectionRight -> {
                        onMenuOpenChange(false)
                        true
                    }
                    else -> false
                }
            },
    ) {
        item {
            Text("NETSKY", color = Color.White, fontWeight = FontWeight.Black, fontSize = 24.sp)
            Spacer(Modifier.height(20.dp))
        }
        itemsIndexed(NAV_ENTRIES) { _, entry ->
            DrawerRow(
                entry,
                selected = entry.section == current,
                modifier = Modifier.drawerSectionFocus(current, entry.section, drawerFocus),
                onClick = {
                    when {
                        entry.search -> onSearch()
                        entry.section != null -> onSection(entry.section)
                    }
                    onMenuOpenChange(false)
                },
            )
        }
    }
}

@Composable
private fun DrawerRow(entry: NavEntry, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Row(
        modifier
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .then(
                if (focused) {
                    Modifier
                        .background(FocusRing.copy(alpha = 0.22f))
                        .border(2.dp, FocusRing, RoundedCornerShape(8.dp))
                } else if (selected) {
                    Modifier.drawBehind {
                        drawRect(
                            Color.White.copy(alpha = 0.12f),
                            topLeft = Offset(0f, size.height - 3.dp.toPx()),
                            size = Size(size.width, 3.dp.toPx()),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            entry.icon,
            contentDescription = null,
            tint = when {
                focused -> Color.White
                selected -> Mist
                else -> Dim
            },
            modifier = Modifier.size(26.dp),
        )
        Spacer(Modifier.width(14.dp))
        Text(
            entry.label,
            color = if (focused) Color.White else Mist,
            fontSize = 20.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}
