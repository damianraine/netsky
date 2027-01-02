package tv.netsky.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import tv.netsky.core.ui.DeviceFormFactor

/** Fire TV: Left from the row edge opens the drawer or moves focus into the icon rail. */
fun Modifier.tvOpenMenuOnLeft(
    menuOpen: Boolean,
    sideRailVisible: Boolean,
    onOpenMenu: () -> Unit,
    onEnterRail: EnterSideRail = { _ -> },
): Modifier {
    if (menuOpen) return this
    return onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
            Key.Menu -> {
                onOpenMenu()
                true
            }
            Key.DirectionLeft -> {
                if (sideRailVisible) {
                    onEnterRail {}
                    true
                } else if (DeviceFormFactor.leftOpensMenuDrawer(sideRailVisible)) {
                    onOpenMenu()
                    true
                } else {
                    false
                }
            }
            else -> false
        }
    }
}

/**
 * Same as [tvOpenMenuOnLeft] but registers the focused node so Right from the rail returns here.
 */
@Composable
fun Modifier.tvOpenMenuOnLeftWithRestore(
    menuOpen: Boolean,
    sideRailVisible: Boolean,
    onOpenMenu: () -> Unit,
): Modifier {
    if (menuOpen) return this
    val enterRail = LocalEnterSideRail.current
    val self = remember { FocusRequester() }
    return focusRequester(self).onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
            Key.Menu -> {
                onOpenMenu()
                true
            }
            Key.DirectionLeft -> {
                if (sideRailVisible) {
                    enterRail { self.requestFocus() }
                    true
                } else if (DeviceFormFactor.leftOpensMenuDrawer(sideRailVisible)) {
                    onOpenMenu()
                    true
                } else {
                    false
                }
            }
            else -> false
        }
    }
}

/** Hero Play row: Left/Right changes slides; on first slide Left opens the menu when there is no rail. */
fun Modifier.heroSlideKeys(
    sideRailVisible: Boolean,
    menuOpen: Boolean,
    slideIndex: Int,
    slideCount: Int,
    onStep: (Int) -> Unit,
    onOpenMenu: () -> Unit,
    onEnterRail: EnterSideRail = { _ -> },
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    when (event.key) {
        Key.DirectionLeft -> {
            if (slideCount > 1 && slideIndex > 0) {
                onStep(-1)
                true
            } else if (sideRailVisible && !menuOpen) {
                onEnterRail {}
                true
            } else if (slideCount > 1) {
                false
            } else if (DeviceFormFactor.leftOpensMenuDrawer(sideRailVisible) && !menuOpen) {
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
fun Modifier.heroSlideKeysWithRestore(
    sideRailVisible: Boolean,
    menuOpen: Boolean,
    slideIndex: Int,
    slideCount: Int,
    onStep: (Int) -> Unit,
    onOpenMenu: () -> Unit,
): Modifier {
    val enterRail = LocalEnterSideRail.current
    val self = remember { FocusRequester() }
    return focusRequester(self).onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
            Key.DirectionLeft -> {
                if (slideCount > 1 && slideIndex > 0) {
                    onStep(-1)
                    true
                } else if (sideRailVisible && !menuOpen) {
                    enterRail { self.requestFocus() }
                    true
                } else if (slideCount > 1) {
                    false
                } else if (DeviceFormFactor.leftOpensMenuDrawer(sideRailVisible) && !menuOpen) {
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
}

@Composable
fun rememberDrawerSectionFocus(section: Section, menuOpen: Boolean, enabled: Boolean): FocusRequester {
    val requester = remember { FocusRequester() }
    var moved by remember(section) { mutableStateOf(false) }
    LaunchedEffect(menuOpen, section, enabled) {
        if (!enabled || !menuOpen || moved) return@LaunchedEffect
        kotlinx.coroutines.delay(120)
        repeat(4) { attempt ->
            if (runCatching { requester.requestFocus() }.isSuccess) {
                moved = true
                return@LaunchedEffect
            }
            kotlinx.coroutines.delay(60 + attempt * 40L)
        }
    }
    LaunchedEffect(menuOpen) {
        if (!menuOpen) moved = false
    }
    return requester
}

fun Modifier.drawerSectionFocus(section: Section, entry: Section?, requester: FocusRequester): Modifier =
    if (entry == section) focusRequester(requester) else this

fun Modifier.blockFocusExitLeft(block: Boolean): Modifier =
    if (block) focusProperties { left = FocusRequester.Default } else this