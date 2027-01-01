package tv.netsky.app.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** Restores Home scroll, row focus, and hero slide after returning from detail. */
class HomeMemory {
    var heroSlideIndex: Int = 0
    var listIndex: Int = 0
    var listOffset: Int = 0
    var rowId: Int = -1
    var itemId: String? = null
}

@Composable
fun rememberHomeMemory(): HomeMemory = rememberSaveable(saver = homeMemorySaver) { HomeMemory() }

@Composable
fun rememberHomeListState(memory: HomeMemory): LazyListState {
    val state = rememberSaveable(saver = LazyListState.Saver) {
        LazyListState(memory.listIndex, memory.listOffset)
    }
    LaunchedEffect(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset) {
        memory.listIndex = state.firstVisibleItemIndex
        memory.listOffset = state.firstVisibleItemScrollOffset
    }
    return state
}

private val homeMemorySaver: Saver<HomeMemory, Any> = listSaver(
    save = {
        listOf(
            it.heroSlideIndex,
            it.listIndex,
            it.listOffset,
            it.rowId,
            it.itemId.orEmpty(),
        )
    },
    restore = {
        HomeMemory().apply {
            heroSlideIndex = it[0] as Int
            listIndex = it[1] as Int
            listOffset = it[2] as Int
            rowId = it[3] as Int
            itemId = (it[4] as String).takeIf { s -> s.isNotEmpty() }
        }
    },
)