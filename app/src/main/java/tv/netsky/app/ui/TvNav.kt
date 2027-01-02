package tv.netsky.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.composed
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
/** Hero Play row: Left/Right changes slides at the edges; otherwise D-pad moves between buttons. */
fun Modifier.heroSlideKeys(
    slideIndex: Int,
    slideCount: Int,
    onStep: (Int) -> Unit,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    when (event.key) {
        Key.DirectionLeft -> {
            if (slideCount > 1 && slideIndex > 0) {
                onStep(-1)
                true
            } else {
                false
            }
        }
        Key.DirectionRight -> {
            if (slideCount > 1 && slideIndex < slideCount - 1) {
                onStep(1)
                true
            } else {
                false
            }
        }
        else -> false
    }
}

/** TV D-pad: route arrow keys through compose focus traversal (with explicit focusProperties). */
fun Modifier.tvMoveFocusOnDpad(): Modifier = composed {
    val focusManager = LocalFocusManager.current
    onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
            Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Down)
            Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
            Key.DirectionRight -> focusManager.moveFocus(FocusDirection.Right)
            Key.DirectionLeft -> focusManager.moveFocus(FocusDirection.Left)
            else -> false
        }
    }
}

@Composable
fun Modifier.heroFocusPausesAutoAdvance(onHeroFocused: (Boolean) -> Unit): Modifier {
    var anyFocused by remember { mutableStateOf(false) }
    return onFocusChanged { state ->
        val now = state.hasFocus
        if (now != anyFocused) {
            anyFocused = now
            onHeroFocused(now)
        }
    }
}