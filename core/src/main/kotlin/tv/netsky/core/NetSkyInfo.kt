package tv.netsky.core

/** Identity sent to Jellyfin and shown in playback reports. */
object NetSkyInfo {
    const val NAME = "NetSky"
    const val VERSION = "1.0.0"
    const val CLIENT = "NetSky"
    const val DEVICE = "Android TV"
    const val USER_AGENT = "NetSky/$VERSION (Android TV)"

    /** Stable origin for virtual retro channels so the schedule does not reset every launch. */
    const val BROADCAST_ORIGIN_MS = 1_577_836_800_000L
}
