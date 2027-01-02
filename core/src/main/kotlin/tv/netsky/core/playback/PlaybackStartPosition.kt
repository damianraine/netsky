package tv.netsky.core.playback

object PlaybackStartPosition {
    const val NEAR_END_SLACK_MS = 30_000L
    const val DIRECT_PLAY_RESUME_PREROLL_MS = 10_000L

    /**
     * Clamp a requested start offset so we do not seek at or past the end (Jellyfin resume ticks,
     * decoder recovery, or manual resume).
     */
    fun clampForStart(requestedMs: Long, durationMs: Long?, nearEndSlackMs: Long = NEAR_END_SLACK_MS): Long {
        val start = requestedMs.coerceAtLeast(0L)
        val duration = durationMs?.takeIf { it > 0 } ?: return start
        val maxStart = (duration - nearEndSlackMs).coerceAtLeast(0L)
        return if (start >= maxStart) 0L else start
    }

    fun directPlayResumeSeekMs(specStartMs: Long, durationMs: Long?): Long {
        if (specStartMs <= 15_000L) return clampForStart(specStartMs, durationMs)
        return clampForStart(specStartMs - DIRECT_PLAY_RESUME_PREROLL_MS, durationMs)
    }

    /** Resume after an HTTP range / read-position failure: last good place, minus a safety rewind. */
    fun afterIoRangeFailure(
        lastKnownGoodMs: Long,
        failurePositionMs: Long,
        durationMs: Long?,
        rewindMs: Long = PlaybackIoRecovery.REWIND_MS,
    ): Long {
        val anchor = when {
            lastKnownGoodMs > 0 -> lastKnownGoodMs
            failurePositionMs > 0 -> failurePositionMs
            else -> 0L
        }
        return clampForStart((anchor - rewindMs).coerceAtLeast(0L), durationMs)
    }
}