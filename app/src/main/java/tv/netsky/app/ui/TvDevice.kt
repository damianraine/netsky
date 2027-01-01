package tv.netsky.app.ui

import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

/** Typical 1080p TV overscan inset (≈5% each side). */
object TvSafeArea {
    val horizontal = 48.dp
    val vertical = 27.dp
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