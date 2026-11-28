package tv.netsky.core.catalog

import tv.netsky.core.model.Airing
import tv.netsky.core.model.BroadcastSlot
import tv.netsky.core.model.ChannelSort
import tv.netsky.core.model.GuideChannel
import tv.netsky.core.model.GuideSnapshot
import tv.netsky.core.model.HomeRow
import tv.netsky.core.model.Library
import tv.netsky.core.model.LiveChannel
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.model.OnDemandSettings
import tv.netsky.core.model.RetroChannel
import tv.netsky.core.model.RetroChannelKind
import tv.netsky.core.model.RetroOptions
import tv.netsky.core.model.TeletextColor
import tv.netsky.core.model.isVideo
import tv.netsky.core.text.decadeLabel
import tv.netsky.core.util.floorMod
import kotlin.random.Random

object OnDemandCatalog {
    fun build(
        libraries: List<Library>,
        resume: List<MediaItem>,
        nextUp: List<MediaItem>,
        latestByLibrary: Map<String, List<MediaItem>>,
        settings: OnDemandSettings,
    ): List<HomeRow> {
        val hidden = settings.hiddenLibraryIds.toSet()
        val rows = mutableListOf<HomeRow>()
        if (settings.continueWatching) {
            val items = resume.filter { (it.resumePositionMs ?: 0L) >= settings.resumeThresholdMs }
            if (items.isNotEmpty()) rows += HomeRow("resume", "Continue Watching", items)
        }
        if (settings.nextUp && nextUp.isNotEmpty()) {
            rows += HomeRow("nextup", "Next Up", nextUp)
        }
        libraries.filter { it.id !in hidden && it.kind.isVideo }.forEach { library ->
            val items = latestByLibrary[library.id].orEmpty()
            if (items.isNotEmpty()) {
                rows += HomeRow(id = "lib-${library.id}", title = library.name, items = items, libraryId = library.id)
            }
        }
        return arrange(rows, settings.homeOrder)
    }

    /** Puts saved row ids first and leaves any new row where it already was. */
    fun arrange(rows: List<HomeRow>, order: List<String>): List<HomeRow> {
        if (order.isEmpty() || rows.size < 2) return rows
        val rank = order.withIndex().associate { it.value to it.index }
        return rows.withIndex()
            .sortedBy { (place, row) -> rank[row.id] ?: (order.size + place) }
            .map { it.value }
    }
}

object LiveGuide {
    fun assemble(
        serverName: String,
        channels: List<LiveChannel>,
        airings: List<Airing>,
        sort: ChannelSort,
        windowStartSec: Long,
        windowEndSec: Long,
        preview: Boolean,
    ): GuideSnapshot {
        val grouped = airings
            .filter { it.endEpochSec > windowStartSec && it.startEpochSec < windowEndSec }
            .groupBy { it.channelId }
        val sorted = when (sort) {
            ChannelSort.NUMBER -> channels.sortedWith(compareBy({ it.sortNumber }, { it.name.lowercase() }))
            ChannelSort.NAME -> channels.sortedBy { it.name.lowercase() }
        }
        val lanes = sorted.map { channel ->
            GuideChannel(
                channel = channel,
                airings = grouped[channel.id].orEmpty().sortedBy { it.startEpochSec },
            )
        }
        return GuideSnapshot(
            serverName = serverName,
            channels = lanes,
            windowStartEpochSec = windowStartSec,
            windowEndEpochSec = windowEndSec,
            preview = preview,
        )
    }
}

data class RetroInput(
    val libraries: List<Library>,
    val itemsByLibrary: Map<String, List<MediaItem>>,
    val options: RetroOptions = RetroOptions(),
    val shuffleSeed: Int = 20_200_101,
    /** Seasonal station names that are allowed today. Empty skips Christmas, Halloween, and Bonfire. */
    val seasons: Set<String> = setOf("Christmas", "Halloween", "Bonfire Night"),
)

/**
 * Builds themed Surf channels from Jellyfin library metadata — comedies, seasons, genres, decades, kids, Friends.
 */
object RetroPlanner {
    const val INDEX_PAGE = 100
    const val MAX_PAGE = 899
    const val CHANNEL_LIMIT = 8_000

