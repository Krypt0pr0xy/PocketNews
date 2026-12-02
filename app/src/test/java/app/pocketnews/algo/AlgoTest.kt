package app.pocketnews.algo

import app.pocketnews.data.Article
import app.pocketnews.data.Category
import app.pocketnews.data.Feed
import app.pocketnews.data.Region
import app.pocketnews.net.ArticleExtractor
import app.pocketnews.net.FeedParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextTest {
    @Test fun sentencesKeepAbbreviationsAndDates() {
        val s = Text.sentences("Am 2. Dezember sprach Dr. Muster z. B. über Zölle. Der Bundesrat entschied anders! Warum? «Das ist falsch», sagte sie.")
        assertEquals(listOf("Am 2. Dezember sprach Dr. Muster z. B. über Zölle.", "Der Bundesrat entschied anders!", "Warum?", "«Das ist falsch», sagte sie."), s)
    }
    @Test fun stemmingFoldsInflections() {
        assertEquals(Text.stem("botschaft"), Text.stem("botschaften"))
        assertEquals(Text.stem("drohne"), Text.stem("drohnen"))
        assertEquals(Text.stem("schweizer"), Text.stem("schweizern"))
        assertTrue(Text.terms("Die russische Drohne und der Krieg").containsAll(listOf(Text.stem("russische"), Text.stem("drohne"))))
        assertTrue(Text.terms("der die das und").isEmpty())
    }
}

class FeedParserTest {
    @Test fun rssWithCdataAndImages() {
        val a = FeedParser.parse(Fixtures.read("20min.xml"), "20min", Feed("x"))
        assertTrue(a.size > 50)
        val first = a.first()
        assertTrue(first.title.isNotBlank() && first.url.startsWith("https://www.20min.ch/"))
        assertTrue(first.published > 0)
        assertTrue(a.count { it.imageUrl != null } > a.size / 2)
    }
    @Test fun atomFeed() {
        val a = FeedParser.parse(Fixtures.read("watson.xml"), "watson", Feed("x"))
        assertTrue(a.size > 50)
        assertTrue(a.all { it.url.startsWith("https://www.watson.ch/") })
        assertTrue(a.none { it.teaser.contains("Auf https://www.watson.ch lesen") })
    }
    @Test fun srfTeaserWithoutHtml() {
        val a = FeedParser.parse(Fixtures.read("srf_news.xml"), "srf", Feed("x"))
        assertTrue(a.isNotEmpty() && a.none { '<' in it.teaser || "&lt;" in it.teaser })
        assertTrue(a.first().imageUrl!!.startsWith("https://www.srf.ch/"))
    }
    @Test fun dates() {
        assertNotNull(FeedParser.parseDate("Wed, 02 Dec 2026 18:32:16 +0100"))
        assertNotNull(FeedParser.parseDate("Wed, 02 Dec 2026 17:12:46 GMT"))
        assertNotNull(FeedParser.parseDate("2026-12-02T16:00:00.000Z"))
        assertNotNull(FeedParser.parseDate("2026-12-02T15:25:00Z"))
        assertEquals(FeedParser.parseDate("Wed, 02 Dec 2026 18:32:16 +0100"), FeedParser.parseDate("2026-12-02T17:32:16Z"))
    }
    @Test fun allFixtureFeedsParse() {
        for (f in Fixtures.files.keys) assertTrue(f, FeedParser.parse(Fixtures.read("$f.xml"), "x", Feed("x")).isNotEmpty())
    }
}

class DigestTest {
    private val stories by lazy { Digest(now = Fixtures.NOW).build(Fixtures.articles) }

    private fun storyWith(vararg words: String) = stories.first { s -> s.articles.any { a -> words.all { a.title.contains(it, true) } } }

