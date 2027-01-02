package tv.netsky.app.ui

import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.OnDemandHome

/** Test-only overrides for TV navigation compose tests (no-op in production unless set). */
internal object TvUxTestHooks {
    var similarItemsDelayMs: Long = 0
    var similarItemsHandler: (suspend (itemId: String, limit: Int) -> List<MediaItem>)? = null
    var onDemandHome: (suspend () -> OnDemandHome)? = null

    fun reset() {
        similarItemsDelayMs = 0
        similarItemsHandler = null
        onDemandHome = null
    }
}