    private val DECADE_ORDER = listOf("1990s", "1980s", "2000s", "1970s", "2010s", "1960s")
    private val GENRE_STATIONS = listOf(
        "Action" to "High stakes, all night",
        "Sci-Fi" to "Strange worlds and what-ifs",
        "Drama" to "Stories with weight",
        "Crime" to "Cases, clues, and double-crosses",
        "Horror" to "Lights low, volume up",
        "Documentary" to "True tales from the library",
        "Sitcoms" to "Living rooms and one-liners",
    )

    fun build(input: RetroInput): List<RetroChannel> {
        val options = input.options
        val requested = options.maxItemsPerChannel
        // 40 is the old hidden default. Saved settings still say 40, which dropped most of a library.
        val cap = if (requested <= 40) CHANNEL_LIMIT else requested.coerceIn(1, CHANNEL_LIMIT)
        val channels = mutableListOf<RetroChannel>()

        fun add(
            name: String,
            tagline: String,
            kind: RetroChannelKind,
            color: TeletextColor,
            items: List<MediaItem>,
            preserveOrder: Boolean,
            limit: Int = cap,
            minItems: Int = SurfCatalogue.MIN_CHANNEL_ITEMS,
            minShows: Int = SurfCatalogue.MIN_SHOWS,
        ) {
            val page = INDEX_PAGE + channels.size + 1
            if (page > MAX_PAGE) return
            val cleaned = items
                .asSequence()
                .filter { it.type == MediaType.MOVIE || it.type == MediaType.EPISODE }
                .filter { it.id.isNotBlank() }
                .distinctBy { it.id }
                .toList()
            if (!SurfCatalogue.enoughForChannel(cleaned, minItems = minItems, minShows = minShows)) return
            val lined = if (preserveOrder) cleaned else SurfCatalogue.interleaveByShow(cleaned)
            val capped = lined.take(limit.coerceIn(1, CHANNEL_LIMIT))
            if (capped.isEmpty()) return
            channels += RetroChannel(
                number = channels.size + 1,
                page = page,
                name = name.uppercase(),
                tagline = tagline.uppercase(),
                kind = kind,
                color = color,
                items = capped,
            )
        }

        val pool = input.itemsByLibrary.values.flatten().distinctBy { it.id }
        val episodes = pool.filter { it.type == MediaType.EPISODE }
        val movies = pool.filter { it.type == MediaType.MOVIE }

        add(
            "Comedy",
            "Sitcoms and laughter",
            RetroChannelKind.GENRE,
            TeletextColor.YELLOW,
            pool.filter { SurfShows.comedy(it) },
            preserveOrder = false,
            limit = CHANNEL_LIMIT,
        )

        if ("Christmas" in input.seasons) {
            val festiveMovies = Christmas.orderedMovies(pool)
            val festiveTv = Christmas.orderedTv(pool)
            add("Xmas Movies", "Festive films", RetroChannelKind.GENRE, TeletextColor.GREEN, festiveMovies, preserveOrder = true)
            add("Xmas TV", "British Christmas specials", RetroChannelKind.GENRE, TeletextColor.GREEN, festiveTv, preserveOrder = true)
        }
        if ("Halloween" in input.seasons) {
            add("Halloween", "Halloween", RetroChannelKind.GENRE, TeletextColor.MAGENTA, pool.filter { Halloween.matches(it) }, preserveOrder = false)
        }
        if ("Bonfire Night" in input.seasons) {
            add("Bonfire Night", "Bonfire night", RetroChannelKind.GENRE, TeletextColor.RED, pool.filter { Bonfire.matches(it) }, preserveOrder = false)
        }

        if (options.groupByDecade) {
            val byDecade = linkedMapOf<String, MutableList<MediaItem>>()
            pool.forEach { item ->
                if (item.type != MediaType.MOVIE && item.type != MediaType.EPISODE) return@forEach
                val label = decadeLabel(item.year) ?: return@forEach
                byDecade.getOrPut(label) { mutableListOf() }.add(item)
            }
            val decadeKeys = (DECADE_ORDER + byDecade.keys.sorted()).distinct()
            decadeKeys.forEach { label ->
                val items = byDecade[label].orEmpty()
                add(
                    name = "The $label",
                    tagline = "Broadcast from the $label",
                    kind = RetroChannelKind.DECADE,
                    color = TeletextColor.GREEN,
                    items = items,
                    preserveOrder = false,
                    minItems = SurfCatalogue.MIN_DECADE_ITEMS,
                )
            }
        }

        if (options.groupByGenre) {
            val claimed = HashSet<String>()
            GENRE_STATIONS.forEach { (label, tagline) ->
                val items = pool.filter { item ->
                    if (item.type != MediaType.MOVIE && item.type != MediaType.EPISODE) return@filter false
                    if (claimed.contains(item.id)) return@filter false
                    SurfShows.surfGenre(item, label)
                }
                if (items.isEmpty()) return@forEach
                add(label, tagline, RetroChannelKind.GENRE, TeletextColor.YELLOW, items, preserveOrder = false)
                items.forEach { claimed += it.id }
            }
            val extras = linkedMapOf<String, MutableList<MediaItem>>()
            pool.forEach { item ->
                if (item.type != MediaType.MOVIE && item.type != MediaType.EPISODE) return@forEach
                if (claimed.contains(item.id)) return@forEach
                item.genres.forEach { genre ->
                    val key = genre.trim()
                    if (key.isEmpty() || key.equals("Comedy", ignoreCase = true)) return@forEach
                    extras.getOrPut(key) { mutableListOf() }.add(item)
                }
            }
            extras.entries
                .sortedByDescending { it.value.size }
                .take(options.maxGenreChannels.coerceIn(0, 24))
                .forEach { (genre, items) ->
                    if (GENRE_STATIONS.any { it.first.equals(genre, ignoreCase = true) }) return@forEach
                    if (items.none { it.id !in claimed }) return@forEach
                    val fresh = items.filter { it.id !in claimed }
                    add(genre, "A night of $genre", RetroChannelKind.GENRE, TeletextColor.YELLOW, fresh, preserveOrder = false)
                    fresh.forEach { claimed += it.id }
                }
        }

        addKidsChannels(pool, ::add)

        fun orderedShow(match: (String) -> Boolean): List<MediaItem> = episodes
            .filter { match(it.seriesName.orEmpty()) }
            .sortedWith(compareBy({ it.seasonNumber ?: 0 }, { it.episodeNumber ?: 0 }, { it.title }))
        add(
            "Friends",
            "Every episode",
            RetroChannelKind.SERIES,
            TeletextColor.MAGENTA,
            orderedShow(SurfShows::friends),
            preserveOrder = true,
            limit = CHANNEL_LIMIT,
            minItems = 1,
            minShows = 1,
        )

        if (options.groupByLibrary) {
            input.libraries.filter { it.kind.isVideo }.forEach { library ->
                add(
                    name = library.name,
                    tagline = "From your ${library.name} library",
                    kind = RetroChannelKind.LIBRARY,
                    color = TeletextColor.CYAN,
                    items = input.itemsByLibrary[library.id].orEmpty(),
                    preserveOrder = false,
                )
            }
        }
        if (options.includeShorts) {
            add(
                "Night Light",
                "Under 90 minutes",
                RetroChannelKind.SHORTS,
                TeletextColor.WHITE,
                movies.filter { (it.runtimeMs ?: Long.MAX_VALUE) < 90 * 60_000L },
                preserveOrder = false,
            )
        }
        if (options.includeEpics) {
            add(
                "Double Feature",
                "Over 140 minutes",
                RetroChannelKind.EPICS,
                TeletextColor.RED,
                movies.filter { (it.runtimeMs ?: 0L) >= 140 * 60_000L },
                preserveOrder = false,
            )
        }
        if (options.includeSurprise) {
            val shuffled = movies.shuffled(Random(input.shuffleSeed))
            add("Surprise", "Shuffled from your libraries", RetroChannelKind.SURPRISE, TeletextColor.BLUE, shuffled, preserveOrder = true)
        }
        return channels
    }

