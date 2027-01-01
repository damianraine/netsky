package tv.netsky.core.playback

/**
 * Subtitles stay off until the viewer picks a track in the player.
 * These values mirror [androidx.media3.common.C.SelectionFlags] so :core stays JVM-only.
 */
object SubtitleSelection {
    const val FLAG_DEFAULT: Int = 1
    const val FLAG_FORCED: Int = 2
    const val FLAG_AUTOSELECT: Int = 4

    /** Never ask Jellyfin to burn in or prefer a subtitle stream on the server. */
    fun jellyfinSubtitleStreamIndex(): Int? = null

    /** Text selection flags to ignore while subtitles are off (default, forced, autoselect). */
    fun ignoredFlagsWhenOff(): Int = FLAG_DEFAULT or FLAG_FORCED or FLAG_AUTOSELECT

    fun ignoredFlagsWhenOn(): Int = 0

    /** Viewer picked a track for the current item; null means show nothing. */
    data class ManualChoice(
        val label: String,
        /** Set when the track came from an embedded/sidecar group ExoPlayer exposed. */
        val embeddedGroupIndex: Int? = null,
        val embeddedTrackIndex: Int? = null,
        /** Set when selection uses Jellyfin sidecar list before embedded tracks load. */
        val sidecarLanguage: String? = null,
    )

    fun shouldDisableTextTracks(choice: ManualChoice?): Boolean = choice == null
}