    @Test fun bigStoryIsBundledAcrossSources() {
        val s = storyWith("Drohne", "Botschaft")
        assertTrue("sources ${s.sourceCount}", s.sourceCount >= 6)
        assertTrue(s.articles.all { a -> listOf("Drohne", "Botschaft").any { a.title.contains(it, true) } })
        assertEquals(Category.POLITICS, s.category)
        assertEquals(Region.WORLD, s.region)
        assertTrue(ShortTitle.wordCount(s.shortTitle) <= ShortTitle.MAX_WORDS)
        assertTrue("top ranked", stories.indexOf(s) < 5)
    }
    @Test fun storiesDoNotMixTopics() {
        val buffett = storyWith("Buffett")
        assertTrue(buffett.articles.none { it.title.contains("Drohne") || it.title.contains("Clooney") })
        val clooney = storyWith("Clooney")
        assertEquals(Region.HOME, clooney.region)
        assertTrue(clooney.articles.all { it.title.contains("Clooney") || it.teaser.contains("Clooney") })
    }
    @Test fun tamediaCountsOnce() {
        // the same Tamedia article in three papers must not beat a story covered by several independent media
        val s = stories.first { st -> st.articles.map { it.sourceId }.toSet() == setOf("tagi", "baz", "bz") }
        val drohne = storyWith("Drohne", "Botschaft")
        assertTrue(s.score < drohne.score / 2)
    }
    @Test fun swissStoriesAreTagged() {
        assertEquals(Region.HOME, storyWith("Staatsverweigerer").region)
        assertEquals(Category.CRIME, storyWith("Staatsverweigerer").category)
        assertTrue(stories.take(30).count { it.region == Region.HOME } >= 8)
    }
    @Test fun adsAndBriefingsSkipped() {
        assertTrue(stories.none { s -> s.articles.any { it.title.contains("Das Wichtigste des Tages") || "/werbung/" in it.url } })
    }
    @Test fun leaningFromSources() {
        val s = storyWith("Drohne", "Botschaft")
        val (lo, hi) = s.leaningSpread!!
        assertTrue(lo < 0 && hi > 0)
    }
    @Test fun fastEnough() {
        val t = System.nanoTime()
        Digest(now = Fixtures.NOW).build(Fixtures.articles)
        assertTrue(System.nanoTime() - t < 5_000_000_000L)
    }
}

class ShortTitleTest {
    @Test fun splitsKickers() {
        assertTrue("DAX schließt erneut im Plus" in ShortTitle.candidates("Marktbericht: DAX schließt erneut im Plus"))
        assertTrue("Staatsverweigerer muss vier Jahre ins Gefängnis" in ShortTitle.candidates("Entführungsfall Pfäffikon ZH – Staatsverweigerer muss vier Jahre ins Gefängnis"))
    }
    @Test fun shortensLongTitles() {
        val t = ShortTitle.shorten("Tabuthema Wochenbettpsychose: Geburt, Halluzinationen, Polizei: «Mein Mann schämte sich für mich»")
        assertEquals("Tabuthema Wochenbettpsychose", t)
        assertTrue(ShortTitle.wordCount(ShortTitle.shorten("eins zwei drei vier fünf sechs sieben acht neun zehn elf zwölf")) <= ShortTitle.MAX_WORDS)
    }
}

class SummarizerTest {
    @Test fun picksCommonFactsWithoutRepeats() {
        val c = Vec.normalised(Text.terms("Drohne Botschaft Kiew Russland Angriff").associateWith { 1.0 })
        val out = Summarizer.summarize(listOf(
            Summarizer.Input("a", "Eine russische Drohne ist vor der deutschen Botschaft in Kiew abgestürzt. Fenster gingen zu Bruch. Das Wetter war kalt und klar."),
            Summarizer.Input("b", "Vor der deutschen Botschaft in Kiew ist eine russische Drohne abgestürzt. Mindestens acht Menschen starben bei dem Angriff auf Kiew."),
            Summarizer.Input("c", "Russland greift Kiew erneut mit Drohnen an. Die Botschaft wurde beschädigt. Folgen Sie uns auf Instagram."),
        ), c, maxSentences = 3)
        assertTrue(out.size in 2..3)
        assertTrue(out.none { "Instagram" in it || "Wetter" in it })
        // the two near-identical lead sentences are not both chosen
        assertTrue(out.count { "abgestürzt" in it } == 1)
    }
}

