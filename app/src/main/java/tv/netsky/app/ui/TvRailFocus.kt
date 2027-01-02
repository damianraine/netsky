package tv.netsky.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/** True when D-pad focus is on an icon in the leanback side rail. */
val LocalTvRailFocused = compositionLocalOf { false }

class TvRailFocusState {
    var railFocused by mutableStateOf(false)
    var railFocusEnabled by mutableStateOf(false)
    var restoreContentFocus: (() -> Unit)? by mutableStateOf(null)
}

@Composable
fun rememberTvRailFocusState(): TvRailFocusState = remember { TvRailFocusState() }

/**
 * Root TV content keys: Left at the content edge opens the rail; blocks spurious exit paths.
 * Pair with [SideNavShell] rail focus gating.
 */
fun Modifier.tvRootContentKeys(
    enabled: Boolean,
    enterRail: () -> Unit,
): Modifier {
    if (!enabled) return this
    return onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        if (event.key == Key.DirectionLeft) {
            enterRail()
            true
        } else {
            false
        }
    }
}

fun Modifier.tvRailIconFocus(state: TvRailFocusState, index: Int): Modifier =
    onFocusChanged { focus ->
        if (focus.isFocused) {
            state.railFocused = true
            state.railFocusEnabled = true
        } else if (!focus.hasFocus) {
            state.railFocused = false
        }
    }

fun Modifier.tvContentFocusClearsRail(state: TvRailFocusState): Modifier =
    onFocusChanged { focus ->
        if (focus.isFocused) {
            state.railFocused = false
        }
    }