    private fun addKidsChannels(
        pool: List<MediaItem>,
        add: (
            name: String,
            tagline: String,
            kind: RetroChannelKind,
            color: TeletextColor,
            items: List<MediaItem>,
            preserveOrder: Boolean,
            limit: Int,
            minItems: Int,
        ) -> Unit,
    ) {
        val safe = pool.filter { SurfShows.childSafe(it) }
        val animation = safe.filter { SurfShows.animation(it) && !SurfShows.adultRated(it) }
        val littleOnes = safe.filter { item ->
            SurfShows.youngKids(item) && !SurfShows.animationOnly(item)
        }
        val family = safe.filter { item ->
            SurfShows.familyKids(item) && !SurfShows.animationOnly(item) && !SurfShows.youngKids(item)
        }
        add(
            "Cartoon Carnival",
            "Colourful animation",
            RetroChannelKind.GENRE,
            TeletextColor.CYAN,
            animation,
            false,
            CHANNEL_LIMIT,
            SurfCatalogue.MIN_CHANNEL_ITEMS,
        )
        add(
            "Little Legends",
            "Stories for the smallest",
            RetroChannelKind.GENRE,
            TeletextColor.CYAN,
            littleOnes,
            false,
            CHANNEL_LIMIT,
            SurfCatalogue.MIN_CHANNEL_ITEMS,
        )
        add(
            "Saturday Morning",
            "Cartoons and weekend shows",
            RetroChannelKind.GENRE,
            TeletextColor.CYAN,
            (family + animation).distinctBy { it.id },
            false,
            CHANNEL_LIMIT,
            SurfCatalogue.MIN_CHANNEL_ITEMS,
        )
    }

