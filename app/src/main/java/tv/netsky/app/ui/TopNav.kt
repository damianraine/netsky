package tv.netsky.app.ui

import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Surfing
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import tv.netsky.core.ui.DeviceFormFactor
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

data class TopNavEntry(
    val label: String,
    val icon: ImageVector,
    val section: Section? = null,
    val search: Boolean = false,
)

@Composable
fun rememberTouchLayout(): Boolean {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val pm = context.packageManager
    val touchscreen = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    val television = televisionFeatures(pm, config)
    return DeviceFormFactor.useTouchNavigation(touchscreen, television)
}

val TOP_NAV_ENTRIES = listOf(
    TopNavEntry("Home", Icons.Filled.Home, Section.HOME),
    TopNavEntry("Movies", Icons.Filled.Movie, Section.MOVIES),
    TopNavEntry("Shows", Icons.Filled.Tv, Section.SHOWS),
    TopNavEntry("My List", Icons.AutoMirrored.Filled.List, Section.LIST),
    TopNavEntry("Live", Icons.Filled.LiveTv, Section.LIVE),
    TopNavEntry("Surf", Icons.Filled.Surfing, Section.RETRO),
    TopNavEntry("Search", Icons.Filled.Search, search = true),
    TopNavEntry("Settings", Icons.Filled.Settings, Section.SETTINGS),
)

/** TV overscan: menu sits below the top edge; hero text uses the same band. */
val TopMenuBarHeight = 52.dp

class TopMenuFocusState(
    val requesters: List<FocusRequester> = List(TOP_NAV_ENTRIES.size) { FocusRequester() },
) {
    private var iconFocusCount = 0
    var menuFocused by mutableStateOf(false)

    fun onIconFocusChanged(focused: Boolean) {
        iconFocusCount = (iconFocusCount + if (focused) 1 else -1).coerceAtLeast(0)
        menuFocused = iconFocusCount > 0
    }

    fun focusSection(section: Section) {
        val idx = TOP_NAV_ENTRIES.indexOfFirst { it.section == section }
            .takeIf { it >= 0 } ?: TOP_NAV_ENTRIES.indexOfFirst { it.section == Section.HOME }
        runCatching { requesters[idx].requestFocus() }
    }
}

val LocalTopMenuFocus = compositionLocalOf<TopMenuFocusState?> { null }

/** TV focus shortcuts between the home hero and the first poster row in one lazy list. */
class HomeFocusLinks {
    val heroPlayFocus = FocusRequester()
    val firstPosterFocus = FocusRequester()
}

val LocalHomeFocusLinks = compositionLocalOf<HomeFocusLinks?> { null }

@Composable
fun rememberTopMenuFocusState(): TopMenuFocusState = remember { TopMenuFocusState() }

@Composable
fun RootShell(
    navigator: Navigator,
    current: Section,
    touchLayout: Boolean,
    scrollHomeToTop: (() -> Unit)? = null,
    onSearch: () -> Unit,
    onSection: (Section) -> Unit,
    content: @Composable () -> Unit,
) {
    val menuState = rememberTopMenuFocusState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(menuState, scrollHomeToTop) {
        navigator.leanbackFocusTopMenu = {
            scrollHomeToTop?.invoke()
            scope.launch {
                repeat(12) {
                    if (runCatching { menuState.focusSection(current); true }.getOrDefault(false)) return@launch
                    kotlinx.coroutines.delay(32)
                }
                menuState.focusSection(current)
            }
        }
        navigator.leanbackTopMenuFocused = { menuState.menuFocused }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalTopMenuFocus provides menuState) {
        Box(Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
fun TopIconMenuBar(
    current: Section,
    touchLayout: Boolean,
    onSearch: () -> Unit,
    onSection: (Section) -> Unit,
    overlayOnHero: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val menuState = LocalTopMenuFocus.current
    val requesters = menuState?.requesters ?: remember { List(TOP_NAV_ENTRIES.size) { FocusRequester() } }
    val scroll = rememberScrollState()
    Box(
        modifier
            .fillMaxWidth()
            .then(if (touchLayout) Modifier.statusBarsPadding() else Modifier)
            .then(
                if (overlayOnHero) {
                    Modifier.background(
                        Brush.verticalGradient(
                            listOf(Ink.copy(alpha = 0.82f), Ink.copy(alpha = 0.45f), Color.Transparent),
                        ),
                    )
                } else {
                    Modifier.background(Ink)
                },
            )
            .padding(top = if (touchLayout) 4.dp else TvSafeArea.menuTopInset, start = TvSafeArea.contentStart, end = TvSafeArea.contentEnd)
            .testTag("top-icon-menu"),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(scroll)
                .height(TopMenuBarHeight)
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TOP_NAV_ENTRIES.forEachIndexed { index, entry ->
                val selected = entry.section == current
                TopMenuIcon(
                    entry = entry,
                    selected = selected,
                    touchLayout = touchLayout,
                    modifier = Modifier
                        .focusRequester(requesters[index])
                        .focusProperties {
                            up = FocusRequester.Cancel
                        }
                        .onFocusChanged { menuState?.onIconFocusChanged(it.isFocused) }
                        .testTag(
                            "top-menu-" + entry.label.lowercase().replace(' ', '-'),
                        ),
                    onActivate = {
                        when {
                            entry.search -> onSearch()
                            entry.section != null -> onSection(entry.section)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun TopMenuIcon(
    entry: TopNavEntry,
    selected: Boolean,
    touchLayout: Boolean,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .clip(shape)
            .then(
                if (selected && !focused) {
                    Modifier.background(Mist.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                } else if (focused) {
                    Modifier
                        .border(2.dp, FocusRing, shape)
                        .background(FocusRing.copy(alpha = 0.12f), shape)
                } else {
                    Modifier
                },
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onActivate)
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        onActivate()
                        true
                    }
                    else -> false
                }
            }
            .padding(horizontal = if (focused || touchLayout) 12.dp else 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            entry.icon,
            contentDescription = entry.label,
            tint = when {
                focused -> Color.White
                selected -> Mist
                else -> Dim
            },
            modifier = Modifier.size(24.dp),
        )
        if (focused || (touchLayout && selected)) {
            Text(
                entry.label,
                color = if (focused) Color.White else Mist,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}