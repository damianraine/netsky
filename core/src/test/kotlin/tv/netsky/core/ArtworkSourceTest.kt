package tv.netsky.core

import tv.netsky.core.artwork.LogoNames
import tv.netsky.core.artwork.Pictures
import tv.netsky.core.guide.GuideSources
import tv.netsky.core.guide.Xmltv
import tv.netsky.core.guide.XmltvTime
import tv.netsky.core.model.Airing
import tv.netsky.core.model.LiveChannel
import tv.netsky.core.model.MediaItem
import tv.netsky.core.model.MediaType
import tv.netsky.core.tvheadend.TvHeadendParsing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArtworkSourceTest {
    @Test
    fun postersAreJellyfinUrlsAndNowhereElse() {
        val episode = MediaItem(
            id = "ep-1",
            title = "The Bell",
            type = MediaType.EPISODE,
            seriesId = "series-1",
            thumbTag = "thumb",
            primaryTag = "primary",
            backdropTag = "back",
            logoTag = "logo",
        )
        val posters = Pictures.posters("http://jellyfin.local:8096", episode)
        assertTrue(posters.all { it.startsWith("http://jellyfin.local:8096/Items/") })
        assertTrue(posters[0].contains("/Items/ep-1/Images/Thumb"))
        assertTrue(posters[1].contains("/Images/Primary"))
        assertTrue(posters.any { it.contains("/Items/series-1/Images/Primary") })
        assertTrue(posters.none { it.contains("tmdb") || it.contains("fanart") || it.contains("picsum") })
        val backdrops = Pictures.backdrops("http://jellyfin.local:8096/", episode)
        assertTrue(backdrops.first().contains("/Images/Backdrop"))
        assertTrue(backdrops.any { it.contains("/Items/series-1/Images/Backdrop") })
        val logos = Pictures.clearLogos("http://jellyfin.local:8096", episode)
        assertTrue(logos.first().contains("/Images/Logo") && logos.first().contains("tag=logo"))
        assertTrue(Pictures.posters("", episode).isEmpty())
        val show = Pictures.showPoster(
            "http://jellyfin.local:8096",
            episode.copy(seriesPrimaryTag = "series-tag"),
        )
        assertTrue(show.first().contains("/Items/series-1/Images/Primary"))
        assertTrue(show.first().contains("tag=series-tag"))
        assertTrue(show.none { it.contains("/Items/ep-1/") })
    }

    @Test
    fun channelIconsPreferTvHeadendThenAFreePack() {
        val channel = LiveChannel("c1", "1", 1.0, "Sony Channel +1", logoPath = "imagecache/9")
        val fromServer = Pictures.channelIcons("http://tv.local:9981", channel, freeLogoBase = null)
        assertEquals(listOf("http://tv.local:9981/imagecache/9"), fromServer)
        val withPack = Pictures.channelIcons("http://tv.local:9981", channel, "http://nas.local/picons")
        assertEquals("http://tv.local:9981/imagecache/9", withPack.first())
        assertTrue(withPack.any { it == "http://nas.local/picons/sony%20channel%20%2B1.png" })
        assertTrue(withPack.any { it == "http://nas.local/picons/sonychannel1.png" })
        val bare = channel.copy(logoPath = null)
        assertTrue(Pictures.channelIcons("http://tv.local:9981", bare, "").isEmpty())
        assertEquals(
            listOf(
                "http://nas.local/picons/harbor%20one.png",
                "http://nas.local/picons/harborone.png",
            ),
            Pictures.channelIcons("http://tv.local:9981", LiveChannel("c", "2", 2.0, "Harbor One"), "http://nas.local/picons/"),
        )
    }

    @Test
    fun logoNamesFollowThePiconRules() {
        assertEquals("sony channel +1", LogoNames.utf8Snp("Sony Channel +1"))
        assertEquals("bt sportespn", LogoNames.utf8Snp("BT Sport//ESPN"))
        assertEquals("a.tv hd", LogoNames.utf8Snp("a.tv HD ."))
        assertEquals("sonychannel1", LogoNames.snp("Sony Channel +1"))
        assertEquals("", LogoNames.snp("+++"))
    }

    @Test
    fun tvHeadendSuppliesProgrammeStillsAndIgnoresDiskPaths() {
        val raw = """
            {"entries":[
              {"uuid":"c1","name":"Harbor One","number":1,"icon":"file:///usr/share/logo.png","icon_public_url":""},
              {"uuid":"c2","name":"City","number":2,"icon":"/var/logo.png"},
              {"uuid":"c3","name":"Cache","number":3,"icon":"imagecache/3"}
            ]}
        """.trimIndent()
        val channels = TvHeadendParsing.parseChannels(raw)
        assertEquals(listOf(null, null, "imagecache/3"), channels.map { it.logoPath })
        val events = TvHeadendParsing.parseEvents(
            """
            {"entries":[
              {"eventId":1,"channelUuid":"c1","channelName":"Harbor One","start":10,"stop":20,"title":"Open Water","image":"http://images.local/open.jpg"},
              {"eventId":2,"channelUuid":"c1","start":20,"stop":30,"title":"Desk","thumbnail":"/tmp/secret.jpg"}
            ]}
            """.trimIndent(),
        )
        assertEquals("http://images.local/open.jpg", events[0].imagePath)
        assertEquals("Harbor One", events[0].channelName)
        assertNull(events[1].imagePath)
        assertEquals(
            "http://images.local/open.jpg",
            Pictures.programmeStill("http://tv.local:9981", events[0]),
        )
    }

    @Test
    fun xmltvIsTheFreeGuideAndOnlyFillsGaps() {
        val guide = Xmltv.parse(
            """
            <?xml version="1.0"?>
            <tv>
              <channel id="h1"><display-name>Harbor One</display-name><icon src="https://logos.example/harbor.png"/></channel>
              <channel id="w1"><display-name>Wire</display-name><icon src="https://logos.example/wire.png"/></channel>
              <programme start="20200101000000 +0000" stop="20200101010000 +0000" channel="h1">
                <title>Open Water</title>
                <sub-title>Evening</sub-title>
                <desc>A ferry.</desc>
                <category>Drama</category>
                <icon src="https://stills.example/open.jpg"/>
              </programme>
              <programme start="20200101000000 +0000" stop="20200101003000 +0000" channel="w1">
                <title>The Hour</title>
              </programme>
            </tv>
            """.trimIndent(),
        )
        assertEquals("https://logos.example/harbor.png", guide.channels[0].logoPath)
        assertEquals(1_577_836_800L, guide.airings[0].startEpochSec)
        assertEquals("https://stills.example/open.jpg", guide.airings[0].imagePath)
        assertEquals(0L, XmltvTime.civilToEpoch(1970, 1, 1, 0, 0, 0))
        assertEquals(1_577_836_800L, XmltvTime.parse("20200101000000 +0000"))
        assertEquals(1_577_833_200L, XmltvTime.parse("20200101000000 +0100"))

        val tvh = listOf(
            LiveChannel("uuid-h", "1", 1.0, "Harbor One", logoPath = "imagecache/1"),
            LiveChannel("uuid-w", "2", 2.0, "Wire", logoPath = null),
        )
        val mergedChannels = GuideSources.mergeChannels(tvh, guide.channels)
        assertEquals("imagecache/1", mergedChannels[0].logoPath)
        assertEquals("https://logos.example/wire.png", mergedChannels[1].logoPath)

        val tvhAirings = listOf(
            Airing("own", "uuid-h", "From the server", startEpochSec = 10, endEpochSec = 20, channelName = "Harbor One"),
        )
        val merged = GuideSources.mergeAirings(tvh, tvhAirings, guide.airings)
        assertEquals(listOf("From the server", "The Hour"), merged.map { it.title })
        assertEquals("uuid-w", merged[1].channelId)
        assertTrue(Xmltv.parse("<not").channels.isEmpty())
    }
}
