package tv.netsky.core.showcase

import tv.netsky.core.NetSkyInfo
import tv.netsky.core.catalog.Christmas
import tv.netsky.core.catalog.HouseCalendar
import tv.netsky.core.catalog.LiveGuide
import tv.netsky.core.catalog.OnDemandCatalog
import tv.netsky.core.catalog.RetroInput
import tv.netsky.core.catalog.RetroPlanner
import tv.netsky.core.model.Airing
import tv.netsky.core.model.ChannelSort
import tv.netsky.core.model.CollectionKind
import tv.netsky.core.model.GuideSnapshot
import tv.netsky.core.model.Library
import tv.netsky.core.model.LibraryPage
import tv.netsky.core.model.LiveChannel
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.model.NetSkySettings
import tv.netsky.core.model.OnDemandHome
import tv.netsky.core.model.OnDemandSettings
import tv.netsky.core.model.RetroChannel
import tv.netsky.core.model.RetroSettings
import tv.netsky.core.model.safeWindowHours
import tv.netsky.core.model.toOptions
/**
 * Original sample catalogue so the Fire TV UI can be explored before a server is connected.
 * None of these titles are real programmes.
 */
object ShowcaseCatalog {
    const val MOVIE_LIBRARY = "showcase-movies"
    const val SHOW_LIBRARY = "showcase-shows"
    const val SERVER_NAME = "Preview"

    private data class Film(
        val slug: String,
        val title: String,
        val year: Int,
        val minutes: Int,
        val rating: Float,
        val certificate: String,
        val genres: List<String>,
        val overview: String,
    )

    private val films = listOf(
        Film("neon-harbor", "Neon Harbor", 2024, 118, 8.4f, "12", listOf("Science Fiction", "Thriller"), "A courier maps a flooded city by the colour of its neon, until the lights start answering back."),
        Film("last-lighthouse", "The Last Lighthouse", 2019, 104, 7.9f, "PG", listOf("Drama"), "Two keepers on a rock that is slowly disappearing argue about who gets to switch the lamp off."),
        Film("paper-planets", "Paper Planets", 2016, 96, 8.1f, "PG", listOf("Adventure", "Family"), "A classroom builds a solar system out of scrap paper and then has to go and fetch one of the moons."),
        Film("salt-static", "Salt & Static", 2021, 110, 7.2f, "15", listOf("Mystery", "Thriller"), "A late-night radio host keeps a storm on the air long after the transmitter should have failed."),
        Film("low-orbit", "Low Orbit Club", 2023, 128, 8.0f, "12", listOf("Science Fiction"), "The cheapest seats on a tourist rocket turn out to be the only ones with a view of the rescue."),
        Film("marigold", "Marigold Station", 2011, 101, 7.4f, "PG", listOf("Romance", "Comedy"), "Everyone who misses the last train from Marigold Station falls a little bit in love."),
        Film("glass-orchard", "Glass Orchard", 2008, 142, 8.3f, "12", listOf("Drama"), "A family harvests fruit from trees that shatter if anyone tells the truth before dusk."),
        Film("night-bus", "Night Bus 73", 2018, 88, 7.1f, "15", listOf("Thriller"), "The 73 only runs when the city is asleep, and tonight it has one passenger too many."),
        Film("kings-thursday", "Kings of Thursday", 1998, 115, 7.8f, "12", listOf("Comedy"), "A bowling team with nothing to lose bets the league trophy on a single impossible spare."),
        Film("velvet-circuit", "Velvet Circuit", 2004, 132, 8.2f, "15", listOf("Crime", "Drama"), "A tailor sews secrets into evening coats and then has to unpick one of his own."),
        Film("summer-wires", "Summer of Wires", 2020, 99, 6.9f, "PG", listOf("Comedy"), "Three cousins try to start a radio station in a shed that is already on fire, socially."),
        Film("quiet-atlas", "The Quiet Atlas", 2015, 151, 8.6f, "PG", listOf("Adventure"), "A mapmaker discovers a coastline that only exists for people who have never been homesick."),
        Film("red-balcony", "Red Balcony", 1994, 107, 7.5f, "12", listOf("Drama", "Romance"), "A summer sublet comes with a balcony, a piano, and the previous tenant's unfinished argument."),
        Film("echo-market", "Echo Market", 2022, 93, 7.0f, "15", listOf("Mystery"), "In a market where the stalls sell sounds, somebody is buying back a voice that was never for sale."),
        Film("northwater", "Northwater", 2001, 124, 7.7f, "12", listOf("Mystery", "Drama"), "A ferry town notices that the lake is returning things in the wrong decade."),
        Film("small-fires", "A Map of Small Fires", 2017, 86, 7.3f, "PG", listOf("Drama"), "A baker leaves a trail of warm windows across a city that has forgotten how to be kind."),
    )

