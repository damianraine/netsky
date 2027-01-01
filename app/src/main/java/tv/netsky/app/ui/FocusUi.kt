package tv.netsky.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import tv.netsky.app.data.UiScrollMemory

const val TvFocusScale = 1.05f
const val TvPressScale = 0.97f
const val TvPressDurationMs = 80L
val MinTouchTarget = 48.dp

val ChipFocusFill: Color get() = Color.White.copy(alpha = 0.14f)
val ChipFocusCorner = 8.dp
val ChipUnderlineHeight = 3.dp

/** True when D-pad/keyboard drives focus — show TV focus chrome. */
@Composable
fun keyboardFocusMode(): Boolean =
    LocalInputModeManager.current.inputMode == InputMode.Keyboard

/** Phone / small tablet layouts (not lean-back TV). */
@Composable
fun handheldLayout(): Boolean = LocalConfiguration.current.smallestScreenWidthDp < 600

@Composable
fun rememberTvInteractionSource(): MutableInteractionSource = remember { MutableInteractionSource() }

@Composable
fun rememberTvScale(focused: Boolean, interactionSource: MutableInteractionSource): Float {
    val keyboardFocus = keyboardFocusMode()
    var pressing by remember { mutableStateOf(false) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    pressing = true
                    delay(TvPressDurationMs)
                    pressing = false
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> pressing = false
            }
        }
    }
    val focusScale by animateFloatAsState(
        if (focused && keyboardFocus) TvFocusScale else 1f,
        label = "tvFocus",
    )
    return focusScale * if (pressing) TvPressScale else 1f
}

fun Modifier.tvFocusRing(focused: Boolean, shape: Shape, keyboardFocus: Boolean): Modifier =
    border(3.dp, if (focused && keyboardFocus) FocusRing else Color.Transparent, shape)

@Composable
fun Modifier.tvFocusRingWhenFocused(focused: Boolean, shape: Shape): Modifier =
    tvFocusRing(focused, shape, keyboardFocusMode())

fun Modifier.handheldTouchTarget(enabled: Boolean = true): Modifier =
    if (enabled) defaultMinSize(minWidth = MinTouchTarget, minHeight = MinTouchTarget) else this

fun DrawScope.drawChipFocusFill(cornerRadius: Dp = ChipFocusCorner) {
    val r = cornerRadius.toPx()
    drawRoundRect(
        ChipFocusFill,
        cornerRadius = CornerRadius(r, r),
        size = size,
    )
}

fun DrawScope.drawChipSelectedUnderline(height: Dp = ChipUnderlineHeight) {
    val h = height.toPx()
    drawRect(
        FocusRing,
        topLeft = Offset(0f, size.height - h),
        size = Size(size.width, h),
    )
}

@Composable
fun NavChip(label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val keyboardFocus = keyboardFocusMode()
    val lit = selected || (focused && keyboardFocus)
    val interactionSource = rememberTvInteractionSource()
    val scale = rememberTvScale(focused, interactionSource)
    Text(
        label,
        color = if (lit) Color.White else Color(0xFFE8E8E8),
        fontSize = 20.sp,
        fontWeight = if (lit) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .scale(scale)
            .handheldTouchTarget(handheldLayout())
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable(interactionSource = interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(bottom = 8.dp)
            .drawBehind {
                if (focused && keyboardFocus) drawChipFocusFill()
                if (selected) drawChipSelectedUnderline()
            },
    )
}

@Composable
fun adaptiveGuideSp() = if (handheldLayout()) 12.sp else 13.sp

@Composable
fun adaptivePosterLabelSp() = if (handheldLayout()) 12.sp else 14.sp

@Composable
fun adaptivePersonRoleSp() = if (handheldLayout()) 12.sp else 13.sp

@Composable
fun rememberLogoSize(): DpSize {
    val widthDp = LocalConfiguration.current.screenWidthDp
    val wide = widthDp >= 720
    val maxWidth = if (wide) {
        360.dp
    } else {
        minOf((widthDp * 0.88f).toInt(), 360).dp
    }
    val maxHeight = when {
        wide -> 120.dp
        widthDp < 400 -> 72.dp
        else -> 88.dp
    }
    return DpSize(maxWidth, maxHeight)
}

@Composable
fun TrackLazyListScroll(memoryKey: String, state: LazyListState, enabled: Boolean) {
    LaunchedEffect(state, memoryKey, enabled) {
        if (!enabled) return@LaunchedEffect
        snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { (index, offset) -> UiScrollMemory.remember(memoryKey, index, offset) }
    }
    LaunchedEffect(memoryKey, enabled) {
        if (!enabled) return@LaunchedEffect
        val saved = UiScrollMemory.peek(memoryKey) ?: return@LaunchedEffect
        state.scrollToItem(saved.first, saved.second)
    }
}

@Composable
fun TrackLazyGridScroll(memoryKey: String, state: LazyGridState, enabled: Boolean) {
    LaunchedEffect(state, memoryKey, enabled) {
        if (!enabled) return@LaunchedEffect
        snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { (index, offset) -> UiScrollMemory.remember(memoryKey, index, offset) }
    }
    LaunchedEffect(memoryKey, enabled) {
        if (!enabled) return@LaunchedEffect
        val saved = UiScrollMemory.peek(memoryKey) ?: return@LaunchedEffect
        state.scrollToItem(saved.first, saved.second)
    }
}