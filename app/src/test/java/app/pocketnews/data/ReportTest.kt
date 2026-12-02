package app.pocketnews.data

import app.pocketnews.algo.Digest
import app.pocketnews.algo.Fixtures
import app.pocketnews.algo.GlobalSignal
import app.pocketnews.net.FeedParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketsTest {
    private val smi = Markets.parse(Fixtures.read("yahoo_smi.json"), Instrument("^SSMI", "SMI", true))!!

    @Test fun parsesChangeAgainstPreviousClose() {
        assertEquals(15157.22, smi.price, 0.01)
        assertEquals((15157.22 - 14976.17) / 14976.17 * 100, smi.changePct, 0.01)   // not vs. 5 days ago
        assertEquals(5, smi.closes.size)
        assertEquals("CHF", smi.currency)
        assertTrue(Markets.parse(Fixtures.read("yahoo_btc.json"), Instrument("BTC-USD", "Bitcoin")) != null)
        assertEquals(null, Markets.parse("{}", Instrument("X", "X")))
    }

    @Test fun summaryInPlainGerman() {
        val q = listOf(
            smi.copy(changePct = 1.2), smi.copy(symbol = "^GDAXI", name = "DAX", changePct = 0.8),
            smi.copy(symbol = "EURCHF=X", name = "EUR/CHF", price = 0.9202, changePct = 0.9),
            smi.copy(symbol = "BTC-USD", name = "Bitcoin", changePct = -4.2),
        )
        val s = Markets.summary(q)
        assertTrue(s, s.startsWith("Freundliche Börsen: SMI +1,2 %, DAX +0,8 %."))
        assertTrue(s, "Der Franken schwächt sich zum Euro ab (EUR/CHF 0,9202)" in s)
        assertTrue(s, "Bitcoin fällt 4,2 %" in s)
        assertEquals("", Markets.summary(emptyList()))
    }

    @Test fun watchlistParsing() {
        assertEquals(listOf("NESN.SW", "UBSG.SW", "AAPL"), Markets.watchlist("nesn.sw, UBSG.SW;aapl  nesn.sw <script>").map { it.symbol })
        assertTrue(Markets.url("^SSMI").endsWith("%5ESSMI?range=5d&interval=1d"))
    }
}

class RankingTest {
    private val now = Fixtures.NOW
    private val stories by lazy { Digest(now = now).build(Fixtures.articles) }
    private val english by lazy { FeedParser.parse(Fixtures.read("bbc.xml"), "bbc", Feed("x")) }

    @Test fun englishMediaMarkWorldwideStories() {
        val s = GlobalSignal.apply(stories, english)
        val ww = s.filter { it.worldwide.isNotEmpty() }
        assertTrue("worldwide: ${ww.map { it.shortTitle }}", ww.size in 1..20)
        assertTrue("ww: ${ww.map { it.shortTitle }}", ww.any { st -> st.articles.any { "Rubio" in it.title || "Buffett" in it.title || "Kim" in it.title } })
        // Swiss local news is not matched by BBC world news
        assertTrue(s.first { "Clooney" in it.shortTitle }.worldwide.isEmpty())
        assertTrue(s.first { st -> st.articles.any { "Staatsverweigerer" in it.title } }.worldwide.isEmpty())
    }

    @Test fun swissAndWorldRankingsDiffer() {
        val ch = stories.filter { it.region == Region.HOME }.sortedByDescending { it.swissScore }
        val world = stories.filter { it.region == Region.WORLD }.sortedByDescending { it.globalScore }
        // a story covered in many countries ranks high worldwide
        assertTrue(world.take(5).any { st -> st.articles.any { "Drohne" in it.title } })
        // Swiss ranking is led by stories with several Swiss newsrooms
        assertTrue(ch.take(5).all { st -> st.articles.map { Sources.get(it.sourceId)!!.group }.distinct().size >= 2 })
    }

    @Test fun reportHasAllParts() {
        val q = listOf(Markets.parse(Fixtures.read("yahoo_smi.json"), Instrument("^SSMI", "SMI", true))!!)
        val r = DailyReport.build(stories, q)
        assertEquals(3, r.inBrief.size)
        assertEquals(5, r.swiss.size)
        assertEquals(5, r.world.size)
        assertTrue(r.swiss.all { it.story.region == Region.HOME } && r.world.all { it.story.region == Region.WORLD })
        val ids = (r.inBrief + r.swiss + r.world).map { it.story.id }
        assertEquals(ids.size, ids.toSet().size)   // no story twice
        assertTrue(r.inBrief.none { it.story.category in setOf(Category.CULTURE, Category.PANORAMA) })
        assertTrue(r.inBrief.all { it.line.isNotBlank() && it.line.split(' ').size <= 29 })
        assertTrue(r.marketSummary.startsWith("Freundliche Börsen") || r.marketSummary.contains("SMI"))
        val t = r.text("Mittwoch, 2. Dezember")
        assertTrue(t.startsWith("Tagesbericht Mittwoch, 2. Dezember") && "Börse" in t && "Schweiz" in t)
    }
}

class SparkTest {
    @Test fun parsesSparkResponse() {
        val list = listOf(Instrument("^SSMI", "SMI", true), Instrument("^GDAXI", "DAX", true), Instrument("EURCHF=X", "EUR/CHF"), Instrument("BTC-USD", "Bitcoin"))
        val q = Markets.parseSpark(Fixtures.read("yahoo_spark.json"), list)
        assertEquals(list.map { it.symbol }, q.map { it.symbol })
        assertTrue(q.all { it.price > 0 && it.closes.isNotEmpty() })
        assertTrue(Markets.sparkUrl(list.map { it.symbol }).contains("symbols=%5ESSMI,%5EGDAXI,EURCHF%3DX,BTC-USD"))
    }
    @Test fun shortTitleSkipsLowerCaseFragments() {
        assertTrue(app.pocketnews.algo.ShortTitle.candidates("Banken stabil – doch Finma warnt vor neuen Risiken").none { it.startsWith("doch") })
    }
}
