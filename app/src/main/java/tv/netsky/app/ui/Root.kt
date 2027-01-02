package tv.netsky.app.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import tv.netsky.app.AppContainer
import tv.netsky.app.data.PlaybackSpec
import tv.netsky.app.data.explain
import tv.netsky.core.navigation.HomeBack
import tv.netsky.core.navigation.HomeBackAction

sealed interface Route {
    data object Boot : Route
    data object Arrival : Route
    data object Setup : Route
    data object Reach : Route
    data class Home(val section: Section) : Route
    data class Detail(val itemId: String, val episodeId: String? = null) : Route
    data class Collection(val name: String) : Route
    data object Search : Route
    data object Player : Route
    data class Person(val personId: String, val name: String = "", val tmdbPersonId: String? = null) : Route
    data class WhatsNewDetail(val kind: tv.netsky.core.whatsnew.PreviewKind, val tmdbId: Int, val title: String = "") : Route
}

enum class Section { HOME, SHOWS, MOVIES, WHATS_NEW, LIST, LIVE, RETRO, SETTINGS }

class Navigator : ViewModel() {
    private val stack = ArrayDeque<Route>().apply { add(Route.Boot) }
    var route by mutableStateOf<Route>(Route.Boot)
        private set
    val canBack: Boolean get() = stack.size > 1
    var menuOpen by mutableStateOf(false)
        internal set
    var sectionAtRoot by mutableStateOf(true)
        internal set
    var subBackHandler: (() -> Boolean)? = null
    var leanbackEnterRail: () -> Unit = {}
    var leanbackRailFocused: () -> Boolean = { false }

    fun openMenu() {
        menuOpen = true
    }

    fun closeMenu() {
        menuOpen = false
    }

    fun replace(route: Route) {
        stack.clear()
        stack.add(route)
        this.route = route
    }

    fun push(route: Route) {
        stack.add(route)
        this.route = route
    }

    fun back() {
        if (stack.size > 1) {
            stack.removeLast()
            route = stack.last()
        }
    }

    fun section(section: Section) {
        menuOpen = false
        while (stack.lastOrNull() !is Route.Home && stack.size > 1) stack.removeLast()
        if (stack.lastOrNull() is Route.Home) stack.removeLast()
        stack.add(Route.Home(section))
        route = stack.last()
    }

    fun goHomeSection() = section(Section.HOME)
}

@Composable
fun NetSkyRoot(container: AppContainer, navigator: Navigator = viewModel()) {
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val vault by container.session.vault.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                container.catalog.onTrigger(tv.netsky.app.data.CatalogHub.Trigger.RESUME)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(vault.jellyfin?.accessToken, vault.offline, vault.preview) {
        if (!vault.offline && !vault.preview && !vault.jellyfin?.accessToken.isNullOrBlank()) {
            container.catalog.onTrigger(tv.netsky.app.data.CatalogHub.Trigger.APP_START)
        }
    }
    SideEffect { ThemeGate.style.value = settings.theme }
    val opening by container.playStatus.opening.collectAsStateWithLifecycle()
    val failure by container.playStatus.error.collectAsStateWithLifecycle()
    var confirmExit by remember { mutableStateOf(false) }
    val activity = LocalContext.current as? Activity
    val touchLayout = rememberTouchLayout()
    BackHandler(enabled = true) {
        when {
            opening -> Unit
            failure != null -> container.playStatus.dismiss()
            confirmExit -> confirmExit = false
            navigator.subBackHandler?.invoke() == true -> Unit
            navigator.route is Route.Home -> {
                val home = navigator.route as Route.Home
                when (
                    HomeBack.decide(
                        canPopStack = navigator.canBack,
                        menuOpen = navigator.menuOpen,
                        onHomeSection = home.section == Section.HOME,
                        atSectionRoot = navigator.sectionAtRoot,
                        leanback = !touchLayout,
                        railFocused = navigator.leanbackRailFocused(),
                    )
                ) {
                    HomeBackAction.POP_STACK -> navigator.back()
                    HomeBackAction.GO_HOME -> navigator.goHomeSection()
                    HomeBackAction.OPEN_MENU -> {
                        if (touchLayout) navigator.openMenu() else navigator.leanbackEnterRail()
                    }
                    HomeBackAction.CLOSE_MENU -> navigator.closeMenu()
                    HomeBackAction.CONFIRM_EXIT -> confirmExit = true
                    HomeBackAction.CONSUMED -> Unit
                }
            }
            navigator.canBack -> navigator.back()
            else -> confirmExit = true
        }
    }
    Box(Modifier.fillMaxSize()) {
        when (val route = navigator.route) {
            Route.Boot -> BootScreen(container, navigator)
            Route.Arrival -> ArrivalScreen(container, navigator)
            Route.Setup -> SetupScreen(container, navigator)
            Route.Reach -> ReachScreen(container, navigator)
            is Route.Home -> HomeScreen(container, navigator, route.section)
            is Route.Detail -> DetailScreen(container, navigator, route.itemId, route.episodeId)
            is Route.Collection -> CollectionScreen(container, navigator, route.name)
            Route.Search -> SearchScreen(container, navigator)
            Route.Player -> PlayerScreen(container, navigator)
            is Route.Person -> PersonScreen(container, navigator, route.personId, route.name, route.tmdbPersonId)
            is Route.WhatsNewDetail -> WhatsNewDetailScreen(container, navigator, route.kind, route.tmdbId, route.title)
        }
        if (opening) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Mist, strokeWidth = 6.dp, modifier = Modifier.size(72.dp))
                    Text("Loading", color = Mist, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
                }
            }
        }
        failure?.let { message ->
            Notice(
                title = "Could not start playback",
                body = message,
                confirm = "OK",
                dismiss = null,
                onConfirm = { container.playStatus.dismiss() },
                onDismiss = { container.playStatus.dismiss() },
            )
        }
        if (confirmExit) {
            Notice(
                title = "Are you sure you want to exit?",
                body = "NetSky will close.",
                confirm = "Exit",
                dismiss = "Stay",
                onConfirm = { activity?.finish() },
                onDismiss = { confirmExit = false },
            )
        }
    }
}

@Composable
internal fun Notice(
    title: String,
    body: String,
    confirm: String,
    dismiss: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val stay = remember { FocusRequester() }
    LaunchedEffect(title) { runCatching { stay.requestFocus() } }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 640.dp)
                .background(Panel, RoundedCornerShape(16.dp))
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(title, color = Mist, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Text(body, color = Dim, fontSize = 18.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (dismiss != null) {
                    ActionButton(dismiss, primary = true, modifier = Modifier.focusRequester(stay), onClick = onDismiss)
                    ActionButton(confirm, onClick = onConfirm)
                } else {
                    ActionButton(confirm, primary = true, modifier = Modifier.focusRequester(stay), onClick = onConfirm)
                }
            }
        }
    }
}

fun playAndOpen(container: AppContainer, navigator: Navigator, spec: PlaybackSpec) {
    container.playback.play(spec)
    navigator.push(Route.Player)
}

fun CoroutineScope.openAndPlay(container: AppContainer, navigator: Navigator, load: suspend () -> PlaybackSpec) {
    if (container.playStatus.opening.value) return
    launch {
        container.playStatus.begin()
        try {
            val spec = load()
            playAndOpen(container, navigator, spec)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            container.playStatus.fail(explain(error))
        } finally {
            container.playStatus.finish()
        }
    }
}
