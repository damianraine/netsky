package tv.netsky.core.playback

/**
 * Client-side recovery when a device decoder fails mid-stream (common on Fire TV MTK hardware).
 * Pure logic — ExoPlayer error codes are passed in as integers so :core stays JVM-only.
 */
object PlaybackRecovery {
    /** Mirrors androidx.media3.common.PlaybackException codec-related codes. */
    const val ERROR_DECODER_INIT_FAILED = 4001
    const val ERROR_DECODER_QUERY_FAILED = 4002
    const val ERROR_DECODING_FAILED = 4003
    const val ERROR_DECODING_FORMAT_UNSUPPORTED = 4004
    const val ERROR_AUDIO_TRACK_INIT_FAILED = 4005
    const val ERROR_VIDEO_FRAME_PROCESSING_FAILED = 5002

    const val MAX_ATTEMPTS = 3
    const val ATTEMPT_WINDOW_MS = 90_000L
    const val NUDGE_MS = 1_500L
    const val SAME_POSITION_TOLERANCE_MS = 750L

    data class State(
        val attemptsInWindow: Int = 0,
        val windowStartedAtMs: Long = 0L,
        val lastFailurePositionMs: Long? = null,
        val samePositionFailures: Int = 0,
        val preferSoftwareVideoDecoder: Boolean = false,
    )

    sealed interface Decision {
        data class Retry(
            val resumePositionMs: Long,
            val preferSoftwareVideoDecoder: Boolean,
            val attemptNumber: Int,
        ) : Decision

        data object GiveUp : Decision
    }

    fun isRecoverableCodecError(errorCode: Int): Boolean = errorCode in RECOVERABLE_CODEC_ERRORS

    /** Do not rebuild the player while the viewer intentionally paused. */
    fun shouldRecoverFromError(userWantsPlayback: Boolean, errorCode: Int): Boolean =
        userWantsPlayback && isRecoverableCodecError(errorCode)

    fun looksLikeSoftwareDecoder(decoderName: String): Boolean {
        val lower = decoderName.lowercase()
        return lower.contains("google") ||
            lower.contains("ffmpeg") ||
            lower.contains("libvpx") ||
            lower.contains("libdav1d") ||
            (lower.contains("c2.android") && !lower.contains("mtk"))
    }

    fun planRecovery(
        state: State,
        nowMs: Long,
        failurePositionMs: Long,
        videoDecoderName: String?,
        hardwareDecoderFailed: Boolean,
    ): Pair<State, Decision> {
        val windowStart = if (state.attemptsInWindow == 0) nowMs else state.windowStartedAtMs
        val expired = nowMs - windowStart > ATTEMPT_WINDOW_MS
        val attempts = if (expired) 1 else state.attemptsInWindow + 1
        val freshWindowStart = if (expired) nowMs else windowStart

        if (attempts > MAX_ATTEMPTS) {
            return state.copy(attemptsInWindow = attempts, windowStartedAtMs = freshWindowStart) to Decision.GiveUp
        }

        val preferSoftware = state.preferSoftwareVideoDecoder ||
            hardwareDecoderFailed ||
            (videoDecoderName != null && !looksLikeSoftwareDecoder(videoDecoderName))

        val sameSpot = state.lastFailurePositionMs?.let { last ->
            kotlin.math.abs(last - failurePositionMs) <= SAME_POSITION_TOLERANCE_MS
        } == true
        val sameSpotCount = if (sameSpot) state.samePositionFailures + 1 else 0
        val resumeMs = if (sameSpotCount > 0) {
            failurePositionMs + NUDGE_MS
        } else {
            failurePositionMs
        }.coerceAtLeast(0L)

        val next = State(
            attemptsInWindow = attempts,
            windowStartedAtMs = freshWindowStart,
            lastFailurePositionMs = failurePositionMs,
            samePositionFailures = sameSpotCount,
            preferSoftwareVideoDecoder = preferSoftware,
        )
        return next to Decision.Retry(
            resumePositionMs = resumeMs,
            preferSoftwareVideoDecoder = preferSoftware,
            attemptNumber = attempts,
        )
    }

    /** VOD buffer tuning for low-RAM Amazon devices (milliseconds). */
    fun fireTvVodLoadControlMs(): VodLoadControlMs = VodLoadControlMs(
        minBufferMs = 20_000,
        maxBufferMs = 60_000,
        bufferForPlaybackMs = 2_000,
        bufferForPlaybackAfterRebufferMs = 4_000,
        targetBufferBytes = 24 * 1024 * 1024,
        backBufferMs = 120_000,
    )

    fun defaultVodLoadControlMs(): VodLoadControlMs = VodLoadControlMs(
        minBufferMs = 30_000,
        maxBufferMs = 120_000,
        bufferForPlaybackMs = 2_500,
        bufferForPlaybackAfterRebufferMs = 5_000,
        targetBufferBytes = 48 * 1024 * 1024,
        backBufferMs = 5 * 60_000,
    )

    data class VodLoadControlMs(
        val minBufferMs: Int,
        val maxBufferMs: Int,
        val bufferForPlaybackMs: Int,
        val bufferForPlaybackAfterRebufferMs: Int,
        val targetBufferBytes: Int,
        val backBufferMs: Int,
    )

    fun isLikelyFireTv(manufacturer: String?, model: String?): Boolean {
        if (manufacturer.equals("Amazon", ignoreCase = true)) return true
        return model.orEmpty().startsWith("AFT", ignoreCase = true)
    }

    private val RECOVERABLE_CODEC_ERRORS = setOf(
        ERROR_DECODER_INIT_FAILED,
        ERROR_DECODER_QUERY_FAILED,
        ERROR_DECODING_FAILED,
        ERROR_DECODING_FORMAT_UNSUPPORTED,
        ERROR_AUDIO_TRACK_INIT_FAILED,
        ERROR_VIDEO_FRAME_PROCESSING_FAILED,
    )
}