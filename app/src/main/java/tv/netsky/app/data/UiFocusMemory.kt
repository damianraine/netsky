package tv.netsky.app.data

/** Last D-pad focus id per browse surface — restored when returning from detail or player. */
object UiFocusMemory {
    private val slots = mutableMapOf<String, String>()

    fun remember(key: String, itemId: String) {
        slots[key] = itemId
    }

    fun peek(key: String): String? = slots[key]
}