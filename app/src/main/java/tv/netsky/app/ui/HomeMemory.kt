package tv.netsky.app.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable

data class HomeFocusRestore(val rowId: Int, val itemId: String)

/** Lets compose tests read the active Home list scroll state. */
internal object TvUxHomeListStateSlot {
    @Volatile
    var state: LazyListState? = null
}

/** Restores Home scroll and row focus after returning from detail. */
class HomeMemory {
    var heroSlideIndex: Int = 0
    var rowId: Int = -1
    var itemId: String? = null

    var pendingListRestore: Pair<Int, Int>? = null
    var listRestoreConsumed: Boolean = false

    var pendingFocusRestore: HomeFocusRestore? = null
    var focusRestoreConsumed: Boolean = false

    var userDismissedRestore: Boolean = false

    fun stageDetailReturn(listIndex: Int, listOffset: Int, rowId: Int, itemId: String) {
        pendingListRestore = listIndex to listOffset
        listRestoreConsumed = false
        pendingFocusRestore = HomeFocusRestore(rowId, itemId)
        focusRestoreConsumed = false
        userDismissedRestore = false
        this.rowId = rowId
        this.itemId = itemId
    }

    fun dismissPendingRestore() {
        userDismissedRestore = true
        pendingFocusRestore = null
        pendingListRestore = null
        focusRestoreConsumed = true
        listRestoreConsumed = true
    }

    fun takePendingFocusForRow(rowHash: Int): HomeFocusRestore? {
        if (userDismissedRestore || focusRestoreConsumed) return null
        val pending = pendingFocusRestore ?: return null
        if (pending.rowId != rowHash) return null
        return pending
    }

    fun markFocusRestoreConsumed() {
        focusRestoreConsumed = true
        pendingFocusRestore = null
    }

    fun shouldApplyListRestore(): Boolean {
        return pendingListRestore != null && !listRestoreConsumed && !userDismissedRestore
    }

    fun markListRestoreConsumed() {
        listRestoreConsumed = true
        pendingListRestore = null
    }
}

@Composable
fun rememberHomeMemory(): HomeMemory = rememberSaveable(saver = homeMemorySaver) { HomeMemory() }

@Composable
fun rememberHomeListState(memory: HomeMemory): LazyListState {
    val pending = memory.pendingListRestore
    val initialIndex = pending?.first ?: 0
    val initialOffset = pending?.second ?: 0
    val state = rememberSaveable(saver = LazyListState.Saver) {
        LazyListState(initialIndex, initialOffset)
    }
    LaunchedEffect(memory.pendingListRestore, memory.userDismissedRestore) {
        if (!memory.shouldApplyListRestore()) return@LaunchedEffect
        val (index, offset) = memory.pendingListRestore ?: return@LaunchedEffect
        state.scrollToItem(index, offset)
        memory.markListRestoreConsumed()
    }
    return state
}

private val homeMemorySaver: Saver<HomeMemory, Any> = listSaver(
    save = {
        listOf(
            it.heroSlideIndex,
            it.rowId,
            it.itemId.orEmpty(),
            it.pendingListRestore?.first ?: -1,
            it.pendingListRestore?.second ?: -1,
            it.pendingFocusRestore?.rowId ?: -1,
            it.pendingFocusRestore?.itemId.orEmpty(),
            it.focusRestoreConsumed,
            it.listRestoreConsumed,
            it.userDismissedRestore,
        )
    },
    restore = {
        HomeMemory().apply {
            heroSlideIndex = it[0] as Int
            rowId = it[1] as Int
            itemId = (it[2] as String).takeIf { s -> s.isNotEmpty() }
            val li = it[3] as Int
            val lo = it[4] as Int
            if (li >= 0) pendingListRestore = li to lo
            val fri = it[5] as Int
            val fid = it[6] as String
            if (fri >= 0 && fid.isNotEmpty()) pendingFocusRestore = HomeFocusRestore(fri, fid)
            focusRestoreConsumed = it[7] as Boolean
            listRestoreConsumed = it[8] as Boolean
            userDismissedRestore = it[9] as Boolean
        }
    },
)