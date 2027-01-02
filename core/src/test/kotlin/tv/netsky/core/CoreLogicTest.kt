package tv.netsky.core

import tv.netsky.core.catalog.EndSeasonWarning
import tv.netsky.core.catalog.Bonfire
import tv.netsky.core.catalog.Christmas
import tv.netsky.core.net.SignInText
import tv.netsky.core.catalog.GenreShelves
import tv.netsky.core.catalog.Halloween
import tv.netsky.core.catalog.HouseCalendar
import tv.netsky.core.catalog.HouseLook
import tv.netsky.core.catalog.WatchedThisYear
import tv.netsky.core.catalog.Whoosh
import tv.netsky.core.catalog.LiveGuide
import tv.netsky.core.catalog.OnDemandCatalog
import tv.netsky.core.model.HomeRow
import tv.netsky.core.catalog.RetroInput
import tv.netsky.core.catalog.RetroPlanner
import tv.netsky.core.catalog.SurfCatalogue
import tv.netsky.core.catalog.SurfPlayback
import tv.netsky.core.playback.PlaybackErrorMessages
import tv.netsky.core.playback.PlaybackRecovery
import tv.netsky.core.playback.PlaybackStartPosition
import tv.netsky.core.playback.SubtitleSelection
import tv.netsky.core.catalog.SurfSchedule
import tv.netsky.core.catalog.SurfShows
import tv.netsky.core.catalog.TeletextBuffer
import tv.netsky.core.catalog.TeletextPages
import tv.netsky.core.catalog.VirtualBroadcast
import tv.netsky.core.plex.PlexHeaders
import tv.netsky.core.plex.PlexParsing
import tv.netsky.core.plex.PlexUrls
import tv.netsky.core.jellyfin.ImageKind
import tv.netsky.core.jellyfin.JellyfinAuthHeader
import tv.netsky.core.jellyfin.JellyfinDiscovery
import tv.netsky.core.jellyfin.JellyfinParsing
import tv.netsky.core.jellyfin.JellyfinPlayback
import tv.netsky.core.jellyfin.JellyfinPlaybackReport
import tv.netsky.core.jellyfin.JellyfinItemPages
import tv.netsky.core.jellyfin.JellyfinUrls
import tv.netsky.core.jellyfin.ParsedItems
import tv.netsky.core.jellyfin.PlaybackReportKind
import tv.netsky.core.plex.PlexPages
import tv.netsky.core.catalog.BrowseCache
import tv.netsky.core.jellyfin.StreamRequest
import tv.netsky.core.model.Airing
import tv.netsky.core.model.ChannelSort
import tv.netsky.core.model.CollectionKind
import tv.netsky.core.model.Library
import tv.netsky.core.model.LiveChannel
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.model.PlayKind
import tv.netsky.core.model.NetSkySettings
import tv.netsky.core.model.OnDemandSettings
import tv.netsky.core.model.RetroChannel
import tv.netsky.core.model.RetroChannelKind
import tv.netsky.core.model.RetroOptions
import tv.netsky.core.model.RetroSettings
import tv.netsky.core.model.TeletextColor
import tv.netsky.core.model.ServerVault
import tv.netsky.core.model.StoredJellyfin
import tv.netsky.core.model.StoredTvHeadend
import tv.netsky.core.model.safeJellyfinPort
import tv.netsky.core.model.safeTvhPort
import tv.netsky.core.model.toOptions
import tv.netsky.core.net.BasicAuth
import tv.netsky.core.net.HttpDigest
import tv.netsky.core.net.Ipv4Subnets
import tv.netsky.core.net.LogRedactor
import tv.netsky.core.net.ServerAddress
import tv.netsky.core.showcase.ShowcaseCatalog
import tv.netsky.core.store.SettingsCodec
import tv.netsky.core.store.VaultCodec
import tv.netsky.core.text.Clocks
import tv.netsky.core.text.Durations
import tv.netsky.core.text.Ratings
import tv.netsky.core.text.decadeLabel
import tv.netsky.core.update.ReleaseVersion
import tv.netsky.core.tvheadend.TvHeadendParsing
import tv.netsky.core.tvheadend.TvHeadendUrls
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoreLogicTest {
    @Test
    fun discoveryMessageMatchesTheOfficialClient() {
        assertEquals("who is JellyfinServer?", JellyfinDiscovery.MESSAGE)
        assertEquals(7359, JellyfinDiscovery.PORT)
    }

    @Test
    fun parsesJellyfinDiscoveryResponse() {
        val raw = """{"Address":"http://192.168.1.20:8096/","Id":"abc","Name":"Harbor"}"""
        val found = JellyfinDiscovery.parse(raw)
        assertNotNull(found)
        assertEquals("http://192.168.1.20:8096", found.baseUrl)
        assertEquals("Harbor", found.name)
        assertEquals("abc", found.id)
        assertTrue(found.needsPassword)
    }

    @Test
    fun rejectsBrokenDiscoveryPayloads() {
        assertNull(JellyfinDiscovery.parse("not json"))
        assertNull(JellyfinDiscovery.parse("""{"Name":"Nope"}"""))
        assertNull(JellyfinDiscovery.parse(""))
    }

    @Test
    fun parsesJellyfinPublicInfoAndLogin() {
        val info = JellyfinParsing.parsePublicInfo("""{"ServerName":"Harbor","Version":"10.10.0","Id":"srv"}""")
        assertEquals("Harbor", info?.name)
        assertEquals("10.10.0", info?.version)
        val login = JellyfinParsing.parseLogin(
            """{"AccessToken":"secret-token","ServerId":"srv","User":{"Id":"user-1","Name":"ada"}}""",
        )
        assertEquals("user-1", login?.userId)
        assertEquals("secret-token", login?.accessToken)
        assertNull(JellyfinParsing.parseLogin("""{"User":{"Id":"u","Name":"a"}}"""))
    }

    @Test
    fun parsesItemsAndSkipsGarbageEntries() {
        val raw = """
            {
              "Items": [
                {
                  "Id": "m1",
                  "Name": "Neon Harbor",
                  "Type": "Movie",
                  "ProductionYear": 2024,
                  "RunTimeTicks": 600000000,
                  "CommunityRating": 8.25,
                  "Genres": ["Science Fiction"],
                  "ImageTags": {"Primary": "tag1"},
                  "BackdropImageTags": ["back1"],
                  "UserData": {"PlaybackPositionTicks": 300000000, "PlayedPercentage": 12.5},
                  "MediaSources": [{"Id": "src1"}]
                },
                {"Name": "broken"}
              ],
              "TotalRecordCount": 40
            }
        """.trimIndent()
        val parsed = JellyfinParsing.parseItems(raw)
        assertEquals(1, parsed.items.size)
        assertEquals(40, parsed.total)
        val item = parsed.items.first()
        assertEquals(MediaType.MOVIE, item.type)
        assertEquals(60_000L, item.runtimeMs)
        assertEquals(30_000L, item.resumePositionMs)
        assertEquals("src1", item.mediaSourceId)
        assertEquals("tag1", item.primaryTag)
    }

    @Test
    fun parsesCastAndPictureFacts() {
        val raw = """
            {
              "Items": [{
                "Id": "ep1",
                "Name": "Chapter One",
                "Type": "Episode",
                "People": [
                  {"Id": "p1", "Name": "Millie", "Role": "Eleven", "Type": "Actor", "PrimaryImageTag": "face"},
                  {"Id": "p2", "Name": "Composer", "Type": "Composer"}
                ],
                "MediaSources": [{
                  "Id": "src",
                  "MediaStreams": [
                    {"Type": "Video", "Codec": "h264", "Height": 404},
                    {"Type": "Audio", "DisplayTitle": "English AAC stereo"},
                    {"Type": "Subtitle", "DisplayTitle": "English"},
                    {"Type": "Subtitle", "DisplayTitle": "Spanish"}
                  ]
                }]
              }]
            }
        """.trimIndent()
        val item = JellyfinParsing.parseItems(raw).items.first()
        assertEquals(2, item.people.size)
        assertEquals("Millie", item.people.first().name)
        assertEquals("Eleven", item.people.first().role)
        assertEquals("404p", item.resolution)
        assertEquals("H264", item.videoCodec)
        assertEquals("English AAC stereo", item.audioLabel)
        assertEquals("English", item.subtitleLabel)
        assertEquals(1, item.subtitleExtra)
    }

    @Test
    fun parsesLibrariesByCollectionType() {
        val raw = """
            {"Items":[
              {"Id":"a","Name":"Films","CollectionType":"movies","Type":"CollectionFolder"},
              {"Id":"b","Name":"Songs","CollectionType":"music","Type":"CollectionFolder"}
            ]}
        """.trimIndent()
        val libraries = JellyfinParsing.parseLibraries(raw)
        assertEquals(CollectionKind.MOVIES, libraries[0].kind)
        assertEquals(CollectionKind.MUSIC, libraries[1].kind)
    }

    @Test
    fun streamUrlsCarryNoSecrets() {
        val direct = JellyfinUrls.stream(
            StreamRequest("http://host:8096/", "movie 1", "src", startMs = 1500, compatible = false),
        )
        assertTrue(direct.startsWith("http://host:8096/Videos/movie+1/stream?"))
        assertTrue(direct.contains("Static=true"))
        assertTrue(direct.contains("StartTimeTicks=15000000"))
        assertFalse(direct.contains("api_key"))
        assertFalse(direct.contains("Token"))
        val hls = JellyfinUrls.stream(
            StreamRequest("http://host:8096", "m1", null, compatible = true),
        )
        assertTrue(hls.endsWith(".m3u8") || hls.contains("master.m3u8"))
        assertFalse(hls.contains("StartTimeTicks"))
        val image = JellyfinUrls.image("http://host:8096", "m1", ImageKind.BACKDROP, "t", 1280)
        assertTrue(image.contains("/Images/Backdrop"))
        assertFalse(image.contains("api_key"))
    }

    @Test
    fun subtitlesStayOffByDefault() {
        assertNull(SubtitleSelection.jellyfinSubtitleStreamIndex())
        assertTrue(SubtitleSelection.shouldDisableTextTracks(null))
        assertFalse(SubtitleSelection.shouldDisableTextTracks(SubtitleSelection.ManualChoice("English")))
        assertEquals(7, SubtitleSelection.ignoredFlagsWhenOff())
        assertEquals(0, SubtitleSelection.ignoredFlagsWhenOn())
        val direct = JellyfinUrls.stream(
            StreamRequest(
                baseUrl = "http://host:8096",
                itemId = "movie",
                mediaSourceId = "src",
                startMs = 5_000,
                compatible = false,
                audioStreamIndex = 1,
            ),
        )
        assertFalse(direct.contains("SubtitleStreamIndex", ignoreCase = true))
        val body = JellyfinPlayback.requestJson("user-1", startMs = 0)
        assertFalse(body.contains("SubtitleStreamIndex", ignoreCase = true))
    }

    @Test
    fun authHeaderOmitsTokenUntilPresent() {
        val anonymous = JellyfinAuthHeader.build("device-1")
        assertFalse(anonymous.contains("Token="))
        assertTrue(anonymous.contains("Client=\"NetSky\""))
        val signedIn = JellyfinAuthHeader.build("device-1", token = "abc")
        assertTrue(signedIn.contains("Token=\"abc\""))
        assertFalse(JellyfinAuthHeader.build("bad\"id").contains("bad\"id"))
    }

    @Test
    fun playbackReportUsesTheRightPathAndTicks() {
        assertEquals("Sessions/Playing", JellyfinPlaybackReport.path(PlaybackReportKind.START))
        assertEquals("Sessions/Playing/Progress", JellyfinPlaybackReport.path(PlaybackReportKind.PROGRESS))
        val body = JellyfinPlaybackReport.body(
            itemId = "m1",
            mediaSourceId = "src",
            positionMs = 2500,
            playSessionId = "play-1",
            kind = PlaybackReportKind.PROGRESS,
            paused = false,
            directPlay = true,
        )
        assertTrue(body.contains("\"PositionTicks\":25000000"))
        assertTrue(body.contains("DirectPlay"))
        assertTrue(body.contains("TimeUpdate"))
        assertFalse(body.contains("secret"))
    }

    @Test
    fun catalogHidesEmptyAndNonVideoLibraries() {
        val movies = Library("movies", "Films", CollectionKind.MOVIES)
        val music = Library("music", "Songs", CollectionKind.MUSIC)
        val hidden = Library("old", "Old", CollectionKind.MOVIES)
        val rows = OnDemandCatalog.build(
            libraries = listOf(movies, music, hidden),
            resume = listOf(movie("a", resume = 2_000), movie("b", resume = 30_000)),
            nextUp = listOf(movie("c")),
            latestByLibrary = mapOf("movies" to listOf(movie("d")), "old" to listOf(movie("e"))),
            settings = OnDemandSettings(hiddenLibraryIds = listOf("old"), resumeThresholdMs = 15_000),
        )
        assertEquals(listOf("Continue Watching", "Next Up", "Films"), rows.map { it.title })
        assertEquals(listOf("b"), rows.first().items.map { it.id })
    }

    @Test
    fun parsesTvHeadendChannelsEventsAndGenres() {
        val channels = TvHeadendParsing.parseChannels(
            """
            {"entries":[
              {"uuid":"c1","name":"Harbor One","number":1,"enabled":true,"icon_public_url":"imagecache/1","tags":["ent","sport"]},
              {"uuid":"c2","name":"City","number":"12.1","enabled":true},
              {"uuid":"c3","name":"Off","number":3,"enabled":false}
            ]}
            """.trimIndent(),
        )
        assertEquals(2, channels.size)
        assertEquals("1", channels[0].numberLabel)
        assertEquals(1.0, channels[0].sortNumber)
        assertEquals("12.1", channels[1].numberLabel)
        assertEquals(listOf("ent", "sport"), channels[0].bouquets)
        val named = TvHeadendParsing.applyBouquetNames(channels, mapOf("ent" to "Entertainment"))
        assertEquals(listOf("Entertainment", "sport"), named[0].bouquets)
        val events = TvHeadendParsing.parseEvents(
            """
            {"entries":[
              {"eventId":9,"channelUuid":"c1","start":100,"stop":160,"title":"Open Water","genre":[16]},
              {"eventId":10,"channelUuid":"c1","start":50,"stop":40,"title":"Bad"}
            ]}
            """.trimIndent(),
        )
        assertEquals(1, events.size)
        assertEquals("Drama", events.first().genre)
        assertEquals("9", events.first().id)
        assertEquals(
            "http://tv.local:9981/imagecache/1",
            TvHeadendUrls.icon("http://tv.local:9981/", "imagecache/1"),
        )
        val stream = TvHeadendUrls.stream("http://tv.local:9981", "c 1", "pass")
        assertEquals("http://tv.local:9981/stream/channel/c%201?profile=pass", stream)
        assertFalse(stream.contains("password"))
    }

    @Test
    fun serverInfoFallsBackWhenTheNameIsMissing() {
        val info = TvHeadendParsing.parseServerInfo("""{"sw_version":"4.3"}""", "Living room")
        assertEquals("Living room", info?.name)
        assertEquals("4.3", info?.version)
    }

    @Test
    fun guideSortsAndFindsWhatIsOnNow() {
        val channels = listOf(
            LiveChannel("b", "2", 2.0, "Beta"),
            LiveChannel("a", "1", 1.0, "Alpha"),
        )
        val airings = listOf(
            Airing("1", "a", "Now", startEpochSec = 90, endEpochSec = 150, genre = "News"),
            Airing("2", "a", "Next", startEpochSec = 150, endEpochSec = 200),
            Airing("3", "a", "Outside", startEpochSec = 10, endEpochSec = 20),
        )
        val guide = LiveGuide.assemble("TV", channels, airings, ChannelSort.NUMBER, 80, 180, false)
        assertEquals(listOf("Alpha", "Beta"), guide.channels.map { it.channel.name })
        assertEquals(2, guide.channels[0].airings.size)
        val nowNext = guide.channels[0].nowAndNext(100)
        assertEquals("Now", nowNext.now?.title)
        assertEquals("Next", nowNext.next?.title)
        assertEquals(0.16f, nowNext.now?.progress(100)!!, 0.02f)
        val byName = LiveGuide.assemble("TV", channels, emptyList(), ChannelSort.NAME, 0, 10, true)
        assertEquals(listOf("Alpha", "Beta"), byName.channels.map { it.channel.name })
    }

    @Test
    fun retroPlannerBuildsStableChannelsAndWrapsZapping() {
        val movies = Library("movies", "Films", CollectionKind.MOVIES)
        val shows = Library("shows", "Series", CollectionKind.SHOWS)
        val comedyEpisodes = (1..4).flatMap { show ->
            (1..3).map { index ->
                episode("c$show-$index", "Comedy Show $show", 1, index).copy(genres = listOf("Comedy"))
            }
        }
        val dramaEpisodes = (1..4).map { index ->
            episode("d$index", "Drama Show $index", 1, index).copy(genres = listOf("Drama"))
        }
        val input = RetroInput(
            libraries = listOf(movies, shows),
            itemsByLibrary = mapOf(
                "movies" to listOf(
                    movie("m1", "Neon Harbor", year = 2024, minutes = 118, genres = listOf("Science Fiction")),
                    movie("m2", "Night Bus", year = 1998, minutes = 80, genres = listOf("Thriller")),
                    movie("m3", "Glass Orchard", year = 2008, minutes = 150, genres = listOf("Drama")),
                    movie("m4", "Laugh Riot", year = 1994, minutes = 95, genres = listOf("Comedy")),
                ) + (1..6).map { index ->
                    movie("90$index", "Nineties Pic $index", year = 1991 + index % 8, genres = listOf("Drama"))
                } + (1..10).map { index ->
                    movie("sf$index", "Star Tale $index", year = 2010, genres = listOf("Science Fiction"))
                },
                "shows" to comedyEpisodes + dramaEpisodes + listOf(
                    episode("e1", "Harbor & Co.", 1, 2),
                    episode("e2", "Harbor & Co.", 1, 1),
                ),
            ),
            options = RetroOptions(),
            shuffleSeed = 7,
        )
        val channels = RetroPlanner.build(input)
        assertEquals(101, channels.first().page)
        assertEquals(channels.map { it.page }.distinct().size, channels.size)
        assertEquals("COMEDY", channels.first().name)
        assertTrue(channels.any { it.name == "FILMS" })
        assertTrue(channels.any { it.name == "SCI-FI" })
        assertTrue(channels.any { it.name == "THE 1990S" })
        assertTrue(channels.none { it.name == "HARBOR & CO." })
        assertEquals(channels.first().number, RetroPlanner.zap(channels, channels.last().number, 1)?.number)
        assertNull(RetroPlanner.byPage(channels, RetroPlanner.INDEX_PAGE))
        assertEquals(channels.first(), RetroPlanner.byPage(channels, 101))
        val again = RetroPlanner.build(input)
        assertEquals(channels.map { it.name to it.items.map { item -> item.id } }, again.map { it.name to it.items.map { item -> item.id } })
        val quiet = RetroPlanner.build(input.copy(options = RetroOptions(
            groupByLibrary = false,
            groupByGenre = false,
            groupByDecade = false,
            seriesMarathons = false,
            includeShorts = false,
            includeEpics = false,
            includeSurprise = false,
        )))
        assertEquals("COMEDY", quiet.first().name)
        val many = (1..50).map { movie("m$it", "Title $it", minutes = 100) }
        val full = RetroPlanner.build(
            RetroInput(
                libraries = listOf(Library("movies", "Films", CollectionKind.MOVIES)),
                itemsByLibrary = mapOf("movies" to many),
                options = RetroOptions(
                    groupByLibrary = false,
                    groupByGenre = false,
                    groupByDecade = false,
                    seriesMarathons = false,
                    includeShorts = false,
                    includeEpics = false,
                    includeSurprise = false,
                ),
            ),
        )
        assertTrue(full.isEmpty())
        val spread = SurfCatalogue.fairEpisodes(
            listOf(
                (1..100).map { episode("a$it", "Abbott", 1, it) },
                (1..100).map { episode("m$it", "Midnight", 1, it) },
                (1..100).map { episode("z$it", "Zoo", 1, it) },
            ),
            ceiling = 30,
        )
        assertEquals(setOf("Abbott", "Midnight", "Zoo"), spread.mapNotNull { it.seriesName }.toSet())
        assertEquals(30, spread.size)
        assertEquals(4, SurfCatalogue.fairEpisodes(listOf((1..4).map { episode("o$it", "Only", 1, it) }), ceiling = 30).size)
        fun marathon(name: String) = RetroChannel(1, 101, name, "", RetroChannelKind.SERIES, TeletextColor.MAGENTA, emptyList())
        val stub = listOf(marathon("FRIENDS")) + (1..6).map { marathon("A SHOW $it") }
        assertTrue(SurfCatalogue.oneLetterStub(stub))
        assertFalse(SurfCatalogue.oneLetterStub(listOf("ALPHA", "BRAVO", "CHARLIE", "DELTA", "ECHO", "FOXTROT").map { marathon(it) }))
        assertTrue(SurfCatalogue.worthKeeping(stub, listOf(marathon("ALPHA"), marathon("ZOO"))))
        val early = ('A'..'B').flatMap { letter -> (1..5).map { marathon("$letter SHOW $it") } }
        assertTrue(SurfCatalogue.earlyAlphabetStub(early))
        assertEquals(
            listOf("A", "M", "Z", "A2"),
            SurfCatalogue.byLetter(listOf(movie("1", "A"), movie("2", "A2"), movie("3", "M"), movie("4", "Z"))).map { it.title },
        )
        val resume = HomeRow("resume", "Continue Watching", emptyList())
        val films = HomeRow("lib-films", "Films", emptyList())
        val showRow = HomeRow("lib-shows", "Shows", emptyList())
        assertEquals(
            listOf("Films", "Continue Watching", "Shows"),
            OnDemandCatalog.arrange(listOf(resume, films, showRow), listOf("lib-films", "resume")).map { it.title },
        )
        val festiveInput = input.copy(
            itemsByLibrary = mapOf(
                "movies" to (1..8).map { index ->
                    movie("xmas$index", "Festive Film $index", genres = listOf("Christmas", "Holiday"))
                } + movie("cm", "Christmas Comedy", genres = listOf("Comedy")),
                "shows" to (1..4).flatMap { show ->
                    (1..3).map { index ->
                        episode("fx$show-$index", "Festive Comedy $show", 1, index).copy(genres = listOf("Comedy"))
                    }
                },
            ),
            options = RetroOptions(
                groupByLibrary = false,
                groupByGenre = false,
                groupByDecade = false,
                seriesMarathons = false,
                includeShorts = false,
                includeEpics = false,
                includeSurprise = false,
            ),
        )
        val festive = RetroPlanner.build(festiveInput)
        assertEquals("COMEDY", festive.first().name)
        assertTrue(festive.any { it.name == "XMAS MOVIES" })
        val outOfSeason = RetroPlanner.build(festiveInput.copy(seasons = emptySet()))
        assertTrue(outOfSeason.none { it.name == "XMAS MOVIES" || it.name == "XMAS TV" })
    }

    @Test
    fun virtualBroadcastJoinsMidProgrammeAndLoops() {
        val items = listOf(movie("a", minutes = 10), movie("b", minutes = 10))
        val slot = VirtualBroadcast.onAir(items, nowEpochMs = 15 * 60_000L, originEpochMs = 0)
        assertNotNull(slot)
        assertEquals("b", slot.item.id)
        assertEquals(5 * 60_000L, slot.offsetMs)
        assertTrue(slot.startEpochMs <= 15 * 60_000L && 15 * 60_000L < slot.endEpochMs)
        assertEquals("a", VirtualBroadcast.upNext(items, 15 * 60_000L, 0)?.id)
        val wrapped = assertNotNull(VirtualBroadcast.onAir(items, nowEpochMs = 25 * 60_000L, originEpochMs = 0))
        assertEquals("a", wrapped.item.id)
        assertEquals(5 * 60_000L, wrapped.offsetMs)
        assertNull(VirtualBroadcast.onAir(emptyList(), 0, 0))
        val negative = VirtualBroadcast.onAir(items, nowEpochMs = -5 * 60_000L, originEpochMs = 0)
        assertNotNull(negative)
        assertTrue(negative.offsetMs >= 0)
    }

    @Test
    fun surfThemedLineupFriendsKidsAndDecades() {
        val kidsCartoon = listOf("Toon Town", "Jelly Jam", "Rocket Pups").flatMap { show ->
            (1..3).map { index ->
                episode("kid-$show-$index", show, 1, index).copy(
                    genres = listOf("Animation", "Kids"),
                    officialRating = "TV-Y7",
                )
            }
        }
        val adultCartoon = episode("adult", "Midnight Toons", 1, 1).copy(
            genres = listOf("Animation"),
            officialRating = "TV-MA",
        )
        val nineties = (1..8).map { index ->
            movie("90$index", "Nineties $index", year = 1994, genres = listOf("Drama"))
        }
        val input = RetroInput(
            libraries = emptyList(),
            itemsByLibrary = mapOf(
                "shows" to listOf(
                    episode("f1", "Friends", 1, 2).copy(genres = listOf("Comedy")),
                    episode("f2", "Friends", 1, 1).copy(genres = listOf("Comedy")),
                    episode("i1", "The Inbetweeners", 2, 1).copy(genres = listOf("Comedy")),
                    episode("c1", "Parks and Recreation", 1, 1).copy(genres = listOf("Comedy")),
                    episode("c1b", "Parks and Recreation", 1, 2).copy(genres = listOf("Comedy")),
                    episode("c1c", "Parks and Recreation", 1, 3).copy(genres = listOf("Comedy")),
                    episode("c2", "Arrested Development", 1, 2).copy(genres = listOf("Comedy")),
                    episode("c2b", "Arrested Development", 1, 3).copy(genres = listOf("Comedy")),
                    episode("c2c", "Arrested Development", 1, 4).copy(genres = listOf("Comedy")),
                    episode("c3", "Frasier", 1, 3).copy(genres = listOf("Comedy")),
                    episode("c3b", "Frasier", 1, 4).copy(genres = listOf("Comedy")),
                    episode("c3c", "Frasier", 1, 5).copy(genres = listOf("Comedy")),
                    episode("d1", "The Wire", 1, 1).copy(genres = listOf("Drama")),
                    movie("m", "Comedy Movie", genres = listOf("Comedy")),
                ) + kidsCartoon + listOf(adultCartoon),
                "movies" to nineties,
            ),
            options = RetroOptions(
                groupByLibrary = false,
                groupByGenre = true,
                groupByDecade = true,
                seriesMarathons = true,
                includeShorts = false,
                includeEpics = false,
                includeSurprise = false,
            ),
        )
        val channels = RetroPlanner.build(input)
        val names = channels.map { it.name }
        assertEquals("COMEDY", names.first())
        assertEquals(1, names.count { it == "FRIENDS" })
        assertTrue(names.none { it == "INBETWEENERS" })
        assertTrue(channels.none { it.kind == RetroChannelKind.SERIES && it.name != "FRIENDS" })
        assertEquals(listOf("f2", "f1"), channels.first { it.name == "FRIENDS" }.items.map { it.id })
        val comedy = channels.first { it.name == "COMEDY" }
        assertTrue(comedy.items.any { it.id == "m" })
        assertTrue(comedy.items.any { it.id == "c1" || it.id == "c1b" })
        assertTrue(comedy.items.none { it.id == "d1" })
        assertTrue(names.contains("THE 1990S"))
        val cartoon = channels.firstOrNull { it.name == "CARTOON CARNIVAL" }
        assertNotNull(cartoon)
        assertTrue(cartoon.items.none { it.id == "adult" })
        assertTrue(SurfShows.friends("Friends (1994)"))
        assertFalse(SurfShows.friends("Friends with Benefits"))
        assertTrue(SurfShows.adultRated(adultCartoon))
        assertTrue(SurfShows.adultRated(adultCartoon.copy(officialRating = "18")))
        val interleaved = SurfCatalogue.interleaveByShow(
            listOf(
                episode("a1", "Alpha", 1, 1),
                episode("a2", "Alpha", 1, 2),
                episode("b1", "Bravo", 1, 1),
            ),
        )
        assertNotEquals("Alpha", interleaved[1].seriesName)
    }

    @Test
    fun surfChristmasStationsFollowHomeSeasonThroughNovember() {
        val festive = (1..8).map { index ->
            movie("x$index", "Festive $index", genres = listOf("Christmas", "Holiday"))
        }
        val comedy = (1..4).flatMap { show ->
            (1..3).map { ep ->
                episode("c$show-$ep", "Laughs $show", 1, ep).copy(genres = listOf("Comedy"))
            }
        }
        val input = RetroInput(
            libraries = emptyList(),
            itemsByLibrary = mapOf("movies" to festive, "shows" to comedy),
            options = RetroOptions(
                groupByLibrary = false,
                groupByGenre = false,
                groupByDecade = false,
                seriesMarathons = false,
                includeShorts = false,
                includeEpics = false,
                includeSurprise = false,
            ),
            seasons = HouseCalendar.surfStations(11, 28),
        )
        val channels = RetroPlanner.build(input)
        val names = channels.map { it.name }
        assertEquals("COMEDY", names.first())
        assertTrue(names.indexOf("XMAS MOVIES") > names.indexOf("COMEDY"))
        assertTrue(names.contains("XMAS MOVIES"))
    }

    @Test
    fun releaseNotesDriveContinuousUpdater() {
        val body = """
            versionName: 1.7.34
            versionCode: 43

            Built from abc.
        """.trimIndent()
        val parsed = ReleaseVersion.parseReleaseNotes(body)
        assertNotNull(parsed)
        assertEquals(43, parsed!!.code)
        assertEquals("1.7.34", parsed.name)
        assertFalse(ReleaseVersion.shouldDownload(43, parsed))
        assertTrue(ReleaseVersion.shouldDownload(28, parsed))
        assertFalse(ReleaseVersion.shouldDownload(44, parsed))
        assertTrue(ReleaseVersion.shouldDownload(29, parsed))
    }

    @Test
    fun surfPlaybackBlocksUserSeekButNotOnDemand() {
        assertFalse(SurfPlayback.allowsUserSeek(PlayKind.RETRO))
        assertTrue(SurfPlayback.allowsUserSeek(PlayKind.ON_DEMAND))
        assertTrue(SurfPlayback.allowsUserSeek(PlayKind.LIVE))
        assertFalse(SurfPlayback.reportsPlaybackToBackend(PlayKind.RETRO))
        assertFalse(SurfPlayback.reportsPlaybackToBackend(PlayKind.ON_DEMAND, surfChannel = 3))
        assertTrue(SurfPlayback.reportsPlaybackToBackend(PlayKind.ON_DEMAND))
    }

    @Test
    fun directPlayStreamUrlCarriesContainerAndAudioIndex() {
        val url = JellyfinUrls.stream(
            StreamRequest(
                baseUrl = "http://host:8096",
                itemId = "movie1",
                mediaSourceId = "src9",
                startMs = 2_500,
                compatible = false,
                container = "mkv",
                audioStreamIndex = 2,
            ),
        )
        assertTrue(url.contains("Static=true"))
        assertTrue(url.contains("MediaSourceId=src9"))
        assertTrue(url.contains("Container=mkv"))
        assertTrue(url.contains("AudioStreamIndex=2"))
        assertTrue(url.contains("StartTimeTicks=25000000"))
    }

    @Test
    fun directPlayAudioOrdersDefaultAndCompatibleCodecsFirst() {
        val streams = kotlinx.serialization.json.Json.parseToJsonElement(
            """[
              {"Index":1,"Type":"Audio","Codec":"truehd","Channels":8},
              {"Index":0,"Type":"Audio","Codec":"aac","Channels":2,"IsDefault":true},
              {"Index":2,"Type":"Audio","Codec":"ac3","Channels":6}
            ]""",
        ) as kotlinx.serialization.json.JsonArray
        assertEquals(listOf(0, 2, 1), tv.netsky.core.playback.DirectPlayAudio.orderedIndices(streams))
        assertEquals(2, tv.netsky.core.playback.DirectPlayAudio.nextFallback(listOf(0, 2, 1), 0))
        assertNull(tv.netsky.core.playback.DirectPlayAudio.nextFallback(listOf(0), 0))
    }

    @Test
    fun playbackRecoverySkipsWhileViewerPaused() {
        assertFalse(
            PlaybackRecovery.shouldRecoverFromError(
                userWantsPlayback = false,
                errorCode = PlaybackRecovery.ERROR_DECODING_FAILED,
            ),
        )
        assertTrue(
            PlaybackRecovery.shouldRecoverFromError(
                userWantsPlayback = true,
                errorCode = PlaybackRecovery.ERROR_DECODING_FAILED,
            ),
        )
    }

    @Test
    fun playbackRecoveryRetriesCodecErrorsThenGivesUp() {
        assertTrue(PlaybackRecovery.isRecoverableCodecError(PlaybackRecovery.ERROR_DECODING_FAILED))
        assertFalse(PlaybackRecovery.isRecoverableCodecError(404))
        var state = PlaybackRecovery.State()
        val t0 = 1_000_000L
        val pos = 248_000L
        repeat(3) { attempt ->
            val (next, decision) = PlaybackRecovery.planRecovery(
                state,
                nowMs = t0 + attempt * 1_000,
                failurePositionMs = pos,
                videoDecoderName = "OMX.MTK.VIDEO.DECODER.AVC",
                hardwareDecoderFailed = true,
            )
            state = next
            assertTrue(decision is PlaybackRecovery.Decision.Retry)
            assertTrue(next.preferSoftwareVideoDecoder)
        }
        val (afterMax, finalDecision) = PlaybackRecovery.planRecovery(
            state,
            nowMs = t0 + 4_000,
            failurePositionMs = pos,
            videoDecoderName = "OMX.MTK.VIDEO.DECODER.AVC",
            hardwareDecoderFailed = true,
        )
        assertTrue(finalDecision is PlaybackRecovery.Decision.GiveUp)
        assertEquals(4, afterMax.attemptsInWindow)
    }

    @Test
    fun playbackRecoveryNudgesForwardWhenFailureRepeatsAtSamePosition() {
        var state = PlaybackRecovery.State()
        val pos = 100_000L
        val (_, first) = PlaybackRecovery.planRecovery(
            state,
            nowMs = 0L,
            failurePositionMs = pos,
            videoDecoderName = "OMX.MTK.VIDEO.DECODER.AVC",
            hardwareDecoderFailed = true,
        )
        val firstRetry = first as PlaybackRecovery.Decision.Retry
        assertEquals(pos, firstRetry.resumePositionMs)
        state = PlaybackRecovery.State(
            attemptsInWindow = 1,
            lastFailurePositionMs = pos,
            preferSoftwareVideoDecoder = true,
        )
        val (_, second) = PlaybackRecovery.planRecovery(
            state,
            nowMs = 500L,
            failurePositionMs = pos + 20,
            videoDecoderName = "c2.android.avc.decoder",
            hardwareDecoderFailed = false,
        )
        val secondRetry = second as PlaybackRecovery.Decision.Retry
        assertEquals(pos + 20 + PlaybackRecovery.NUDGE_MS, secondRetry.resumePositionMs)
    }

    @Test
    fun playbackRecoveryRecognisesSoftwareDecoders() {
        assertTrue(PlaybackRecovery.looksLikeSoftwareDecoder("c2.android.avc.decoder"))
        assertTrue(PlaybackRecovery.looksLikeSoftwareDecoder("OMX.google.h264.decoder"))
        assertFalse(PlaybackRecovery.looksLikeSoftwareDecoder("OMX.MTK.VIDEO.DECODER.AVC"))
    }

    @Test
    fun playbackErrorMessages_describeIoRangeFailures() {
        val outOfRange = PlaybackErrorMessages.message(
            PlaybackErrorMessages.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
            "ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE",
        )
        assertTrue(outOfRange.contains("ended unexpectedly", ignoreCase = true))
        val denied = PlaybackErrorMessages.message(
            PlaybackErrorMessages.ERROR_CODE_IO_BAD_HTTP_STATUS,
            "ERROR_CODE_IO_BAD_HTTP_STATUS",
            httpStatus = 416,
        )
        assertTrue(denied.contains("past the end", ignoreCase = true))
        assertFalse(denied.contains("Playback was denied", ignoreCase = true))
    }

    @Test
    fun playbackStartPosition_clampsNearEndResumeToStart() {
        val runtime = 3_600_000L
        assertEquals(0L, PlaybackStartPosition.clampForStart(runtime - 5_000L, runtime))
        assertEquals(500_000L, PlaybackStartPosition.clampForStart(500_000L, runtime))
        assertEquals(
            595_000L,
            PlaybackStartPosition.afterIoRangeFailure(
                lastKnownGoodMs = 600_000L,
                failurePositionMs = 600_000L,
                durationMs = runtime,
                rewindMs = 5_000L,
            ),
        )
    }

    @Test
    fun jellyfinStreamUrl_stripsStartTimeTicks() {
        val stripped = JellyfinUrls.withoutStartTimeTicks(
            "http://jelly/Videos/x/stream?Static=true&StartTimeTicks=900000000&MediaSourceId=abc",
        )
        assertTrue(stripped.contains("Static=true"))
        assertFalse(stripped.contains("StartTimeTicks"))
        assertTrue(stripped.contains("MediaSourceId=abc"))
    }

    @Test
    fun surfResetAcceptsThemedLineupOverLegacySavedChannels() {
        fun marathon(name: String) = RetroChannel(1, 101, name, "", RetroChannelKind.SERIES, TeletextColor.MAGENTA, emptyList())
        val legacy = listOf(
            marathon("FRIENDS"),
            marathon("INBETWEENERS"),
            marathon("ALPHA SHOW"),
            marathon("ALPHA TOO"),
        )
        assertTrue(SurfCatalogue.legacySavedLineup(legacy))
        val themed = listOf(
            RetroChannel(1, 101, "COMEDY", "", RetroChannelKind.GENRE, TeletextColor.YELLOW, listOf(movie("a"))),
            RetroChannel(2, 102, "FRIENDS", "", RetroChannelKind.SERIES, TeletextColor.MAGENTA, listOf(movie("b"))),
        )
        assertTrue(SurfCatalogue.acceptAfterReset(legacy, themed))
        assertTrue(SurfCatalogue.acceptAfterReset(emptyList(), themed))
        assertTrue(SurfCatalogue.acceptAfterReset(legacy, emptyList()).not())
    }

    @Test
    fun surfGuideCoversTwelveHoursThenShufflesAgain() {
        val items = listOf(
            movie("a", minutes = 50),
            movie("b", minutes = 80),
            movie("c", minutes = 40),
            movie("d", minutes = 70),
            movie("e", minutes = 55),
            movie("f", minutes = 65),
        )
        val now = 1_700_000_000_000L
        val block = SurfSchedule.blockStart(now)
        val guide = SurfSchedule.guide(items, 4, now)
        assertTrue(guide.isNotEmpty())
        assertEquals(block, guide.first().startEpochMs)
        assertTrue(guide.last().endEpochMs >= block + SurfSchedule.BLOCK_MS)
        guide.zipWithNext { left, right -> assertEquals(left.endEpochMs, right.startEpochMs) }
        val air = assertNotNull(SurfSchedule.onAir(guide, now))
        assertEquals(now - air.startEpochMs, air.offsetMs)
        val next = assertNotNull(SurfSchedule.following(items, 4, air.startEpochMs))
        val place = guide.indexOfFirst { it.startEpochMs == air.startEpochMs }
        if (place < guide.lastIndex) {
            assertEquals(air.endEpochMs, next.startEpochMs)
        } else {
            assertEquals(block + SurfSchedule.BLOCK_MS, next.startEpochMs)
        }
        assertEquals(
            SurfSchedule.lineup(items, block, 4).map { it.id },
            SurfSchedule.lineup(items, block + 5_000, 4).map { it.id },
        )
        val differed = (1..12).any { channel ->
            SurfSchedule.lineup(items, block, channel).map { it.id } !=
                SurfSchedule.lineup(items, block + SurfSchedule.BLOCK_MS, channel).map { it.id }
        }
        assertTrue(differed)
        assertTrue(SurfSchedule.guide(emptyList(), 1, now).isEmpty())
        assertNull(SurfSchedule.onAir(emptyList(), now))
        val origin = now
        assertEquals(origin, SurfSchedule.blockStart(now, origin))
        assertEquals(origin, SurfSchedule.guide(items, 4, now, origin).first().startEpochMs)
        val reshuffled = (1..8).any { channel ->
            SurfSchedule.lineup(items, origin, channel, origin).map { it.id } !=
                SurfSchedule.lineup(items, origin + 90_000, channel, origin + 90_000).map { it.id }
        }
        assertTrue(reshuffled)
    }

    @Test
    fun teletextBufferCommitsThreeDigits() {
        val buffer = TeletextBuffer()
        assertNull(buffer.push(1))
        assertNull(buffer.push(0))
        assertEquals("10", buffer.partial())
        assertEquals(101, buffer.push(1))
        assertEquals("", buffer.partial())
        assertNull(buffer.push(11))
        assertTrue(TeletextPages.isValid(100))
        assertFalse(TeletextPages.isValid(99))
    }

    @Test
    fun addressesAreNormalisedAndSecretsAreRejected() {
        assertEquals("http://192.168.1.20:8096", ServerAddress.normalizeBaseUrl("192.168.1.20", 8096))
        assertEquals("http://192.168.1.20:8096", ServerAddress.normalizeBaseUrl("http://192.168.1.20:8096/"))
        assertEquals("https://media.home", ServerAddress.normalizeBaseUrl("https://media.home", 8096))
        assertEquals("http://192.168.1.20/jellyfin", ServerAddress.normalizeBaseUrl("http://192.168.1.20/jellyfin/"))
        assertNull(ServerAddress.normalizeBaseUrl("http://user:secret@host"))
        assertNull(ServerAddress.normalizeBaseUrl("javascript:alert(1)"))
        assertNull(ServerAddress.normalizeBaseUrl("   "))
        assertNull(ServerAddress.normalizeBaseUrl("http://192.168.1.20", allowHttp = false))
        assertEquals("https://media.home", ServerAddress.normalizeBaseUrl("https://media.home", allowHttp = false))
    }

    @Test
    fun subnetScanStaysInsideOneSlash24() {
        assertEquals("192.168.1.255", Ipv4Subnets.broadcast("192.168.1.40", 24))
        assertEquals("10.0.255.255", Ipv4Subnets.broadcast("10.0.5.9", 16))
        val hosts = Ipv4Subnets.hosts("10.1.2.30", 16)
        assertEquals("10.1.2.1", hosts[0])
        assertEquals("10.1.2.2", hosts[1])
        assertFalse(hosts.contains("10.1.2.30"))
        assertFalse(hosts.any { it.startsWith("10.1.3.") })
        assertTrue(hosts.size < 255)
        assertTrue(Ipv4Subnets.hosts("10.1.2.30", 8, limit = 10).size <= 10)
        assertTrue(Ipv4Subnets.hosts("10.1.2.30", 32).isEmpty())
        assertNull(Ipv4Subnets.ipv4ToLong("10.1.2"))
        assertNull(Ipv4Subnets.ipv4ToLong("10.1.2.300"))
    }

    @Test
    fun logsLosePasswordsTokensAndBasicHeaders() {
        val raw = "GET http://h/stream?api_key=abc123&x=1 Authorization: MediaBrowser Token=\"zzz\" " +
            "{\"Pw\":\"hunter2\",\"AccessToken\":\"tok\"} Basic QWxhZGRpbjpvcGVu"
        val clean = LogRedactor.redact(raw)
        assertFalse(clean.contains("abc123"))
        assertFalse(clean.contains("hunter2"))
        assertFalse(clean.contains("tok"))
        assertFalse(clean.contains("QWxhZGRpbjpvcGVu"))
        assertTrue(clean.contains("api_key=***"))
        assertEquals("playing Neon Harbor", LogRedactor.redact("playing Neon Harbor"))
    }

    @Test
    fun basicAuthDoesNotRevealThePassword() {
        val header = BasicAuth.header("ada", "x")
        assertEquals("Basic YWRhOng=", header)
        assertFalse(header.contains(":x"))
    }

    @Test
    fun settingsAndVaultRoundTripWithoutLeakingSecrets() {
        val custom = NetSkySettings(hour12 = true, allowInsecureHttp = false)
        assertEquals(custom, SettingsCodec.decode(SettingsCodec.encode(custom)))
        assertEquals(NetSkySettings(), SettingsCodec.decode("{not json"))
        assertEquals(NetSkySettings(), SettingsCodec.decode(null))
        val vault = ServerVault(
            jellyfin = StoredJellyfin(
                baseUrl = "http://h",
                serverName = "H",
                serverId = "s",
                userId = "u",
                username = "ada",
                accessToken = "super-secret-token",
                remember = false,
            ),
            tvheadend = StoredTvHeadend("http://t", "T", "ada", "super-secret-pass", remember = true),
            deviceId = "device",
        )
        val stored = VaultCodec.decode(VaultCodec.encode(vault))
        assertNull(stored.jellyfin?.accessToken)
        assertEquals("super-secret-pass", stored.tvheadend?.password)
        val text = vault.toString() + stored.toString()
        assertFalse(text.contains("super-secret-token"))
        assertFalse(text.contains("super-secret-pass"))
        assertEquals(9981, NetSkySettings().discovery.copy(tvheadendPort = 0).safeTvhPort())
        assertEquals(8096, NetSkySettings().discovery.copy(jellyfinPort = 0).safeJellyfinPort())
        assertEquals(80, NetSkySettings().discovery.copy(jellyfinPort = 80).safeJellyfinPort())
        assertEquals(1, RetroSettings(maxItemsPerChannel = 0).toOptions().maxItemsPerChannel)
    }

    @Test
    fun clocksRatingsAndDecadesAreStable() {
        assertEquals("00:30", Clocks.format(1_800, hour12 = false, zoneOffsetSec = 0))
        assertEquals("1:00 AM", Clocks.format(0, hour12 = true, zoneOffsetSec = 3_600))
        assertEquals("12:30 PM", Clocks.format(45_000, hour12 = true, zoneOffsetSec = 0))
        assertEquals("1h 42m", Durations.format(102 * 60_000L))
        assertEquals("8.4", Ratings.format(8.36f))
        assertEquals("1990s", decadeLabel(1994))
        assertNull(decadeLabel(1800))
        assertEquals("", Durations.format(null))
    }

    @Test
    fun showcaseIsAFullPreviewAndEveryChannelIsOnAir() {
        val home = ShowcaseCatalog.home()
        assertTrue(home.preview)
        assertTrue(home.rows.any { it.title == "Continue Watching" })
        assertTrue(home.rows.any { it.title == "Films" })
        assertTrue(ShowcaseCatalog.search("neon").isNotEmpty())
        assertTrue(ShowcaseCatalog.episodesOf("showcase-series-harbor-co").size >= 2)
        val now = 1_700_000_000L
        val guide = ShowcaseCatalog.guide(now)
        assertTrue(guide.channels.isNotEmpty())
        guide.channels.forEach { lane ->
            assertNotNull(lane.nowAndNext(now).now, lane.channel.name)
            val sorted = lane.airings
            for (index in 1 until sorted.size) {
                assertTrue(sorted[index].startEpochSec >= sorted[index - 1].endEpochSec)
            }
        }
        val channels = ShowcaseCatalog.retro()
        assertTrue(channels.size >= 4)
        val slot = VirtualBroadcast.onAir(channels.first().items, now * 1000, NetSkyInfo.BROADCAST_ORIGIN_MS)
        assertNotNull(slot)
        val again = ShowcaseCatalog.guide(now)
        assertEquals(guide.channels.first().airings.first().title, again.channels.first().airings.first().title)
    }

    @Test
    fun christmasTvSpecialsUseSeasonZeroAirDatesAndKnownTitles() {
        val queen = episode("royle-queen", "The Royle Family", 0, 2).copy(title = "The Queen of Sheba")
        val foolsHands = episode("fools-toh", "Only Fools and Horses", 0, 3).copy(title = "Time on Our Hands")
        val gavinFinale = episode("gavin-end", "Gavin & Stacey", 0, 1).copy(title = "Going Home", premiere = "2019-12-25")
        val incidental = episode("office-party", "The Office", 2, 10).copy(title = "Christmas Party", premiere = "2002-12-26")
        val falseWinter = episode("harbor-winter", "Harbor & Co.", 1, 4).copy(
            title = "Winter Mooring",
            overview = "A mention of Christmas dinner in passing.",
            premiere = "2022-12-24",
        )
        assertTrue(Christmas.isTvSpecial(queen))
        assertTrue(Christmas.isTvSpecial(foolsHands))
        assertTrue(Christmas.isTvSpecial(gavinFinale))
        assertFalse(Christmas.isTvSpecial(falseWinter))
        assertTrue(Christmas.festiveAirDate("2020-12-24"))
        assertFalse(Christmas.festiveAirDate("2020-06-01"))
        val tv = Christmas.orderedTv(listOf(queen, foolsHands, gavinFinale, incidental, falseWinter))
        assertTrue(tv.any { it.id == "royle-queen" })
        assertTrue(tv.any { it.id == "fools-toh" })
        assertTrue(tv.any { it.id == "gavin-end" })
        assertTrue(tv.any { it.id == "office-party" })
        assertTrue(tv.none { it.id == "harbor-winter" })
    }

    @Test
    fun digestMatchesTheRfcVectorAndChristmasIsOnlyTheFestiveTitles() {
        val header = "Digest realm=\"testrealm@host.com\", nonce=\"dcd98b7102dd2f0e8b11d0f600bfb0c093\", qop=\"auth\""
        val authorization = HttpDigest.authorization(
            username = "Mufasa",
            password = "Circle Of Life",
            method = "GET",
            uri = "/dir/index.html",
            wwwAuthenticate = header,
            cnonce = "0a4f113b",
            nc = "00000001",
        )
        assertTrue(authorization!!.contains("response=\"6629fae49393a05397450978507c4ef1\""))
        assertNull(HttpDigest.authorization("a", "b", "GET", "/", "Basic realm=\"x\""))
        val sha = "Digest realm=\"tvheadend\", qop=auth, algorithm=SHA-256, nonce=\"abc\""
        val md5 = "Digest realm=\"tvheadend\", qop=\"auth\", nonce=\"abc\""
        assertEquals(md5, HttpDigest.md5Challenge(listOf(sha, md5)))
        assertTrue(HttpDigest.authorization("damo", "damo", "GET", "/api/serverinfo", md5)!!.startsWith("Digest "))

        assertFalse(HouseCalendar.surfStations(11, 5).contains("Christmas"))
        assertTrue(HouseCalendar.surfStations(11, 17).contains("Christmas"))
        assertTrue(HouseCalendar.surfStations(11, 28).contains("Christmas"))
        assertTrue(HouseCalendar.surfStations(12, 24).contains("Christmas"))
        assertTrue(HouseCalendar.surfStations(1, 6).contains("Christmas"))
        assertFalse(HouseCalendar.surfStations(1, 7).contains("Christmas"))
        assertEquals(
            HouseCalendar.showChristmas(11, 28),
            HouseCalendar.surfStations(11, 28).contains("Christmas"),
        )
        assertTrue(Christmas.inSeason(12, 25))
        assertTrue(Christmas.inSeason(11, 6))
        assertTrue(Christmas.inSeason(1, 6))
        assertFalse(Christmas.inSeason(11, 5))
        assertFalse(Christmas.inSeason(1, 7))
        assertTrue(HouseCalendar.showHalloween(10, 15))
        assertTrue(HouseCalendar.showBonfire(11, 5))
        assertFalse(HouseCalendar.showHalloween(10, 14))
        assertEquals(HouseLook.HALLOWEEN, HouseCalendar.look(10, 31))
        assertEquals(HouseLook.BONFIRE, HouseCalendar.look(11, 5))
        assertEquals(HouseLook.CHRISTMAS, HouseCalendar.look(12, 1))
        assertEquals(HouseLook.ORDINARY, HouseCalendar.look(6, 1))
        val festiveFilm = movie("elf", title = "Elf", genres = listOf("Holiday"))
        val festiveEpisode = episode("party", "The Office", 2, 10).copy(title = "Christmas Party")
        val ordinary = movie("harbor", title = "Neon Harbor", genres = listOf("Drama"))
        val halloween = movie("spook", title = "Pumpkin Night", genres = listOf("Holiday", "Halloween"))
        assertTrue(Christmas.matches(festiveFilm))
        assertTrue(Christmas.matches(festiveEpisode))
        assertFalse(Christmas.matches(ordinary))
        assertFalse(Christmas.matches(halloween))
        val row = Christmas.row(listOf(festiveFilm, festiveEpisode, ordinary, halloween))
        assertEquals(listOf("party", "elf"), row?.items?.map { it.id })
        val split = Christmas.rows(listOf(festiveFilm, festiveEpisode, ordinary, halloween))
        assertEquals(listOf("christmas-tv", "christmas-movies"), split.map { it.id })
        assertEquals(listOf("party"), split.first().items.map { it.id })
        assertEquals(listOf("elf"), split.last().items.map { it.id })
        val watched = festiveFilm.copy(lastPlayedYear = 2026)
        assertNull(Christmas.rows(listOf(watched), year = 2026).firstOrNull { it.id == "christmas-movies" })
        assertTrue(Christmas.matches(watched))
        assertTrue(Halloween.matches(halloween))
        assertFalse(Halloween.matches(festiveFilm))
        assertTrue(Bonfire.matches(movie("guy", title = "Guy Fawkes Night")))
        assertFalse(Bonfire.matches(ordinary))
        val genres = GenreShelves.rows(listOf(ordinary, ordinary.copy(id = "harbor-2"), festiveFilm))
        assertTrue(genres.any { it.title == "Drama" })
        assertTrue(genres.none { it.title == "Holiday" })
        val homeAlone = movie("home", title = "Home Alone", year = 1990, genres = listOf("Comedy"))
        val royle = episode("r-xmas", "The Royle Family", 0, 1).copy(title = "Christmas with the Royles")
        val fools = episode("f-jolly", "Only Fools and Horses", 0, 1).copy(title = "The Jolly Boys' Outing")
        val plain = episode("plain", "The Royle Family", 1, 2).copy(title = "The New Sofa")
        assertTrue(Christmas.isMovieCandidate(homeAlone))
        assertTrue(Christmas.isTvSpecial(royle))
        assertTrue(Christmas.isTvSpecial(fools))
        assertFalse(Christmas.isTvSpecial(plain))
        val movies = Christmas.orderedMovies(listOf(festiveFilm, homeAlone, ordinary))
        assertTrue(movies.any { it.id == "home" })
        val tv = Christmas.orderedTv(listOf(royle, fools, plain, festiveEpisode))
        assertTrue(tv.any { it.id == "r-xmas" })
        assertTrue(tv.none { it.id == "plain" })
        assertTrue(WatchedThisYear.finished(90_000, 100_000))
        assertFalse(WatchedThisYear.finished(10_000, 100_000))
        val first = Whoosh.burst(null, 1, 1_000)
        assertEquals(10_000L, first.skipMs)
        assertEquals("▶  whoosh  10s", Whoosh.label(first))
        val second = Whoosh.burst(first, 1, 1_400)
        assertEquals(20_000L, second.skipMs)
        assertEquals(2, Whoosh.stride(second))
        val cooled = Whoosh.burst(second, 1, 3_000)
        assertEquals(1, cooled.steps)
        val back = Whoosh.burst(second, -1, 1_500)
        assertEquals(-10_000L, back.skipMs)
        assertEquals(4, Whoosh.neighbor(0, 5, -1))
        assertEquals(2, Whoosh.neighbor(1, 5, 1))

        val choice = JellyfinPlayback.choose(
            raw = """{"PlaySessionId":"play-1","MediaSources":[{"Id":"src","SupportsDirectPlay":true,"DirectStreamUrl":"/Videos/item/stream?Static=true","TranscodingUrl":"/Videos/item/master.m3u8","MediaStreams":[{"Index":2,"Type":"Subtitle","Codec":"subrip","Language":"eng","DisplayTitle":"English","IsTextSubtitleStream":true,"DeliveryUrl":"/Videos/item/src/Subtitles/2/Stream.vtt"}]}]}""",
            baseUrl = "http://jelly",
            itemId = "item",
            preferDirect = true,
            startMs = 15_000,
        )
        val chosen = assertNotNull(choice)
        assertEquals("http://jelly/Videos/item/stream?Static=true", chosen.url)
        assertTrue(chosen.direct)
        assertEquals(15_000L, chosen.startMs)
        assertEquals("English", chosen.subtitles.single().label)
        assertEquals("play-1", chosen.playSessionId)
        val sharp = JellyfinPlayback.choose(
            raw = """{"PlaySessionId":"play-2","MediaSources":[{"Id":"src","SupportsDirectPlay":false,"DirectStreamUrl":"/Videos/item/stream?Static=true","TranscodingUrl":"/Videos/item/master.m3u8","Chapters":[{"Name":"Opening","StartPositionTicks":0}]}]}""",
            baseUrl = "http://jelly",
            itemId = "item",
            preferDirect = true,
            startMs = 0,
        )
        assertEquals("http://jelly/Videos/item/stream?Static=true", assertNotNull(sharp).url)
        assertEquals("Opening", sharp.chapters.single().name)
        assertEquals("secret", SignInText.clean(" secret\n"))
        assertEquals("secret", SignInText.clean("secret\u200B"))
        assertEquals("damo", SignInText.clean("damo\n\u0000"))
        val playlist = TvHeadendParsing.parsePlaylist(
            """
            #EXTM3U
            #EXTINF:-1 tvg-chno="1" tvg-logo="http://logo",BBC One
            http://tv.local:9981/stream/channel/bbc
            """.trimIndent(),
        )
        assertEquals("bbc", playlist.single().id)
        assertEquals("BBC One", playlist.single().name)
        val listed = TvHeadendParsing.parseChannels("""{"entries":[{"key":"abc","val":"ITV"}]}""")
        assertEquals("abc", listed.single().id)
        assertEquals("ITV", listed.single().name)
        val page = TvHeadendParsing.parseGrid(
            """{"totalCount":80,"entries":[{"uuid":"a","name":"One","number":1,"enabled":true}]}""",
        )
        assertEquals(80, page.total)
        assertEquals("One", TvHeadendParsing.channelsFrom(page.entries).single().name)
    }

    @Test
    fun plexSignInSectionsAndEpisodeMap() {
        val login = PlexParsing.parseSignIn(
            """{"user":{"id":42,"username":"ada","authToken":"tok"}}""",
        )
        assertEquals("42", login?.userId)
        assertEquals("ada", login?.username)
        assertEquals("tok", login?.token)
        val servers = PlexParsing.parseResources(
            """[{"name":"Player","product":"Plex for Android","provides":"client","connections":[{"uri":"http://nope"}]},{"name":"Lounge","product":"Plex Media Server","provides":"server","clientIdentifier":"m1","connections":[{"uri":"https://relay.example","local":false},{"uri":"http://192.168.0.20:32400","local":true}]}]""",
        )
        assertEquals("http://192.168.0.20:32400", servers.single().uri)
        val libraries = PlexParsing.sections(
            """{"MediaContainer":{"Directory":[{"key":"1","title":"Films","type":"movie"},{"key":"2","title":"Photos","type":"photo"}]}}""",
        )
        assertEquals(CollectionKind.MOVIES, libraries.single().kind)
        val episode = PlexParsing.metadata(
            """{"MediaContainer":{"Metadata":[{"ratingKey":"9","type":"episode","title":"The Bell","index":4,"parentIndex":2,"grandparentTitle":"Friends","grandparentRatingKey":"3","grandparentThumb":"/library/metadata/3/thumb/1","thumb":"/library/metadata/9/thumb/1","duration":1440000,"viewOffset":60000,"Media":[{"Part":[{"key":"/library/parts/9/file.mkv"}]}]}]}}""",
        ).single()
        assertEquals(MediaType.EPISODE, episode.type)
        assertEquals(2, episode.seasonNumber)
        assertEquals(4, episode.episodeNumber)
        assertEquals("Friends", episode.seriesName)
        assertEquals(60_000L, episode.resumePositionMs)
        assertEquals("/library/parts/9/file.mkv", episode.mediaSourceId)
        assertEquals(
            "http://plex:32400/library/parts/9/file.mkv?X-Plex-Token=tok",
            PlexUrls.stream("http://plex:32400", episode.mediaSourceId!!, "tok"),
        )
        assertTrue(PlexHeaders.signInBody("ada", "secret words").contains("user[login]=ada"))
    }

    @Test
    fun endSeasonWarningPenultimate() {
        val episodes = listOf(
            episode("e1", "Show", 1, 1),
            episode("e2", "Show", 1, 2),
            episode("e3", "Show", 1, 3),
        )
        val level = EndSeasonWarning.level(episodes[1], emptyList(), episodes, "Continuing", 0L)
        assertEquals(EndSeasonWarning.Level.PENULTIMATE, level)
    }

    @Test
    fun endSeasonWarningLastEpisodeOfSeasonNotFinalSeason() {
        val episodes = listOf(
            episode("s1e1", "Show", 1, 1),
            episode("s1e2", "Show", 1, 2),
            episode("s2e1", "Show", 2, 1),
            episode("s2e2", "Show", 2, 2),
        )
        val level = EndSeasonWarning.level(episodes[1], emptyList(), episodes, "Continuing", 5_000L)
        assertEquals(EndSeasonWarning.Level.SEASON_FINALE, level)
    }

    @Test
    fun endSeasonWarningSeriesFinaleWhenEnded() {
        val episodes = listOf(
            episode("s1e1", "Show", 1, 1),
            episode("s2e1", "Show", 2, 1),
            episode("s2e2", "Show", 2, 2),
        )
        val level = EndSeasonWarning.level(episodes.last(), emptyList(), episodes, "Ended", 0L)
        assertEquals(EndSeasonWarning.Level.SERIES_FINALE, level)
    }

    @Test
    fun endSeasonWarningContinuingShowNeverSeriesFinale() {
        val episodes = listOf(
            episode("s1e1", "Show", 1, 1),
            episode("s2e1", "Show", 2, 1),
        )
        val last = EndSeasonWarning.level(episodes.last(), emptyList(), episodes, "Continuing", 0L)
        assertEquals(EndSeasonWarning.Level.SEASON_FINALE, last)
    }

    @Test
    fun endSeasonWarningSingleEpisodeSeason() {
        val episodes = listOf(episode("only", "Mini", 1, 1))
        val level = EndSeasonWarning.level(episodes[0], emptyList(), episodes, "Ended", 0L)
        assertNotEquals(EndSeasonWarning.Level.PENULTIMATE, level)
        assertEquals(EndSeasonWarning.Level.SERIES_FINALE, level)
    }

    @Test
    fun endSeasonWarningIgnoresSpecials() {
        val episodes = listOf(
            episode("sp", "Show", 0, 1),
            episode("s1e1", "Show", 1, 1),
            episode("s1e2", "Show", 1, 2),
        )
        assertNull(EndSeasonWarning.level(episodes[0], emptyList(), episodes, "Ended", 0L))
        assertEquals(
            EndSeasonWarning.Level.SEASON_FINALE,
            EndSeasonWarning.level(episodes[2], emptyList(), episodes, "Continuing", 0L),
        )
    }

    @Test
    fun endSeasonWarningSkippedAfterStartWindow() {
        val episodes = listOf(episode("e1", "Show", 1, 1), episode("e2", "Show", 1, 2))
        assertNull(EndSeasonWarning.level(episodes.last(), emptyList(), episodes, "Ended", 15_000L))
    }

    @Test
    fun endSeasonWarningMovieAndNonEpisode() {
        assertNull(EndSeasonWarning.level(movie("m1"), emptyList(), emptyList(), "Ended", 0L))
    }

    @Test
    fun jellyfinItemPagesWalksEveryPageUntilTotalRecordCount() {
        val total = 1_250
        val pageSize = 200
        var calls = 0
        val items = JellyfinItemPages.collect(pageSize = pageSize) { start, limit ->
            calls++
            val batch = minOf(limit, total - start)
            if (batch <= 0) return@collect ParsedItems(emptyList(), total)
            val pageItems = (start until start + batch).map { index ->
                movie("m$index", title = "Title $index")
            }
            ParsedItems(pageItems, total)
        }
        assertEquals(total, items.size)
        assertEquals(7, calls)
        assertEquals("m0", items.first().id)
        assertEquals("m1249", items.last().id)
    }

    @Test
    fun plexPagesWalksUntilTotalSize() {
        val total = 1_250
        val pageSize = 500
        val items = PlexPages.collect(pageSize = pageSize) { start, size ->
            val batch = minOf(size, total - start)
            if (batch <= 0) return@collect null
            val pageItems = (start until start + batch).map { index ->
                movie("p$index", title = "Clip $index")
            }
            PlexPages.Page(pageItems, total, start)
        }
        assertEquals(total, items.size)
        assertEquals("p1249", items.last().id)
    }

    @Test
    fun catalogRefreshRespectsStalenessWindow() {
        val now = 1_000_000L
        assertTrue(tv.netsky.core.catalog.CatalogRefresh.shouldRefresh(null, now))
        assertTrue(tv.netsky.core.catalog.CatalogRefresh.shouldRefresh(0L, now))
        assertFalse(tv.netsky.core.catalog.CatalogRefresh.shouldRefresh(now - 30_000L, now))
        assertTrue(tv.netsky.core.catalog.CatalogRefresh.shouldRefresh(now - 130_000L, now))
        assertTrue(tv.netsky.core.catalog.CatalogRefresh.shouldRefresh(now - 130_000L, now, force = false))
        assertTrue(tv.netsky.core.catalog.CatalogRefresh.shouldRefresh(now - 1L, now, force = true))
    }

    @Test
    fun libraryFingerprintChangeDetection() {
        val cached = tv.netsky.core.catalog.CatalogRefresh.LibraryFingerprint(100, "2025-01-01T00:00:00Z")
        val same = cached.copy()
        val more = cached.copy(totalCount = 101)
        val newer = cached.copy(latestCreated = "2025-02-01T00:00:00Z")
        assertFalse(tv.netsky.core.catalog.CatalogRefresh.libraryChanged(cached, same))
        assertTrue(tv.netsky.core.catalog.CatalogRefresh.libraryChanged(cached, more))
        assertTrue(tv.netsky.core.catalog.CatalogRefresh.libraryChanged(cached, newer))
        assertTrue(tv.netsky.core.catalog.CatalogRefresh.libraryChanged(null, same))
    }

    @Test
    fun jellyfinParsesLibraryFingerprintFromItemsPayload() {
        val raw = """
            {
              "TotalRecordCount": 812,
              "Items": [
                { "Id": "a1", "DateCreated": "2025-11-02T14:22:10Z" }
              ]
            }
        """.trimIndent()
        val fp = JellyfinParsing.parseLibraryFingerprint(raw)
        assertEquals(812, fp.totalCount)
        assertEquals("2025-11-02T14:22:10Z", fp.latestCreated)
    }

    @Test
    fun browseCacheFlagsOldFourHundredTitleShelf() {
        val stub = buildList {
            ('A'..'S').forEach { letter -> add(movie("$letter-1", title = "$letter Title")) }
            while (size < BrowseCache.LEGACY_JELLYFIN_SHELF_CAP) {
                add(movie("pad-$size", title = "T Pad $size"))
            }
        }
        assertEquals(BrowseCache.LEGACY_JELLYFIN_SHELF_CAP, stub.size)
        assertTrue(BrowseCache.truncatedSnapshot(stub))
        val full = stub + movie("z-1", title = "Zulu")
        assertFalse(BrowseCache.truncatedSnapshot(full))
    }

    private fun movie(
        id: String,
        title: String = id,
        year: Int? = 2020,
        minutes: Int = 100,
        genres: List<String> = emptyList(),
        resume: Long? = null,
    ) = MediaItem(
        id = id,
        title = title,
        type = MediaType.MOVIE,
        year = year,
        runtimeMs = minutes * 60_000L,
        genres = genres,
        resumePositionMs = resume,
    )

    @Test
    fun heroSlidesInterleavesAndDedupes() {
        val resume = listOf(movie("r1", resume = 60_000), movie("r2", resume = 90_000))
        val because = listOf(movie("s1") to movie("seed1"), movie("s2") to movie("seed2"), movie("r1") to movie("seed3"))
        val latest = listOf(movie("n1"), movie("n2"), movie("n3"))
        val slides = tv.netsky.core.catalog.HeroSlides.build(resume, because, latest, minSlides = 5, maxSlides = 10)
        assertTrue(slides.size in 5..10)
        assertEquals(1, slides.count { it.item.id == "r1" })
        assertTrue(slides.any { it.kind == tv.netsky.core.catalog.HeroSlideKind.CONTINUE })
        assertTrue(slides.any { it.kind == tv.netsky.core.catalog.HeroSlideKind.BECAUSE_YOU_WATCHED })
    }

    @Test
    fun jellyfinSimilarAndPersonUrlsAreStable() {
        val base = "https://jelly.example"
        val user = "u1"
        val item = "item-9"
        val similar = tv.netsky.core.jellyfin.JellyfinUrls.similar(base, user, item, 8)
        assertTrue(similar.contains("/Items/item-9/Similar"))
        assertTrue(similar.contains("UserId=u1"))
        val byPerson = tv.netsky.core.jellyfin.JellyfinUrls.byPerson(base, user, "person-1", "Movie", 50, 0)
        assertTrue(byPerson.contains("PersonIds=person-1"))
        assertTrue(byPerson.contains("IncludeItemTypes=Movie"))
    }

    @Test
    fun homeBackFromSurfGoesHomeNotExit() {
        val action = tv.netsky.core.navigation.HomeBack.decide(
            canPopStack = false,
            onHomeSection = false,
            atSectionRoot = true,
        )
        assertEquals(tv.netsky.core.navigation.HomeBackAction.GO_HOME, action)
    }

    @Test
    fun homeBackChainFromHomeFocusesTopMenuThenExit() {
        val focusMenu = tv.netsky.core.navigation.HomeBack.decide(
            canPopStack = false,
            onHomeSection = true,
            atSectionRoot = true,
            leanback = true,
            topMenuFocused = false,
        )
        assertEquals(tv.netsky.core.navigation.HomeBackAction.FOCUS_TOP_MENU, focusMenu)
        val exit = tv.netsky.core.navigation.HomeBack.decide(
            canPopStack = false,
            onHomeSection = true,
            atSectionRoot = true,
            leanback = true,
            topMenuFocused = true,
        )
        assertEquals(tv.netsky.core.navigation.HomeBackAction.CONFIRM_EXIT, exit)
    }

    @Test
    fun genreShelfPrefersUnwatched() {
        val watched = movie("w", genres = listOf("Action")).copy(played = true, communityRating = 5f)
        val fresh = movie("f", genres = listOf("Action")).copy(played = false, communityRating = 4f)
        val picked = tv.netsky.core.catalog.GenreShelf.pick("Action", listOf(watched, fresh), limit = 1)
        assertEquals("f", picked.first().id)
    }

    private fun episode(id: String, show: String, season: Int, episode: Int) = MediaItem(
        id = id,
        title = "Episode $episode",
        type = MediaType.EPISODE,
        runtimeMs = 40 * 60_000L,
        seriesName = show,
        seasonNumber = season,
        episodeNumber = episode,
        genres = listOf("Drama"),
    )
}
