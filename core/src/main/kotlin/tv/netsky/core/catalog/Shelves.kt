package tv.netsky.core.catalog

import tv.netsky.core.model.HomeRow
import tv.netsky.core.model.MediaItem

/**
 * Genre rows built only from titles the server already handed over.
 * A genre needs a few titles before it earns a shelf, so one stray tag does not open an empty row.
 */
object GenreShelves {
    fun rows(items: List<MediaItem>, maxGenres: Int = 6, minItems: Int = 2): List<HomeRow> {
        val grouped = linkedMapOf<String, MutableList<MediaItem>>()
        items.forEach { item ->
            item.genres.forEach { genre ->
                val name = genre.trim()
                if (name.isEmpty()) return@forEach
                val bucket = grouped.getOrPut(name) { mutableListOf() }
                if (bucket.none { it.id == item.id }) bucket += item
            }
        }
        return grouped.entries
            .filter { it.value.size >= minItems }
            .sortedByDescending { it.value.size }
            .take(maxGenres.coerceAtLeast(0))
            .map { (name, list) -> HomeRow(id = "genre-$name", title = name, items = list.toList()) }
    }
}

/**
 * The December shelf. Only titles that are actually Christmas: a Christmas film,
 * a Christmas series, or a Christmas episode. The rest of the library stays where it was.
 */
object Christmas {
    private val titleNeedles = listOf(
        "christmas",
        "xmas",
        "x-mas",
        "yuletide",
        "nativity",
        "noel",
        "noël",
        "claus",
    )

    fun inSeason(month: Int): Boolean = month == 12

    fun matches(item: MediaItem): Boolean {
        val blob = (item.genres + listOfNotNull(item.title, item.seriesName)).joinToString(" ").lowercase()
        if (blob.contains("halloween")) return false
        if (item.genres.any { genre ->
            val name = genre.lowercase()
            name.contains("christmas") || name.contains("xmas") || name == "holiday"
        }) {
            return true
        }
        return titleNeedles.any { blob.contains(it) }
    }

    fun row(items: List<MediaItem>): HomeRow? {
        val festive = items.filter(::matches).distinctBy { it.id }
        if (festive.isEmpty()) return null
        return HomeRow(id = "christmas", title = "Christmas", items = festive)
    }
}
