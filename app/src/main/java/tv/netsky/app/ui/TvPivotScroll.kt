package tv.netsky.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val TV_SCROLL_MS = 250

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberTvVerticalPivotBringIntoViewSpec(
    enabled: Boolean,
    lockScrollUp: Boolean,
): BringIntoViewSpec {
    val density = LocalDensity.current
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    val pivotYPx = remember(density, screenH) {
        with(density) { (screenH * TvLayout.rowTitlePivotFraction).toPx() }
    }
    if (!enabled) {
        return remember {
            object : BringIntoViewSpec {
                override fun calculateScrollDistance(
                    offset: Float,
                    size: Float,
                    containerSize: Float,
                ): Float = 0f
            }
        }
    }
    return remember(lockScrollUp, pivotYPx) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float,
            ): Float {
                val delta = offset - pivotYPx
                if (kotlin.math.abs(delta) < 1f) return 0f
                if (lockScrollUp && delta < 0f) return 0f
                return delta
            }
        }
    }
}

@Composable
fun Modifier.tvRowPivotOnFocus(
    listState: LazyListState,
    itemIndex: Int,
    enabled: Boolean,
): Modifier {
    if (!enabled) return this
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    val pivotYPx = remember(density, screenH) {
        with(density) { (screenH * TvLayout.rowTitlePivotFraction).toPx() }
    }
    var scrollJob by remember { mutableStateOf<Job?>(null) }
    return onFocusChanged { state ->
        if (!state.isFocused) return@onFocusChanged
        scrollJob?.cancel()
        scrollJob = scope.launch {
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.index == itemIndex }
            if (item != null) {
                val delta = item.offset - pivotYPx
                if (kotlin.math.abs(delta) > 1f) {
                    listState.animateScrollBy(
                        delta,
                        animationSpec = tween(TV_SCROLL_MS, easing = FastOutSlowInEasing),
                    )
                }
            } else {
                listState.scrollToItem(itemIndex)
                val laid = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == itemIndex }
                if (laid != null) {
                    val delta = laid.offset - pivotYPx
                    if (kotlin.math.abs(delta) > 1f) {
                        listState.animateScrollBy(
                            delta,
                            animationSpec = tween(TV_SCROLL_MS, easing = FastOutSlowInEasing),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun rememberTvHorizontalRowPivotScroll(
    listState: LazyListState,
    enabled: Boolean,
    startInset: Dp,
): (Int) -> Unit {
    if (!enabled) return {}
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val insetPx = remember(density, startInset) { with(density) { startInset.roundToPx() } }
    var scrollJob by remember { mutableStateOf<Job?>(null) }
    return remember(listState, insetPx) {
        { index ->
            if (index >= 0) {
                scrollJob?.cancel()
                scrollJob = scope.launch {
                    val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                    if (item != null) {
                        val delta = item.offset - insetPx.toFloat()
                        if (kotlin.math.abs(delta) > 1f) {
                            listState.animateScrollBy(
                                delta,
                                animationSpec = tween(TV_SCROLL_MS, easing = FastOutSlowInEasing),
                            )
                        }
                    } else {
                        listState.scrollToItem(index, -insetPx)
                    }
                }
            }
        }
    }
}