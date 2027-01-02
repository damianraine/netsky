package tv.netsky.app.ui

import androidx.compose.runtime.Composable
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
import kotlinx.coroutines.launch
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

fun Modifier.tvHeroMoveDownToCatalog(homeLinks: HomeFocusLinks?): Modifier =
    if (homeLinks == null) this
    else onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown || event.key != Key.DirectionDown) return@onPreviewKeyEvent false
        kotlinx.coroutines.MainScope().launch {
            homeLinks.prepareCatalogRow(0)
            homeLinks.focusDownFromHero()
        }
        true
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