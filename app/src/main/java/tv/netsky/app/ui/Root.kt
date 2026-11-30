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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import tv.netsky.app.AppContainer
import tv.netsky.app.data.PlaybackSpec
import tv.netsky.app.data.explain
import tv.netsky.core.nav.HomeSection
import tv.netsky.core.nav.NavFrame
import tv.netsky.core.nav.NavStack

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
}

enum class Section { HOME, SHOWS, MOVIES, LIST, LIVE, RETRO, SETTINGS }

class Navigator : ViewModel() {
    private val stack = ArrayDeque<Route>().apply { add(Route.Boot) }
    private val policy = ArrayDeque<NavFrame>()
    var route by mutableStateOf<Route>(Route.Boot)
        private set
    val shouldOfferExit: Boolean get() = NavStack.shouldOfferExit(policy.toList())

    var resumeFocusItemId by mutableStateOf<String?>(null)
        private set
    var resumeSurfChannel by mutableStateOf<Int?>(null)
        private set
    var resumeSurfSlotStartMs by mutableStateOf<Long?>(null)
        private set

    fun replace(route: Route) {
        stack.clear()
        stack.add(route)
        policy.clear()
        policy.add(route.navFrame())
        this.route = route
    }

    fun push(route: Route) {
        val frame = route.navFrame()
        if (policy.lastOrNull() == frame) return
        NavStack.push(policy, frame)
        stack.add(route)
        this.route = route
    }

    fun back(): Boolean {
        val frames = policy.toMutableList()
        if (!NavStack.back(frames)) return false
        policy.clear()
        policy.addAll(frames)
        if (stack.size > 1) {
            stack.removeLast()
            route = stack.last()
        } else if (stack.lastOrNull() is Route.Home) {
            val section = frames.last().homeSection?.toApp() ?: Section.HOME
            stack.removeLast()
            stack.add(Route.Home(section))
            route = stack.last()
        }
        return true
    }

    fun section(section: Section) {
        val frames = policy.toMutableList()
        NavStack.switchHomeSection(frames, section.toNav())
        policy.clear()
        policy.addAll(frames)
        while (stack.lastOrNull() !is Route.Home && stack.size > 1) stack.removeLast()
        if (stack.lastOrNull() is Route.Home) stack.removeLast()
        stack.add(Route.Home(section))
        route = stack.last()
    }

    fun rememberPlaybackReturn(spec: PlaybackSpec) {
        resumeFocusItemId = spec.itemId
        resumeSurfChannel = spec.surfChannel
        resumeSurfSlotStartMs = spec.surfSlotStartMs
    }

    fun takeResumeFocusItem(): String? = resumeFocusItemId?.also { resumeFocusItemId = null }
}

private fun Section.toNav(): HomeSection = when (this) {
    Section.HOME -> HomeSection.HOME
    Section.SHOWS -> HomeSection.SHOWS
    Section.MOVIES -> HomeSection.MOVIES
    Section.LIST -> HomeSection.LIST
    Section.LIVE -> HomeSection.LIVE
    Section.RETRO -> HomeSection.RETRO
    Section.SETTINGS -> HomeSection.SETTINGS
}

private fun HomeSection.toApp(): Section = when (this) {
    HomeSection.HOME -> Section.HOME
    HomeSection.SHOWS -> Section.SHOWS
    HomeSection.MOVIES -> Section.MOVIES
    HomeSection.LIST -> Section.LIST
    HomeSection.LIVE -> Section.LIVE
    HomeSection.RETRO -> Section.RETRO
    HomeSection.SETTINGS -> Section.SETTINGS
}

private fun Route.navFrame(): NavFrame = when (this) {
    is Route.Home -> NavStack.homeFrame(section.toNav())
    is Route.Detail -> NavStack.detailFrame(itemId, episodeId)
    is Route.Collection -> NavFrame(routeKey = "collection:$name")
    Route.Search -> NavFrame(routeKey = "search")
    Route.Player -> NavFrame(routeKey = "player")
    Route.Boot -> NavFrame(routeKey = "boot")
    Route.Arrival -> NavFrame(routeKey = "arrival")
    Route.Setup -> NavFrame(routeKey = "setup")
    Route.Reach -> NavFrame(routeKey = "reach")
}

@Composable
fun NetSkyRoot(container: AppContainer, navigator: Navigator = viewModel()) {
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    SideEffect { ThemeGate.style.value = settings.theme }
    val opening by container.playStatus.opening.collectAsStateWithLifecycle()
    val failure by container.playStatus.error.collectAsStateWithLifecycle()
    var confirmExit by remember { mutableStateOf(false) }
    val activity = LocalContext.current as? Activity
    BackHandler(enabled = true) {
        when {
            opening -> Unit
            failure != null -> container.playStatus.dismiss()
            confirmExit -> confirmExit = false
            navigator.back() -> Unit
            navigator.shouldOfferExit -> confirmExit = true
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
private fun Notice(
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
    navigator.rememberPlaybackReturn(spec)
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
