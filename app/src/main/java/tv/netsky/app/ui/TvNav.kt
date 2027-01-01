package tv.netsky.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/** Fire TV: open the labelled menu from content when Left cannot move within the row. */
fun Modifier.tvOpenMenuOnLeft(
    menuOpen: Boolean,
    touchLayout: Boolean,
    onOpenMenu: () -> Unit,
): Modifier {
    if (touchLayout || menuOpen) return this
    return onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
            Key.Menu -> {
                onOpenMenu()
                true
            }
            Key.DirectionLeft -> {
                onOpenMenu()
                true
            }
            else -> false
        }
    }
}

/** Hero Play row: Left/Right changes slides; on first slide Left opens the menu (TV only). */
fun Modifier.heroSlideKeys(
    touchLayout: Boolean,
    menuOpen: Boolean,
    slideIndex: Int,
    slideCount: Int,
    onStep: (Int) -> Unit,
    onOpenMenu: () -> Unit,
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    when (event.key) {
        Key.DirectionLeft -> {
            if (slideCount <= 1) return@onPreviewKeyEvent false
            if (slideIndex > 0) {
                onStep(-1)
                true
            } else if (!touchLayout && !menuOpen) {
                onOpenMenu()
                true
            } else {
                false
            }
        }
        Key.DirectionRight -> {
            if (slideCount <= 1) return@onPreviewKeyEvent false
            onStep(1)
            true
        }
        else -> false
    }
}

@Composable
fun rememberDrawerSectionFocus(section: Section, menuOpen: Boolean): FocusRequester {
    val requester = remember { FocusRequester() }
    LaunchedEffect(menuOpen, section) {
        if (menuOpen) {
            kotlinx.coroutines.delay(80)
            runCatching { requester.requestFocus() }
        }
    }
    return requester
}

fun Modifier.drawerSectionFocus(section: Section, entry: Section?, requester: FocusRequester): Modifier =
    if (entry == section) focusRequester(requester) else this

fun Modifier.blockFocusExitLeft(block: Boolean): Modifier =
    if (block) focusProperties { left = FocusRequester.Default } else this