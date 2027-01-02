package tv.netsky.app.ui

import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import tv.netsky.core.ui.DeviceFormFactor

/** Android TV overscan-safe insets (~5% on 1080p). Phones/tablets ignore these. */
/** TV-only layout constants (phones ignore). */
object TvLayout {
    /** Room for 3dp border + ~4% focus scale on a poster. */
    val posterFocusSlop = 12.dp
    val contentInsetStart = SideRailWidth + TvSafeArea.railInsetStart + posterFocusSlop
    val rowTitlePivotFraction = 0.33f
    val lazyRowStartPadding = 4.dp
}

object TvSafeArea {
    val contentTop = 48.dp
    val contentBottom = 48.dp
    val contentEnd = 48.dp
    val railInsetStart = 27.dp

    @Deprecated("Use contentTop", ReplaceWith("contentTop"))
    val vertical = contentTop

    @Deprecated("Use contentEnd", ReplaceWith("contentEnd"))
    val horizontal = contentEnd
}

/** TV overscan padding for scrollable content (backdrop may ignore top inset). */
@Composable
fun Modifier.tvContentSafeArea(enabled: Boolean): Modifier {
    if (!enabled) return this
    return padding(end = TvSafeArea.contentEnd, bottom = TvSafeArea.contentBottom)
}

@Composable
fun rememberTvDevice(): Boolean {
    val context = LocalContext.current
    val config = LocalConfiguration.current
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

/** Icon rail is shown on TV until the wide tablet drawer layout opens it. */
@Composable
fun rememberSideRailVisible(touchLayout: Boolean, menuOpen: Boolean, wide: Boolean): Boolean {
    val landscapeTablet = wide && LocalConfiguration.current.screenHeightDp < LocalConfiguration.current.screenWidthDp
    val persistentRail = landscapeTablet && !touchLayout
    return !touchLayout && !(menuOpen && !persistentRail)
}

/**
 * Request focus once per [focusKey] when [ready], for TV initial focus.
 * Skips if [enabled] is false (touch layout).
 */
@Composable
fun RememberInitialFocus(focusKey: Any, requester: FocusRequester, enabled: Boolean, ready: Boolean = true) {
    var seeded by remember(focusKey) { mutableStateOf(false) }
    LaunchedEffect(focusKey, ready, enabled) {
        if (!enabled || !ready || seeded) return@LaunchedEffect
        delay(90)
        if (runCatching { requester.requestFocus() }.isSuccess) {
            seeded = true
        }
    }
}