    private data class Show(
        val slug: String,
        val title: String,
        val year: Int,
        val genres: List<String>,
        val overview: String,
        val episodes: List<String>,
        val minutes: Int,
    )

    private val shows = listOf(
        Show(
            slug = "harbor-co",
            title = "Harbor & Co.",
            year = 2022,
            genres = listOf("Drama"),
            overview = "A family salvage firm keeps the harbour working, mostly by refusing to throw anything away.",
            episodes = listOf("The Bell", "Low Tide Ledger", "Auntie Mae's Crane", "Winter Mooring"),
            minutes = 46,
        ),
        Show(
            slug = "switchboard",
            title = "Switchboard",
            year = 1999,
            genres = listOf("Comedy"),
            overview = "The night shift at a telephone exchange connects the wrong people and then has to live with it.",
            episodes = listOf("Hold Please", "Wrong Number, Right Rain", "The Midnight Directory"),
            minutes = 24,
        ),
        Show(
            slug = "violet-line",
            title = "The Violet Line",
            year = 2025,
            genres = listOf("Science Fiction"),
            overview = "A commuter train that runs between two Tuesdays picks up passengers who have already arrived.",
            episodes = listOf("Carriage Four", "Tickets Home", "The Driver's Tuesday"),
            minutes = 52,
        ),
    )

    fun movies(): List<MediaItem> = films.mapIndexed { index, film ->
        film.asMovie(resumeMs = if (index == 0) 23 * 60_000L else if (index == 3) 51 * 60_000L else null)
    }

    fun series(): List<MediaItem> = shows.map { it.asSeries() }

    fun episodes(): List<MediaItem> = shows.flatMap { show ->
        show.episodes.mapIndexed { index, title -> show.asEpisode(index + 1, title) }
    }

    fun libraries(): List<Library> = listOf(
        Library(MOVIE_LIBRARY, "Films", CollectionKind.MOVIES),
        Library(SHOW_LIBRARY, "Series", CollectionKind.SHOWS),
    )

    fun home(settings: OnDemandSettings = OnDemandSettings()): OnDemandHome {
        val resume = movies().filter { it.resumePositionMs != null }
        val next = episodes().take(2)
        val rows = OnDemandCatalog.build(
            libraries = libraries(),
            resume = resume,
            nextUp = next,
            latestByLibrary = mapOf(MOVIE_LIBRARY to movies(), SHOW_LIBRARY to series()),
            settings = settings,
        )
        return OnDemandHome(SERVER_NAME, libraries(), rows, preview = true)
    }

    fun libraryPage(libraryId: String, start: Int, limit: Int): LibraryPage {
        val all = when (libraryId) {
            MOVIE_LIBRARY -> movies()
            SHOW_LIBRARY -> series()
            else -> emptyList()
        }
        val safeStart = start.coerceAtLeast(0)
        val slice = all.drop(safeStart).take(limit.coerceAtLeast(0))
        return LibraryPage(slice, all.size, safeStart)
    }

    fun episodesOf(seriesId: String): List<MediaItem> = episodes().filter { it.seriesId == seriesId }

