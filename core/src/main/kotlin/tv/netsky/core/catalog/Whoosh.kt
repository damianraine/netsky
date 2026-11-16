package tv.netsky.core.catalog

/**
 * A whoosh is a repeated skip in the same direction.
 * The first press moves a little. Press again before the window closes and the jump grows.
 * It works for time in a film and for flying along a shelf or a channel list.
 */
data class WhooshBurst(
    val direction: Int,
    val steps: Int,
    val atMs: Long,
) {
    val skipMs: Long get() = direction * Whoosh.BASE_MS * steps
}

object Whoosh {
    const val BASE_MS = 10_000L
    const val WINDOW_MS = 850L
    const val MAX_STEPS = 6

    fun burst(previous: WhooshBurst?, direction: Int, nowMs: Long): WhooshBurst {
        val dir = if (direction < 0) -1 else 1
        val steps = if (
            previous != null &&
            previous.direction == dir &&
            nowMs - previous.atMs in 0..WINDOW_MS
        ) {
            (previous.steps + 1).coerceAtMost(MAX_STEPS)
        } else {
            1
        }
        return WhooshBurst(dir, steps, nowMs)
    }

    /** Cards to fly past. One press moves one card. A repeated whoosh flies further. */
    fun stride(burst: WhooshBurst): Int = burst.steps.coerceAtLeast(1)

    fun neighbor(index: Int, count: Int, direction: Int): Int {
        if (count <= 0) return 0
        val step = if (direction < 0) -1 else 1
        return Math.floorMod(index + step, count)
    }

    fun label(burst: WhooshBurst): String {
        val seconds = kotlin.math.abs(burst.skipMs / 1000)
        val arrow = if (burst.direction < 0) "◀" else "▶"
        return "$arrow  whoosh  ${seconds}s"
    }
}
