package tv.netsky.app.ui

import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import tv.netsky.core.ui.DeviceFormFactor

/** Android TV overscan-safe insets (~5% on 1080p). Phones/tablets ignore these. */
object TvLayout {
    val posterFocusSlop = 12.dp
    val lazyRowStartPadding = 4.dp
}

object TvSafeArea {
    /** Below top screen edge for menu + hero text on TV. */
    val menuTopInset = 27.dp
    val contentStart = 48.dp
    /** Reserved height of the pinned top menu (inset + icon row + padding). */
    val pinnedMenuHeight = menuTopInset + TopMenuBarHeight + 4.dp
    val contentBottom = 48.dp
    val contentEnd = 48.dp
}

/** TV overscan padding for scrollable poster rows (backdrop may ignore top inset). */
@Composable
fun Modifier.tvContentSafeArea(enabled: Boolean): Modifier {
    if (!enabled) return this
    return padding(start = TvSafeArea.contentStart, end = TvSafeArea.contentEnd, bottom = TvSafeArea.contentBottom)
}

@Composable
fun rememberTvDevice(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    return remember(context, config) {
        televisionFeatures(context.packageManager, config)
    }
}

fun televisionFeatures(pm: PackageManager, config: Configuration): Boolean {
    val leanback = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    val uiTelevision = (config.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    val fireTv = runCatching { pm.hasSystemFeature("amazon.hardware.fire_tv") }.getOrDefault(false)
    return DeviceFormFactor.isTelevision(leanback, uiTelevision, fireTv)
}

/**
 * Request focus once per [focusKey] when [ready], for TV initial focus.
 * Skips if [enabled] is false (touch layout).
 */
@Composable
fun RememberInitialFocus(
    focusKey: Any,
    requester: FocusRequester,
    enabled: Boolean,
    ready: Boolean = true,
    skipIfSomethingFocused: Boolean = false,
) {
    var seeded by remember(focusKey) { mutableStateOf(false) }
    val view = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(focusKey, ready, enabled) {
        if (!enabled || !ready || seeded) return@LaunchedEffect
        if (skipIfSomethingFocused) {
            val focused = view.findFocus()
            if (focused != null && focused.isFocused && focused !== view) {
                seeded = true
                return@LaunchedEffect
            }
        }
        delay(90)
        if (runCatching { requester.requestFocus() }.isSuccess) {
            seeded = true
        }
    }
}