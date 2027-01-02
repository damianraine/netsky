package tv.netsky.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberTvHomeNoScrollUpBringIntoViewSpec(): BringIntoViewSpec = remember {
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(
            offset: Float,
            size: Float,
            containerSize: Float,
        ): Float {
            val childEnd = offset + size
            if (offset >= 0f && childEnd <= containerSize) return 0f
            if (offset < 0f) return 0f
            return (childEnd - containerSize).coerceAtLeast(0f)
        }
    }
}

/** Disables vertical bring-into-view scrolling for the first home row on TV. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvSuppressVerticalBringIntoView(enabled: Boolean, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    val spec = remember {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float,
            ): Float = 0f
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvHomeScrollHost(
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }
    val spec = rememberTvVerticalPivotBringIntoViewSpec(enabled = true, lockScrollUp = true)
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
        content()
    }
}

fun Modifier.tvResetHomeScrollOnFocus(
    enabled: Boolean,
    listState: LazyListState,
    scope: CoroutineScope,
): Modifier {
    if (!enabled) return this
    return onFocusChanged { state ->
        if (state.isFocused) {
            scope.launch { listState.scrollToItem(0, 0) }
        }
    }
}