    fun zap(channels: List<RetroChannel>, currentNumber: Int, delta: Int): RetroChannel? {
        if (channels.isEmpty()) return null
        val index = channels.indexOfFirst { it.number == currentNumber }.let { if (it < 0) 0 else it }
        return channels[floorMod(index + delta, channels.size)]
    }

    fun byPage(channels: List<RetroChannel>, page: Int): RetroChannel? {
        if (page == INDEX_PAGE) return null
        return channels.firstOrNull { it.page == page }
    }
}

object SurfCatalogue {
    /** Enough episodes for a long guide, without letting the start of the alphabet fill the memory. */
    const val EPISODE_CEILING = 12_000
    const val MIN_CHANNEL_ITEMS = 8
    const val MIN_SHOWS = 3
    const val MIN_DECADE_ITEMS = 6

    fun enoughForChannel(items: List<MediaItem>, minItems: Int = MIN_CHANNEL_ITEMS, minShows: Int = MIN_SHOWS): Boolean {
        if (items.size < minItems) return false
        val shows = items.mapNotNull { it.seriesName?.trim()?.takeIf { name -> name.isNotEmpty() } }.distinct()
        return if (shows.isEmpty()) items.size >= minItems else shows.size >= minShows
    }

    /**
     * Keeps every show. A single SortName walk fills a ceiling with the A's and never reaches the rest.
     * Under the ceiling, every episode stays. Over it, each show gives up the same number.
     */
    fun fairEpisodes(perShow: List<List<MediaItem>>, ceiling: Int = EPISODE_CEILING): List<MediaItem> {
        val groups = perShow.map { group ->
            group.filter { it.type == MediaType.EPISODE && it.id.isNotBlank() }
        }.filter { it.isNotEmpty() }
        if (groups.isEmpty() || ceiling < 1) return emptyList()
        val total = groups.sumOf { it.size }
        val share = if (total <= ceiling) Int.MAX_VALUE else (ceiling / groups.size).coerceAtLeast(1)
        val seen = HashSet<String>()
        val kept = ArrayList<MediaItem>(minOf(total, ceiling))
        for (group in groups) {
            var taken = 0
            for (item in group) {
                if (taken >= share) break
                if (seen.add(item.id)) {
                    kept += item
                    taken++
                }
            }
        }
        return kept
    }

    /** A saved Surf list that never leaves A or B is the old first page, not the library. */
    fun earlyAlphabetStub(channels: List<RetroChannel>): Boolean {
        if (oneLetterStub(channels)) return true
        val shows = surfShows(channels)
        if (shows.size < 8) return false
        val letters = shows.mapNotNull { channel -> channel.name.firstOrNull { it.isLetter() } }.toSet()
        return letters.isNotEmpty() && letters.all { it == 'A' || it == 'B' }
    }

    private fun surfShows(channels: List<RetroChannel>): List<RetroChannel> = channels.filter { channel ->
        channel.kind == RetroChannelKind.SERIES &&
            channel.name != "FRIENDS" &&
            channel.name != "INBETWEENERS"
    }

