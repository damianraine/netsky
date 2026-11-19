package tv.netsky.core.catalog

import tv.netsky.core.model.HomeRow
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType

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

/** How the living room is dressed. The shelves and the side menu do not have to agree. */
enum class HouseLook { ORDINARY, HALLOWEEN, BONFIRE, CHRISTMAS }

/**
 * Mid-October through 5 November is Halloween and Bonfire Night.
 * Christmas starts the morning after Bonfire Night and stays up through Twelfth Night.
 * The side menu can open any of them on a Tuesday in June.
 */
object HouseCalendar {
    fun showHalloween(month: Int, day: Int): Boolean = between(month, day, 10, 15, 11, 5)

    fun showBonfire(month: Int, day: Int): Boolean = between(month, day, 10, 15, 11, 5)

    fun showChristmas(month: Int, day: Int): Boolean {
        if (month == 11 && day >= 6) return true
        if (month == 12) return true
        if (month == 1 && day <= 6) return true
        return false
    }

    fun look(month: Int, day: Int): HouseLook = when {
        month == 11 && day in 1..5 -> HouseLook.BONFIRE
        showHalloween(month, day) -> HouseLook.HALLOWEEN
        showChristmas(month, day) -> HouseLook.CHRISTMAS
        else -> HouseLook.ORDINARY
    }

    /**
     * Stations on Surf. Christmas is December through Twelfth Night, not the longer
     * holly season on the shelves. Halloween and Bonfire stay inside their own fortnight.
     */
    fun surfStations(month: Int, day: Int): Set<String> {
        val names = mutableSetOf<String>()
        if (showHalloween(month, day)) names += "Halloween"
        if (month == 11 && day in 1..5) names += "Bonfire Night"
        if (month == 12 || (month == 1 && day <= 6)) names += "Christmas"
        return names
    }

    private fun between(month: Int, day: Int, fromMonth: Int, fromDay: Int, toMonth: Int, toDay: Int): Boolean {
        val value = month * 100 + day
        return value in (fromMonth * 100 + fromDay)..(toMonth * 100 + toDay)
    }
}

/**
 * A seasonal shelf hides a title once it has been watched in the current year.
 * Opening the season from the side menu still finds it. Next year the date no longer matches, so it returns.
 */
/** A play that reached the end counts as watched for this calendar year. */
object WatchedThisYear {
    fun finished(positionMs: Long, runtimeMs: Long?): Boolean {
        val runtime = runtimeMs ?: return false
        if (runtime <= 0L) return false
        return positionMs >= runtime * 9 / 10
    }
}

object SeasonalShelves {
    fun row(id: String, title: String, items: List<MediaItem>, year: Int, matches: (MediaItem) -> Boolean): HomeRow? {
        val visible = items.filter { matches(it) && it.lastPlayedYear != year }.distinctBy { it.id }
        if (visible.isEmpty()) return null
        return HomeRow(id = id, title = title, items = visible)
    }
}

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

    fun inSeason(month: Int, day: Int): Boolean = HouseCalendar.showChristmas(month, day)

    fun matches(item: MediaItem): Boolean {
        val blob = (item.genres + listOfNotNull(item.title, item.seriesName)).joinToString(" ").lowercase()
        if (blob.contains("halloween") || blob.contains("bonfire")) return false
        if (item.genres.any { genre ->
            val name = genre.lowercase()
            name.contains("christmas") || name.contains("xmas") || name == "holiday"
        }) {
            return true
        }
        return titleNeedles.any { blob.contains(it) }
    }

    fun row(items: List<MediaItem>, year: Int? = null): HomeRow? {
        val festive = items
            .filter { matches(it) && (year == null || it.lastPlayedYear != year) }
            .distinctBy { item ->
                if (item.type == MediaType.EPISODE) item.seriesId?.takeIf { it.isNotBlank() } ?: item.id else item.id
            }
        if (festive.isEmpty()) return null
        return HomeRow(id = "christmas", title = "Christmas", items = festive)
    }
}

object Halloween {
    private val titleNeedles = listOf("halloween", "hallowe'en", "pumpkin", "trick or treat", "trick-or-treat")

    fun matches(item: MediaItem): Boolean {
        val blob = (item.genres + listOfNotNull(item.title, item.seriesName)).joinToString(" ").lowercase()
        if (blob.contains("christmas")) return false
        if (item.genres.any { it.contains("halloween", ignoreCase = true) }) return true
        return titleNeedles.any { blob.contains(it) }
    }
}

object Bonfire {
    private val titleNeedles = listOf("bonfire", "guy fawkes", "fawkes", "gunpowder", "fireworks")

    fun matches(item: MediaItem): Boolean {
        val blob = (item.genres + listOfNotNull(item.title, item.seriesName)).joinToString(" ").lowercase()
        if (item.genres.any { it.contains("bonfire", ignoreCase = true) }) return true
        return titleNeedles.any { blob.contains(it) }
    }
}