    fun search(query: String): List<MediaItem> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return emptyList()
        return (movies() + series() + episodes()).filter {
            it.title.lowercase().contains(needle) || (it.seriesName?.lowercase()?.contains(needle) == true)
        }
    }

    fun item(id: String): MediaItem? = (movies() + series() + episodes() + christmasPool()).firstOrNull { it.id == id }

    /** Fiction catalogue for preview Christmas rows, not real programmes. */
    fun christmasPool(): List<MediaItem> = listOf(
        MediaItem(
            id = "showcase-home-alone",
            title = "Home Alone",
            type = MediaType.MOVIE,
            overview = "Preview only.",
            year = 1990,
            runtimeMs = 103 * 60_000L,
            genres = listOf("Comedy"),
            artworkSeed = "home-alone".hashCode(),
        ),
        MediaItem(
            id = "showcase-elf",
            title = "Elf",
            type = MediaType.MOVIE,
            overview = "Preview only.",
            year = 2003,
            runtimeMs = 97 * 60_000L,
            genres = listOf("Holiday", "Christmas"),
            artworkSeed = "elf".hashCode(),
        ),
        MediaItem(
            id = "showcase-royle-xmas",
            title = "Christmas with the Royles",
            type = MediaType.EPISODE,
            overview = "Preview only.",
            year = 1999,
            runtimeMs = 48 * 60_000L,
            genres = listOf("Comedy"),
            seriesName = "The Royle Family",
            seriesId = "showcase-series-royle",
            seasonNumber = 0,
            episodeNumber = 1,
            artworkSeed = "royle".hashCode(),
        ),
        MediaItem(
            id = "showcase-fools-jolly",
            title = "The Jolly Boys' Outing",
            type = MediaType.EPISODE,
            overview = "Preview only.",
            year = 1989,
            runtimeMs = 75 * 60_000L,
            genres = listOf("Comedy"),
            seriesName = "Only Fools and Horses",
            seriesId = "showcase-series-fools",
            seasonNumber = 0,
            episodeNumber = 1,
            artworkSeed = "fools".hashCode(),
        ),
        MediaItem(
            id = "showcase-inbetweeners-xmas",
            title = "Xmas Party",
            type = MediaType.EPISODE,
            overview = "Preview only.",
            year = 2010,
            runtimeMs = 24 * 60_000L,
            genres = listOf("Comedy"),
            seriesName = "The Inbetweeners",
            seriesId = "showcase-series-inbetweeners",
            seasonNumber = 3,
            episodeNumber = 1,
            artworkSeed = "inbetweeners-xmas".hashCode(),
        ),
        MediaItem(
            id = "showcase-dibley",
            title = "The Vicar of Dibley Christmas",
            type = MediaType.EPISODE,
            overview = "Preview only.",
            year = 1996,
            runtimeMs = 30 * 60_000L,
            genres = listOf("Comedy"),
            seriesName = "The Vicar of Dibley",
            seriesId = "showcase-series-dibley",
            seasonNumber = 1,
            episodeNumber = 1,
            artworkSeed = "dibley".hashCode(),
        ),
        MediaItem(
            id = "showcase-harbor-xmas",
            title = "Winter Mooring",
            type = MediaType.EPISODE,
            overview = "A regular episode that should not appear on the Christmas TV row.",
            year = 2022,
            runtimeMs = 46 * 60_000L,
            genres = listOf("Drama"),
            seriesName = "Harbor & Co.",
            seriesId = "showcase-series-harbor-co",
            seasonNumber = 1,
            episodeNumber = 4,
            artworkSeed = "harbor-winter".hashCode(),
        ),
    ).filter { Christmas.isMovieCandidate(it) || Christmas.isTvSpecial(it) || Christmas.matches(it) }

    fun retro(settings: RetroSettings = RetroSettings(), month: Int = 12, day: Int = 20): List<RetroChannel> = RetroPlanner.build(
        RetroInput(
            libraries = libraries(),
            itemsByLibrary = mapOf(MOVIE_LIBRARY to movies(), SHOW_LIBRARY to episodes()),
            options = settings.toOptions(),
            shuffleSeed = 20_200_101,
            seasons = HouseCalendar.surfStations(month, day),
        ),
    )

    fun guide(nowEpochSec: Long, settings: NetSkySettings = NetSkySettings()): GuideSnapshot {
        val hours = settings.live.safeWindowHours()
        val windowStart = nowEpochSec - 30 * 60
        val windowEnd = nowEpochSec + hours * 3_600L
        val channels = liveChannels()
        val airings = channels.flatMap { channel -> airingsFor(channel, windowStart, windowEnd) }
        return LiveGuide.assemble(
            serverName = "Preview guide",
            channels = channels,
            airings = airings,
            sort = settings.live.sort,
            windowStartSec = windowStart,
            windowEndSec = windowEnd,
            preview = true,
        )
    }

    fun liveChannels(): List<LiveChannel> = themes.mapIndexed { index, theme ->
        LiveChannel(
            id = "preview-${theme.slug}",
            numberLabel = (index + 1).toString(),
            sortNumber = (index + 1).toDouble(),
            name = theme.name,
            logoPath = null,
        )
    }

    private fun airingsFor(channel: LiveChannel, windowStart: Long, windowEnd: Long): List<Airing> {
        val theme = themes.first { "preview-${it.slug}" == channel.id }
        val durations = theme.durations
        var cursor = alignHour(windowStart) - durations[0]
        var index = (channel.name.hashCode().toLong() and 0x7fff_ffffL).toInt() % theme.titles.size
        val airings = mutableListOf<Airing>()
        while (cursor < windowEnd) {
            val duration = durations[index % durations.size]
            val start = cursor
            val end = cursor + duration
            if (end > windowStart && start < windowEnd) {
                val title = theme.titles[index % theme.titles.size]
                airings += Airing(
                    id = "${channel.id}:$start",
                    channelId = channel.id,
                    title = title,
                    subtitle = theme.tagline,
                    description = "${theme.name} presents $title. ${theme.blurb}",
                    startEpochSec = start,
                    endEpochSec = end,
                    genre = theme.genre,
                )
            }
            cursor = end
            index++
        }
        return airings
    }

    private fun alignHour(epochSec: Long): Long = epochSec - Math.floorMod(epochSec, 3_600L)

    private data class Theme(
        val slug: String,
        val name: String,
        val tagline: String,
        val blurb: String,
        val genre: String,
        val titles: List<String>,
        val durations: List<Long>,
    )

    private val themes = listOf(
        Theme("harbor-one", "Harbor One", "Tonight on Harbor One", "Stories from a city that keeps its lights on for the late ferry.", "Drama", listOf("Open Water", "The Night Desk", "Paper Lanterns", "Second Sitting", "A Quiet Berth"), listOf(3_600, 1_800, 3_600)),
        Theme("night-cinema", "Night Cinema", "After dark", "One feature, no trailers, and a seat that remembers you.", "Drama", listOf("Matinee Ghost", "The Long Take", "Intermission", "Credits in the Rain"), listOf(5_400, 6_300, 4_800)),
        Theme("drift", "Drift", "Slow television", "Landscapes with nowhere particular to be.", "Leisure", listOf("Coast Road", "Glasshouse", "Night Train North", "Reservoir Walk"), listOf(3_600, 2_700)),
        Theme("wire", "Wire News", "The hour", "A newsroom that still checks the spelling.", "News", listOf("The Hour", "Weather Desk", "City Brief", "Markets Late"), listOf(1_800, 900, 1_800)),
        Theme("pitch", "Pitch", "Live and otherwise", "Sport, told by people who stayed for the whole match.", "Sport", listOf("Evening Kickoff", "Extra Time", "The Long Throw", "Clubhouse"), listOf(5_400, 3_600, 1_800)),
        Theme("little-jetty", "Little Jetty", "For small people", "Songs, stories, and a lighthouse that blinks in time.", "Kids", listOf("Boat School", "The Polite Storm", "Button Moon Market", "Nap O'Clock"), listOf(1_200, 1_500, 900)),
        Theme("archive-gold", "Archive Gold", "From the shelves", "Repeats, restored and slightly proud of it.", "Show", listOf("Thursday Playhouse", "The Variety Lamp", "Detective Tuesday", "Studio Two"), listOf(3_000, 3_600, 2_400)),
        Theme("signal", "Signal", "In session", "Bands, broadcasts, and the odd test card that learned a melody.", "Music", listOf("In Session", "Night Frequency", "The B-Side", "Closing Chord"), listOf(2_400, 3_600)),
        Theme("field-notes", "Field Notes", "Outside", "Weather, wildlife, and a presenter who packed the wrong coat.", "Education", listOf("Hedgerow Hour", "High Water", "The Patient Birch", "Star Field"), listOf(3_600, 2_700, 1_800)),
        Theme("late-kitchen", "Late Kitchen", "Supper", "Recipes for people who got home later than they meant to.", "Leisure", listOf("One Pan", "Bread After Ten", "The Spare Egg", "Sunday Leftovers"), listOf(1_800, 2_400)),
        Theme("city-12", "City 12", "Your patch", "Local stories, ferry times, and the forecast for the pier.", "News", listOf("City Desk", "Pier Report", "High Street", "Late Edition"), listOf(1_800, 900, 2_700)),
        Theme("after-dark", "After Dark", "Past midnight", "Conversations that only make sense when the buses have stopped.", "Society", listOf("Open Lines", "The Third Chair", "Insomniacs", "Dawn Chorus"), listOf(3_600, 5_400)),
    )

    private fun Film.asMovie(resumeMs: Long?): MediaItem = MediaItem(
        id = "showcase-$slug",
        title = title,
        type = MediaType.MOVIE,
        overview = overview,
        year = year,
        runtimeMs = minutes * 60_000L,
        communityRating = rating,
        officialRating = certificate,
        genres = genres,
        resumePositionMs = resumeMs,
        playedPercentage = resumeMs?.let { position -> (position.toFloat() / (minutes * 60_000f)) * 100f },
        artworkSeed = title.hashCode(),
    )

    private fun Show.asSeries(): MediaItem = MediaItem(
        id = "showcase-series-$slug",
        title = title,
        type = MediaType.SERIES,
        overview = overview,
        year = year,
        genres = genres,
        childCount = episodes.size,
        artworkSeed = title.hashCode(),
    )

    private fun Show.asEpisode(number: Int, episodeTitle: String): MediaItem = MediaItem(
        id = "showcase-$slug-e$number",
        title = episodeTitle,
        type = MediaType.EPISODE,
        overview = overview,
        year = year,
        runtimeMs = minutes * 60_000L,
        genres = genres,
        seriesName = title,
        seriesId = "showcase-series-$slug",
        seasonNumber = 1,
        episodeNumber = number,
        artworkSeed = "$title$episodeTitle".hashCode(),
    )
}

/** Keeps the preview schedule anchored to the same origin as a real retro lineup. */
fun previewOriginMs(): Long = NetSkyInfo.BROADCAST_ORIGIN_MS