    /** A saved Surf list whose marathons are all the same letter is the old first page, not the library. */
    fun oneLetterStub(channels: List<RetroChannel>): Boolean {
        val shows = surfShows(channels)
        if (shows.size < 6) return false
        val letters = shows.mapNotNull { channel -> channel.name.firstOrNull { it.isLetter() } }.toSet()
        return letters.size == 1
    }

    /** Walks shows A, then B, then Z, then the next A, so a long load is not stuck on the start of the alphabet. */
    fun byLetter(items: List<MediaItem>): List<MediaItem> {
        if (items.size < 2) return items
        val buckets = items.groupBy { item ->
            item.title.trim().firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'
        }
        val keys = buckets.keys.sorted()
        val out = ArrayList<MediaItem>(items.size)
        var round = 0
        while (out.size < items.size) {
            var grew = false
            for (key in keys) {
                val bucket = buckets.getValue(key)
                if (round < bucket.size) {
                    out += bucket[round]
                    grew = true
                }
            }
            if (!grew) break
            round++
        }
        return out
    }

    /**
     * Saved Surf lists from older builds — single-show marathons, merged Christmas, or comedy not leading the guide.
     */
    fun legacySavedLineup(channels: List<RetroChannel>): Boolean {
        if (channels.isEmpty()) return false
        if (earlyAlphabetStub(channels) || oneLetterStub(channels)) return true
        if (channels.any { it.name == "INBETWEENERS" }) return true
        if (channels.any { it.name == "CHRISTMAS" } && channels.none { it.name == "XMAS MOVIES" || it.name == "XMAS TV" }) {
            return true
        }
        val strayMarathons = channels.filter { channel ->
            channel.kind == RetroChannelKind.SERIES && channel.name != "FRIENDS"
        }
        if (strayMarathons.isNotEmpty()) return true
        if (channels.any { it.name == "COMEDY" } && channels.first().name != "COMEDY") return true
        return false
    }

    fun worthKeeping(previous: List<RetroChannel>, next: List<RetroChannel>): Boolean {
        if (next.isEmpty()) return false
        if (previous.isEmpty() || legacySavedLineup(previous)) return true
        if (themedLineupLooksValid(next)) return true
        return next.sumOf { it.items.size } > previous.sumOf { it.items.size }
    }

    fun themedLineupLooksValid(channels: List<RetroChannel>): Boolean {
        if (channels.isEmpty()) return false
        if (channels.first().name != "COMEDY") return false
        val series = channels.filter { it.kind == RetroChannelKind.SERIES }
        return series.all { it.name == "FRIENDS" }
    }

    /** After Reset Surf or an upgrade, always take a freshly built themed list over stale state. */
    fun acceptAfterReset(previous: List<RetroChannel>, next: List<RetroChannel>): Boolean = worthKeeping(previous, next)

    /** Round-robin across shows so the same series is less likely to play back-to-back inside a channel. */
    fun interleaveByShow(items: List<MediaItem>): List<MediaItem> {
        if (items.size < 2) return items
        val buckets = items.groupBy { item ->
            when (item.type) {
                MediaType.EPISODE -> item.seriesName?.trim().orEmpty().ifBlank { item.title }
                else -> item.title
            }.lowercase()
        }
        val keys = buckets.keys.sorted()
        val out = ArrayList<MediaItem>(items.size)
        var round = 0
        while (out.size < items.size) {
            var grew = false
            for (key in keys) {
                val bucket = buckets.getValue(key)
                if (round < bucket.size) {
                    out += bucket[round]
                    grew = true
                }
            }
            if (!grew) break
            round++
        }
        return out
    }
}

object SurfShows {
    private val KID_GENRES = listOf("kids", "children", "family", "animation", "animated", "pre-school", "preschool")
    private val YOUNG_RATINGS = setOf("u", "g", "tv-y", "tv-y7", "tv-g", "e", "all")
    private val FAMILY_RATINGS = setOf("u", "pg", "g", "tv-y", "tv-y7", "tv-g", "tv-pg", "e", "all")
    private val ADULT_RATINGS = setOf("18", "r", "nc-17", "nc17", "tv-ma", "ma", "15", "16")