class ExtractorTest {
    @Test fun jsonLdArticleBody() {
        val t = ArticleExtractor.extract(Fixtures.read("art_srf_news.html"))
        assertTrue(t.length > 2000)
        assertTrue(Text.sentences(t).size > 10)
        assertTrue("Buffett" in t)
    }
    @Test fun paragraphsFallback() {
        val t = ArticleExtractor.extract(Fixtures.read("art_infosperber.html"))
        assertTrue(t.length > 2000)
        assertTrue("function GetDay" !in t)
    }
    @Test fun twentyMin() {
        val t = ArticleExtractor.extract(Fixtures.read("art_20min.html"))
        assertTrue(t.length > 800)
    }
}

class ClassifierTest {
    private fun art(title: String, teaser: String = "", src: String = "srf", url: String = "https://x.ch/a") = Article(src, title, teaser, url, 1L)
    @Test fun topics() {
        assertEquals(Category.ECONOMY, Classifier.category(listOf(art("SNB senkt den Leitzins", "Die Inflation sinkt, der Franken bleibt stark."))))
        assertEquals(Category.SPORT, Classifier.category(listOf(art("Nati gewinnt gegen Schweden", "Der Trainer lobt die Spieler nach dem Match."))))
        assertEquals(Category.SCIENCE, Classifier.category(listOf(art("Forscher der ETH entdecken neuen Planeten", "Die Studie erscheint im Fachjournal."))))
        assertEquals(Category.POLITICS, Classifier.category(listOf(art("Nationalrat lehnt Initiative ab", "Die SVP unterlag im Parlament."))))
    }
    @Test fun regions() {
        assertEquals(Region.HOME, Classifier.region(listOf(art("Brand in Winterthur", "Die Feuerwehr war im Einsatz."))))
        assertEquals(Region.WORLD, Classifier.region(listOf(art("Trump trifft Putin", "Gipfel in Alaska", "tagesschau"))))
        assertEquals(Region.WORLD, Classifier.region(listOf(art("Wahl", "", "nzz", "https://www.nzz.ch/international/wahl-ld.1"))))
    }
}

class BlindspotRateTest {
    @Test fun blindspotIsRare() {
        val st = Digest(now = Fixtures.NOW).build(Fixtures.articles).take(60)
        val n = st.count { it.blindspot != null }
        assertTrue("blindspots $n: " + st.filter { it.blindspot != null }.map { it.shortTitle }, n in 1..8)
    }
}

class SafetyTest {
    @Test fun onlyWebLinksFromFeeds() {
        val xml = """<rss><channel>
            <item><title>Gefährlicher Link im Feed</title><link>javascript:alert(1)</link><description>Text der Meldung hier.</description></item>
            <item><title>Datei-Link im Feed hier</title><link>file:///data/data/app.pocketnews/files/settings.json</link></item>
            <item><title>Intent-Link im Feed hier</title><link>intent://x#Intent;end</link></item>
            <item><title>Normale Meldung im Feed</title><link>https://www.srf.ch/news/a</link><enclosure url="content://evil/img" type="image/jpeg"/></item>
        </channel></rss>"""
        val a = FeedParser.parse(xml, "srf", Feed("x"))
        assertEquals(listOf("https://www.srf.ch/news/a"), a.map { it.url })
        assertEquals(null, a.single().imageUrl)
    }
    @Test fun httpRefusesNonWebUrls() {
        for (u in listOf("file:///etc/passwd", "content://x", "ftp://x/y", "jar:file:/x!/y")) {
            assertTrue(u, runCatching { app.pocketnews.net.Http.get(u) }.isFailure)
        }
        assertTrue(app.pocketnews.net.Http.isWebUrl("https://www.nzz.ch/a"))
    }
    @Test fun xmlEntitiesAreNotResolved() {
        val xml = """<?xml version="1.0"?><!DOCTYPE r [<!ENTITY x SYSTEM "file:///etc/passwd">]>
            <rss><channel><item><title>Titel mit Entity &x; drin</title><link>https://a.ch/b</link></item></channel></rss>"""
        val a = FeedParser.parse(xml, "srf", Feed("x"))
        assertTrue(a.none { "root:" in it.title })
    }
}
