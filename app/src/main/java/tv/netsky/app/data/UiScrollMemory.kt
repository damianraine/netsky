package tv.netsky.app.data

/** Lazy list/grid scroll anchor for touch navigation (restored when returning from detail or player). */
object UiScrollMemory {
    private val indices = mutableMapOf<String, Int>()
    private val offsets = mutableMapOf<String, Int>()

    fun remember(key: String, index: Int, offset: Int) {
        indices[key] = index
        offsets[key] = offset
    }

    fun peek(key: String): Pair<Int, Int>? {
        val index = indices[key] ?: return null
        return index to (offsets[key] ?: 0)
    }
}