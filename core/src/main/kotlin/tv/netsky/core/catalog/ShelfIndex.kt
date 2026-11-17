package tv.netsky.core.catalog

/** The A–Z rail on the Movies and Shows pages. "All" means no letter filter. */
object ShelfIndex {
    val letters: List<String> = listOf("All") + ('A'..'Z').map { it.toString() } + listOf("#")

    fun letter(title: String): String {
        val mark = title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()
        return when {
            mark == null -> "#"
            mark in 'A'..'Z' -> mark.toString()
            else -> "#"
        }
    }
}
