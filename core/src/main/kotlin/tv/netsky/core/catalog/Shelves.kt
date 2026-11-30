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

    /** Seasonal Surf stations. Christmas uses the same window as the home Christmas rows. */
    fun surfStations(month: Int, day: Int): Set<String> {
        val names = mutableSetOf<String>()
        if (showHalloween(month, day)) names += "Halloween"
        if (month == 11 && day in 1..5) names += "Bonfire Night"
        if (showChristmas(month, day)) names += "Christmas"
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
        "festive",
        "winter specials",
    )

    /** Jellyfin searches to make sure Home Alone is on the movies row even without a Christmas tag. */
    val extraMovieSearches = listOf("Home Alone", "Home Alone 2")

    /** Jellyfin searches to pull in British Christmas specials the genre shelf might miss. */
    val extraTvSearches = listOf(
        "The Royle Family",
        "Only Fools and Horses",
        "The Inbetweeners",
        "Friday Night Dinner",
        "Gavin and Stacey",
        "Gavin & Stacey",
        "The Vicar of Dibley",
        "Doctor Who Christmas",
        "Mrs Brown's Boys",
        "Ghosts",
        "Not Going Out",
        "Outnumbered",
        "The Snowman",
    )

    private data class TvPick(
        val seriesNeedles: List<String>,
        val episodeNeedles: List<String> = emptyList(),
        val allowSeries: Boolean = false,
    )

    private val tvPriority = listOf(
        TvPick(listOf("royle family"), listOf("christmas", "bun fight", "new year", "queen of sheba", "sheets")),
        TvPick(
            listOf("only fools", "fools and horses"),
            listOf(
                "time on our hands",
                "heroes and villains",
                "jolly boys",
                "christmas",
                "goldrush",
                "danger",
            ),
        ),
        TvPick(listOf("inbetweeners"), listOf("xmas party", "christmas", "present")),
        TvPick(listOf("friday night dinner"), listOf("christmas", "xmas", "zombie", "last supper")),
        TvPick(listOf("gavin"), listOf("christmas", "special", "finale", "eve"), allowSeries = true),
        TvPick(listOf("vicar of dibley", "dibley"), listOf("christmas", "winter", "dibley", "song of songs")),
        TvPick(listOf("doctor who"), listOf("christmas", "xmas", "last christmas", "invasion", "snowmen")),
        TvPick(listOf("mrs brown"), listOf("christmas", "mammy")),
        TvPick(listOf("ghosts"), listOf("christmas", "heist", "heister")),
        TvPick(listOf("not going out"), listOf("christmas", "xmas")),
        TvPick(listOf("outnumbered"), listOf("christmas", "xmas")),
        TvPick(listOf("snowman"), listOf("snowman")),
    )

    val prioritySeriesQueries: List<String> = extraTvSearches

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

    fun isMovieCandidate(item: MediaItem): Boolean {
        if (item.type != MediaType.MOVIE) return false
        if (matches(item)) return true
        val title = item.title.lowercase()
        return extraMovieSearches.any { needle -> title.contains(needle.lowercase()) }
    }

    fun isTvSpecial(item: MediaItem): Boolean {
        if (item.type == MediaType.MOVIE) {
            return item.title.lowercase().contains("snowman")
        }
        if (item.type != MediaType.EPISODE && item.type != MediaType.SERIES) return false
        if (tvPriority.any { it.accepts(item) }) return true
        if (item.type == MediaType.SERIES) {
            val title = item.title.lowercase()
            return (title.contains("christmas") || title.contains("special") || title.contains("finale")) && matches(item)
        }
        if (item.type == MediaType.EPISODE) {
            return isFestiveEpisode(item, prioritySeries = false)
        }
        return false
    }

    fun orderedMovies(items: List<MediaItem>): List<MediaItem> =
        items.filter(::isMovieCandidate).distinctBy { it.id }.sortedWith(movieOrder)

    fun orderedTv(items: List<MediaItem>): List<MediaItem> {
        val pool = items.filter(::isTvSpecial)
        val used = mutableSetOf<String>()
        val picked = mutableListOf<MediaItem>()
        for (pick in tvPriority) {
            val matches = pool.filter { pick.accepts(it) && it.id !in used }.sortedWith(tvOrder)
            picked += matches
            used += matches.map { it.id }
        }
        val extras = pool.filter { it.id !in used }.sortedWith(tvOrder)
        return picked + extras
    }

    fun rows(items: List<MediaItem>, year: Int? = null): List<HomeRow> {
        val tv = shelfRow(
            id = "christmas-tv",
            title = "Christmas TV",
            ordered = orderedTv(items),
            year = year,
        )
        val movies = shelfRow(
            id = "christmas-movies",
            title = "Christmas Movies",
            ordered = orderedMovies(items),
            year = year,
        )
        return listOfNotNull(tv, movies)
    }

    fun row(items: List<MediaItem>, year: Int? = null): HomeRow? {
        val merged = orderedTv(items) + orderedMovies(items)
        val festive = merged
            .filter { year == null || it.lastPlayedYear != year }
            .distinctBy { it.id }
        if (festive.isEmpty()) return null
        return HomeRow(id = "christmas", title = "Christmas", items = festive)
    }

    private fun shelfRow(id: String, title: String, ordered: List<MediaItem>, year: Int?): HomeRow? {
        val visible = ordered
            .filter { year == null || it.lastPlayedYear != year }
            .distinctBy { it.id }
        if (visible.isEmpty()) return null
        return HomeRow(id = id, title = title, items = visible)
    }

    private val movieOrder = compareBy<MediaItem>(
        { item -> if (item.title.lowercase().contains("home alone")) 0 else 1 },
        { it.title.lowercase() },
    )

    private val tvOrder = compareBy<MediaItem>(
        { it.seriesName?.lowercase() ?: it.title.lowercase() },
        { it.seasonNumber ?: 0 },
        { it.episodeNumber ?: 0 },
        { it.title.lowercase() },
    )

    private fun TvPick.accepts(item: MediaItem): Boolean {
        val series = item.seriesName.orEmpty().lowercase()
        val title = item.title.lowercase()
        if (!seriesNeedles.any { needle -> series.contains(needle) || title.contains(needle) }) return false
        if (item.type == MediaType.SERIES) {
            if (!allowSeries) return false
            return episodeNeedles.isEmpty() || episodeNeedles.any { title.contains(it) }
        }
        if (item.type != MediaType.EPISODE && item.type != MediaType.MOVIE) return false
        if (item.type == MediaType.EPISODE) {
            if (isSpecialsSeason(item.seasonNumber)) return true
            if (festiveAirDate(item.premiere)) return true
            if (episodeNeedles.any { title.contains(it) || festiveText(item).contains(it) }) return true
            return matches(item) && hasFestiveTitle(item)
        }
        if (episodeNeedles.isEmpty()) return matches(item)
        return episodeNeedles.any { title.contains(it) } || matches(item)
    }

    private fun isFestiveEpisode(item: MediaItem, prioritySeries: Boolean): Boolean {
        if (item.type != MediaType.EPISODE) return false
        if (prioritySeries(item) != null) return false
        if (isSpecialsSeason(item.seasonNumber) && (festiveAirDate(item.premiere) || hasFestiveTitle(item))) return true
        if (festiveAirDate(item.premiere) && hasFestiveTitle(item)) return true
        if (matches(item) && hasFestiveTitle(item)) return true
        return false
    }

    private fun prioritySeries(item: MediaItem): TvPick? =
        tvPriority.firstOrNull { pick ->
            val series = item.seriesName.orEmpty().lowercase()
            pick.seriesNeedles.any { needle -> series.contains(needle) }
        }

    private fun festiveText(item: MediaItem): String =
        listOfNotNull(item.title, item.seriesName, item.overview).joinToString(" ").lowercase()

    private fun hasFestiveTitle(item: MediaItem): Boolean =
        titleNeedles.any { listOfNotNull(item.title, item.seriesName).joinToString(" ").lowercase().contains(it) }

    private fun isSpecialsSeason(season: Int?): Boolean = season == 0

    /** Late-December premiere dates, typical for UK Christmas specials in Jellyfin. */
    fun festiveAirDate(premiere: String?): Boolean {
        if (premiere.isNullOrBlank()) return false
        val parts = premiere.take(10).split("-")
        if (parts.size != 3) return false
        val month = parts[1].toIntOrNull() ?: return false
        val day = parts[2].toIntOrNull() ?: return false
        if (month == 12 && day >= 20) return true
        if (month == 1 && day <= 1) return true
        return false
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
