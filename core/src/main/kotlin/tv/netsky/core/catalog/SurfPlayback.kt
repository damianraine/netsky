package tv.netsky.core.catalog

import tv.netsky.core.model.PlayKind

/** Surf plays like live TV: tune in, pause, change channel — no scrubbing or skipping. */
object SurfPlayback {
    fun allowsUserSeek(kind: PlayKind): Boolean = kind != PlayKind.RETRO

    /** Surf must not update Jellyfin/Plex resume or Continue Watching. */
    fun reportsPlaybackToBackend(kind: PlayKind, surfChannel: Int? = null): Boolean =
        kind != PlayKind.RETRO && surfChannel == null
}