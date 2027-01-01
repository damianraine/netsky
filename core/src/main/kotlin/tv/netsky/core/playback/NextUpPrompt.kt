package tv.netsky.core.playback

/** On-demand “Up next” auto-play timing (Surf advances on its own). */
object NextUpPrompt {
    const val COUNTDOWN_SECONDS = 10
    const val COUNTDOWN_MS = COUNTDOWN_SECONDS * 1_000L

    /** Elapsed ms → progress drained from 1f to 0f across the countdown window. */
    fun countdownProgress(elapsedMs: Long): Float {
        if (elapsedMs <= 0L) return 1f
        if (elapsedMs >= COUNTDOWN_MS) return 0f
        return 1f - (elapsedMs.toFloat() / COUNTDOWN_MS.toFloat())
    }

    /** Whole seconds left for display (ceil), clamped to [0, COUNTDOWN_SECONDS]. */
    fun secondsRemaining(elapsedMs: Long): Int {
        if (elapsedMs <= 0L) return COUNTDOWN_SECONDS
        val leftMs = COUNTDOWN_MS - elapsedMs
        if (leftMs <= 0L) return 0
        return ((leftMs + 999L) / 1_000L).toInt().coerceIn(0, COUNTDOWN_SECONDS)
    }
}