    fun friends(name: String): Boolean {
        val cleaned = name.trim().lowercase()
        return cleaned == "friends" || cleaned.startsWith("friends (") || cleaned.startsWith("friends:")
    }

    fun inbetweeners(name: String): Boolean {
        val cleaned = name.lowercase().replace(" ", "").replace("-", "")
        return "inbetweeners" in cleaned
    }

    fun comedy(item: MediaItem): Boolean {
        if (item.genres.none { it.contains("comedy", ignoreCase = true) }) return false
        return item.type == MediaType.EPISODE || item.type == MediaType.MOVIE
    }

    fun surfGenre(item: MediaItem, label: String): Boolean = when (label.lowercase()) {
        "sci-fi" -> item.genres.any { genre ->
            val name = genre.lowercase()
            name.contains("sci") || name.contains("science fiction")
        }
        "sitcoms" -> {
            item.type == MediaType.EPISODE && item.genres.any { genre ->
                val name = genre.lowercase()
                name.contains("sitcom") || name.contains("comedy")
            }
        }
        else -> item.genres.any { it.equals(label, ignoreCase = true) || it.contains(label, ignoreCase = true) }
    }

    fun normalizedRating(raw: String?): String? = raw
        ?.trim()
        ?.lowercase()
        ?.removePrefix("uk-")
        ?.removePrefix("gb-")
        ?.removePrefix("us-")

    fun adultRated(item: MediaItem): Boolean {
        val rating = normalizedRating(item.officialRating) ?: return false
        if (rating in ADULT_RATINGS) return true
        if (rating.contains("18")) return true
        return rating == "ma" || rating.endsWith("-ma")
    }

    fun childSafe(item: MediaItem): Boolean {
        if (adultRated(item)) return false
        if (item.genres.any { genre -> KID_GENRES.any { kid -> genre.contains(kid, ignoreCase = true) } }) return true
        val rating = normalizedRating(item.officialRating) ?: return false
        if (rating in FAMILY_RATINGS) return true
        if (rating.startsWith("tv-y")) return true
        return false
    }

    fun animation(item: MediaItem): Boolean =
        item.genres.any { it.contains("animation", ignoreCase = true) || it.contains("animated", ignoreCase = true) }

    fun animationOnly(item: MediaItem): Boolean = animation(item) &&
        item.genres.none { genre -> genre.contains("family", ignoreCase = true) || genre.contains("kids", ignoreCase = true) }

    fun youngKids(item: MediaItem): Boolean {
        val rating = normalizedRating(item.officialRating)
        if (rating != null && rating in YOUNG_RATINGS) return true
        return item.genres.any { genre ->
            val name = genre.lowercase()
            name.contains("kids") || name.contains("children") || name.contains("pre-school") || name.contains("preschool")
        }
    }

    fun familyKids(item: MediaItem): Boolean {
        if (!childSafe(item)) return false
        return item.genres.any { genre ->
            val name = genre.lowercase()
            name.contains("family") || name.contains("kids") || name.contains("children")
        }
    }
}

object VirtualBroadcast {
    private const val FALLBACK_RUNTIME_MS = 45 * 60_000L

    fun onAir(items: List<MediaItem>, nowEpochMs: Long, originEpochMs: Long): tv.netsky.core.model.BroadcastSlot? {
        if (items.isEmpty()) return null
        val durations = items.map { (it.runtimeMs ?: FALLBACK_RUNTIME_MS).coerceAtLeast(60_000L) }
        val cycle = durations.sum()
        if (cycle <= 0L) return null
        val elapsed = floorMod(nowEpochMs - originEpochMs, cycle)
        var cursor = 0L
        for (index in items.indices) {
            val duration = durations[index]
            if (elapsed < cursor + duration) {
                val offset = elapsed - cursor
                val start = nowEpochMs - offset
                return tv.netsky.core.model.BroadcastSlot(
                    item = items[index],
                    startEpochMs = start,
                    endEpochMs = start + duration,
                    offsetMs = offset,
                )
            }
            cursor += duration
        }
        return null
    }

    fun upNext(items: List<MediaItem>, nowEpochMs: Long, originEpochMs: Long): MediaItem? {
        val slot = onAir(items, nowEpochMs, originEpochMs) ?: return null
        if (items.size == 1) return items.first()
        val index = items.indexOfFirst { it.id == slot.item.id }
        if (index < 0) return items.first()
        return items[floorMod(index + 1, items.size)]
    }
}

