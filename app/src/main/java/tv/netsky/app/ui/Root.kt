package tv.netsky.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import tv.netsky.app.AppContainer
import tv.netsky.app.data.PlaybackSpec

sealed interface Route {
    data object Boot : Route
    data object Setup : Route
    data class Home(val section: Section) : Route
    data class Detail(val itemId: String) : Route
    data class Collection(val name: String) : Route
    data object Search : Route
    data object Player : Route
}

enum class Section { HOME, SHOWS, MOVIES, LIST, LIVE, RETRO, SETTINGS }

class Navigator : ViewModel() {
    private val stack = ArrayDeque<Route>().apply { add(Route.Boot) }
    var route by mutableStateOf<Route>(Route.Boot)
        private set
    val canBack: Boolean get() = stack.size > 1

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
        while (stack.lastOrNull() !is Route.Home && stack.size > 1) stack.removeLast()
        if (stack.lastOrNull() is Route.Home) stack.removeLast()
        stack.add(Route.Home(section))
        route = stack.last()
    }
}

@Composable
fun NetSkyRoot(container: AppContainer, navigator: Navigator = viewModel()) {
    BackHandler(enabled = navigator.canBack) { navigator.back() }
    when (val route = navigator.route) {
        Route.Boot -> BootScreen(container, navigator)
        Route.Setup -> SetupScreen(container, navigator)
        is Route.Home -> HomeScreen(container, navigator, route.section)
        is Route.Detail -> DetailScreen(container, navigator, route.itemId)
        is Route.Collection -> CollectionScreen(container, navigator, route.name)
        Route.Search -> SearchScreen(container, navigator)
        Route.Player -> PlayerScreen(container, navigator)
    }
}

fun playAndOpen(container: AppContainer, navigator: Navigator, spec: PlaybackSpec) {
    container.playback.play(spec)
    navigator.push(Route.Player)
}
