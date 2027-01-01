package tv.netsky.core.thirdparty

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThirdPartyParserTest {
    private fun resource(name: String): String =
        javaClass.classLoader!!.getResource("thirdparty/$name")!!.readText()

    @Test fun bbcIblHighlights() {
        val shows = BbcIblParser.parseHighlights(resource("bbc_highlights.json"))
        assertEquals(2, shows.size)
        assertEquals("m000vhs9", shows.first().id)
        assertEquals(ThirdPartyProvider.BBC, shows.first().provider)
        assertTrue(shows.first().webUrl.contains("m000vhs9"))
        assertTrue(shows.first().imageUrl!!.contains("480x270"))
    }

    @Test fun bbcIblRecipeImages() {
        val shows = BbcIblParser.parseHighlights(resource("bbc_highlights_recipe.json"))
        assertEquals(1, shows.size)
        assertTrue(shows.first().imageUrl!!.contains("480x270"))
        assertTrue(!shows.first().imageUrl!!.contains("{recipe}"))
    }

    @Test fun channel4Category() {
        val shows = Channel4Parser.parseCategory(resource("c4_comedy.json"))
        assertTrue(shows.isNotEmpty())
        assertEquals(ThirdPartyProvider.CHANNEL4, shows.first().provider)
        assertTrue(shows.first().webUrl.contains("channel4.com"))
    }

    @Test fun my5Search() {
        val shows = My5CoronaParser.parseSearch(resource("my5_search.json"))
        assertTrue(shows.isNotEmpty())
        assertEquals(ThirdPartyProvider.MY5, shows.first().provider)
        assertTrue(shows.first().webUrl.contains("my5.tv"))
    }

    @Test fun itvSearchFlatFixture() {
        val shows = ItvxParser.parseSearch(resource("itv_search.json"))
        assertEquals(2, shows.size)
        assertEquals("Coronation Street", shows.first().title)
        assertTrue(shows.first().webUrl.startsWith("https://www.itv.com"))
    }

    @Test fun itvSearchNestedFixture() {
        val shows = ItvxParser.parseSearch(resource("itv_search_nested.json"))
        assertEquals(2, shows.size)
        assertEquals("Coronation Street", shows.first().title)
        assertEquals("2a3694a0003", shows.first().id)
    }

    @Test fun itvHubProgrammesFixture() {
        val shows = ItvxParser.parseHubProgrammes(resource("itv_hub_programmes.json"))
        assertEquals(1, shows.size)
        assertEquals("Emmerdale", shows.first().title)
        assertTrue(shows.first().webUrl.contains("emmerdale"))
    }
}