package app.pocketnews.data

import app.pocketnews.algo.Fixtures
import app.pocketnews.net.Http
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ServiceTest {
    @get:Rule val tmp = TemporaryFolder()

    /** Fake web: every SRF feed URL returns the SRF fixture, 20min its fixture, all others fail. */
    private fun fakeHttp(url: String): Http.Response = when {
        "srf.ch" in url && "/rss/" in url -> Http.Response(200, Fixtures.read("srf_news.xml").toByteArray(), "text/xml; charset=UTF-8")
        "20min" in url && "rss" in url -> Http.Response(200, Fixtures.read("20min.xml").toByteArray(), "application/xml")
        url.startsWith("https://www.srf.ch/news/") -> Http.Response(200, Fixtures.read("art_srf_news.html").toByteArray(), "text/html; charset=utf-8")
        else -> Http.Response(404, ByteArray(0), null)
    }

    @Test fun fetchKeepsCacheOfFailedSourcesAndRoundTrips() = runBlocking {
        val store = Store(tmp.root)
        val old = Article("nzz", "Alter NZZ-Artikel über die Armee", "Teaser", "https://www.nzz.ch/a", Fixtures.NOW - 3_600_000L)
        store.saveArticles(listOf(old), Fixtures.NOW - 7_200_000L)
        val svc = NewsService(store) { fakeHttp(it) }
        val only = setOf("srf", "20min", "nzz")
        val r = svc.fetch(Fixtures.de.copy(sourceOverrides = Sources.all.associate { it.id to (it.id in only) }, globalSignal = false), Fixtures.NOW)
        assertTrue(r.articles.any { it.sourceId == "srf" } && r.articles.any { it.sourceId == "20min" })
        assertTrue("cached NZZ kept", old in r.articles)
        assertEquals(listOf("NZZ"), r.failedSources)
        // SRF has several feeds with the same items: digest de-duplicates by URL
        val stories = svc.digest(r.articles, Fixtures.de, Fixtures.NOW)
        val urls = stories.flatMap { s -> s.articles.map { it.url } }
        assertEquals(urls.size, urls.toSet().size)
        val (loaded, at) = store.loadArticles()!!
        assertEquals(r.articles.size, loaded.size)
        assertEquals(Fixtures.NOW, at)
        assertEquals(r.articles.toSet(), loaded.toSet())
    }

    @Test fun detailUsesFullTexts() = runBlocking {
        val store = Store(tmp.root)
        val svc = NewsService(store) { fakeHttp(it) }
        val stories = svc.digest(Fixtures.articles, Fixtures.de, Fixtures.NOW)
        val s = stories.first { st -> st.articles.any { it.sourceId == "srf" && "Buffett" in it.title && it.url.startsWith("https://www.srf.ch/news/") } }
        val d = svc.detail(s)
        assertTrue(d.textsFound >= 1)
        assertTrue(d.summary.size in 2..5)
        assertTrue(d.summary.any { "Buffett" in it })
        assertTrue(d.keywords.any { "Buffett" in it })
        assertTrue(store.loadText(s.articles.first { it.sourceId == "srf" }.url) != null || d.textsFound >= 1)
    }

    @Test fun settingsAndReadRoundTrip() {
        val store = Store(tmp.root)
        val s = Fixtures.de.copy(sourceOverrides = mapOf("woz" to false, "rts" to true), maxAgeHours = 24, dailyNotification = true, notifyHour = 6, hideSingleSource = true,
            hiddenCategories = setOf(Category.SPORT), theme = ThemeMode.DARK, style = app.pocketnews.data.ThemeStyle.TERMINAL, uiLang = "fr", country = Country.FR, newsLangs = setOf("fr", "de"))
        store.saveSettings(s)
        assertEquals(s, store.loadSettings())
        store.saveRead(mapOf("a" to Fixtures.NOW, "old" to Fixtures.NOW - 8 * 86_400_000L), Fixtures.NOW)
        assertEquals(mapOf("a" to Fixtures.NOW), store.loadRead())
        assertEquals(Settings(), Store(tmp.newFolder()).loadSettings())
        // 1.1 settings file: list of switched-off sources
        val old = tmp.newFolder()
        java.io.File(old, "settings.json").writeText("""{"disabled":["woz","bbc"],"maxAge":24}""")
        val m = Store(old).loadSettings()
        assertEquals(mapOf("woz" to false, "bbc" to false), m.sourceOverrides)
        assertEquals(24, m.maxAgeHours)
        assertEquals(app.pocketnews.data.ThemeStyle.KONTRAST, m.style)
    }
}

/** Real internet: run with PN_LIVE=1 to check every feed URL and the article extraction. */
class LiveTest {
    @Test fun allFeedsReachable() = runBlocking {   // all countries and languages
        assumeTrue(System.getenv("PN_LIVE") == "1")
        val sb = StringBuilder()
        var bad = 0
        for (s in Sources.all) for (f in s.feeds) {
            val r = runCatching { Http.get(f.url) }
            val n = r.getOrNull()?.takeIf { it.code == 200 }?.let { app.pocketnews.net.FeedParser.parse(it.text(), s.id, f).size } ?: 0
            if (n == 0) bad++
            sb.append("${s.id} $n ${r.getOrNull()?.code ?: r.exceptionOrNull()} ${f.url}\n")
        }
        java.io.File("build/live-feeds.txt").writeText(sb.toString())
        assertEquals(sb.toString(), 0, bad)
    }

    @Test fun digestAndDetailsLive() = runBlocking {
        assumeTrue(System.getenv("PN_LIVE") == "1")
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val svc = NewsService(Store(dir))
        val r = svc.fetch(Fixtures.de)
        val stories = svc.digest(r.articles, Fixtures.de)
        val sb = StringBuilder("articles=${r.articles.size} stories=${stories.size} failed=${r.failedSources}\n")
        for (s in stories.take(12)) {
            val d = svc.detail(s)
            sb.append("\n## ${s.shortTitle} [${s.category.label} · ${s.region} · ${s.leaning?.label}] ${s.sourceCount} Quellen, Texte ${d.textsFound}/${d.textsTried}\n")
            for (l in d.summary) sb.append(" • $l\n")
            sb.append("   Zahlen: ${d.facts.map { it.text + " (" + it.sources + ")" }}  Blindspot: ${s.blindspot}\n")
            sb.append("   Stichworte: ${d.keywords}\n")
        }
        val quotes = Markets.fetch(Markets.defaults + Markets.watchlist("NESN.SW"))
        sb.append("\n## Börse (${quotes.size}/${Markets.defaults.size + 1})\n").append(Markets.summary(quotes)).append('\n')
        quotes.forEach { sb.append("  ${it.name} ${Markets.price(it)} ${Markets.pct(it.changePct)}\n") }
        val rep = DailyReport.build(stories, quotes)
        sb.append("\n## Bericht\n").append(rep.text("heute"))
        sb.append("\n\nWeltweit (englische Medien): ").append(stories.filter { it.worldwide.isNotEmpty() }.take(15).map { it.shortTitle + " " + it.worldwide })
        java.io.File("build/live-digest.txt").writeText(sb.toString())
        assertTrue(stories.size > 20)
        assertTrue(quotes.size >= Markets.defaults.size - 2)
    }
}