/**
 * A 12-hour Surf schedule. Each block shuffles the channel, lays the titles end to end,
 * and the next block shuffles again. A film that starts before the boundary plays out.
 */
object SurfSchedule {
    const val BLOCK_MS = 12L * 60L * 60L * 1000L
    private const val FALLBACK_RUNTIME_MS = 45 * 60_000L

    fun blockStart(nowEpochMs: Long, originEpochMs: Long = 0L): Long {
        if (originEpochMs <= 0L) return nowEpochMs - floorMod(nowEpochMs, BLOCK_MS)
        val elapsed = nowEpochMs - originEpochMs
        val blocks = if (elapsed >= 0) elapsed / BLOCK_MS else 0L
        return originEpochMs + blocks * BLOCK_MS
    }

    fun lineup(
        items: List<MediaItem>,
        blockStartMs: Long,
        channelNumber: Int,
        originEpochMs: Long = 0L,
    ): List<MediaItem> {
        if (items.size <= 1) return items
        val aligned = blockStart(blockStartMs, originEpochMs)
        val mix = channelNumber.toLong() * 0x5DEECE66DL
        val seed = if (originEpochMs <= 0L) {
            aligned xor mix
        } else {
            aligned xor mix xor (originEpochMs * 1_315_423_911L)
        }
        return items.shuffled(Random(seed))
    }

    fun guide(
        items: List<MediaItem>,
        channelNumber: Int,
        nowEpochMs: Long,
        originEpochMs: Long = 0L,
    ): List<BroadcastSlot> {
        if (items.isEmpty()) return emptyList()
        return block(items, channelNumber, blockStart(nowEpochMs, originEpochMs), originEpochMs)
    }

    fun onAir(slots: List<BroadcastSlot>, nowEpochMs: Long): BroadcastSlot? {
        val slot = slots.firstOrNull { nowEpochMs >= it.startEpochMs && nowEpochMs < it.endEpochMs } ?: return null
        return slot.copy(offsetMs = (nowEpochMs - slot.startEpochMs).coerceAtLeast(0L))
    }

    fun following(
        items: List<MediaItem>,
        channelNumber: Int,
        slotStartMs: Long,
        originEpochMs: Long = 0L,
    ): BroadcastSlot? {
        if (items.isEmpty()) return null
        val block = blockStart(slotStartMs, originEpochMs)
        val mine = block(items, channelNumber, block, originEpochMs)
        val index = mine.indexOfFirst { it.startEpochMs == slotStartMs }
        if (index in 0 until mine.lastIndex) return mine[index + 1]
        return block(items, channelNumber, block + BLOCK_MS, originEpochMs).firstOrNull()
    }

    private fun block(
        items: List<MediaItem>,
        channelNumber: Int,
        blockStartMs: Long,
        originEpochMs: Long,
    ): List<BroadcastSlot> {
        val ordered = lineup(items, blockStartMs, channelNumber, originEpochMs)
        if (ordered.isEmpty()) return emptyList()
        val blockEnd = blockStartMs + BLOCK_MS
        val found = ArrayList<BroadcastSlot>()
        var cursor = blockStartMs
        var index = 0
        val limit = ordered.size * 64
        while (cursor < blockEnd && index < limit) {
            val item = ordered[index % ordered.size]
            val duration = (item.runtimeMs ?: FALLBACK_RUNTIME_MS).coerceAtLeast(60_000L)
            found += BroadcastSlot(item, cursor, cursor + duration, 0L)
            cursor += duration
            index++
        }
        return found
    }
}

/**
 * Three-digit teletext page entry. Fire TV number keys feed this one digit at a time.
 */
class TeletextBuffer {
    private val digits = StringBuilder()

    fun push(digit: Int): Int? {
        if (digit !in 0..9) return null
        digits.append(digit)
        if (digits.length >= 3) {
            val page = digits.toString().toInt()
            digits.clear()
            return page
        }
        return null
    }

    fun clear() {
        digits.clear()
    }

    fun partial(): String = digits.toString()
}

object TeletextPages {
    fun isValid(page: Int): Boolean = page in 100..899
}
