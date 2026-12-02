package app.pocketnews.data

import app.pocketnews.data.Category.*
import app.pocketnews.data.Leaning.*

/**
 * News sources. The leaning is a rough, commonly used classification of the editorial line
 * (media studies / public perception), not a judgement of individual articles. It is shown in the
 * app as "ungefähre Einordnung".
 */
object Sources {
    private fun f(url: String, hint: Category? = null, region: Region? = null) = Feed(url, hint, region)
    private val CHR = Region.CH
    private val W = Region.WORLD

    val all: List<Source> = listOf(
        // ---- Schweiz ----
        Source("srf", "SRF", SourceRegion.CH, CENTER, listOf(
            f("https://www.srf.ch/news/bnf/rss/1890", null, CHR),
            f("https://www.srf.ch/news/bnf/rss/1922", null, W),
            f("https://www.srf.ch/news/bnf/rss/1926", ECONOMY),
            f("https://www.srf.ch/news/bnf/rss/1646"),
            f("https://www.srf.ch/wissen/bnf/rss/630", SCIENCE),
            f("https://www.srf.ch/kultur/bnf/rss/454", CULTURE),
            f("https://www.srf.ch/sport/bnf/rss/718", SPORT),
        )),
        Source("nzz", "NZZ", SourceRegion.CH, CENTER_RIGHT, listOf(
            f("https://www.nzz.ch/recent.rss"),
            f("https://www.nzz.ch/schweiz.rss", null, CHR),
            f("https://www.nzz.ch/international.rss", null, W),
            f("https://www.nzz.ch/wirtschaft.rss", ECONOMY),
            f("https://www.nzz.ch/wissenschaft.rss", SCIENCE),
        )),
        Source("tagi", "Tages-Anzeiger", SourceRegion.CH, CENTER_LEFT, listOf(f("https://www.tagesanzeiger.ch/rss.html")), group = "tamedia"),
        Source("baz", "Basler Zeitung", SourceRegion.CH, CENTER, listOf(f("https://www.bazonline.ch/rss.html")), group = "tamedia"),
        Source("bz", "Berner Zeitung", SourceRegion.CH, CENTER, listOf(f("https://www.bernerzeitung.ch/rss.html")), group = "tamedia"),
        Source("20min", "20 Minuten", SourceRegion.CH, CENTER, listOf(f("https://partner-feeds.20min.ch/rss/20minuten"))),
        Source("watson", "watson", SourceRegion.CH, CENTER_LEFT, listOf(f("https://www.watson.ch/api/2.0/rss/index.xml"))),
        Source("chmedia", "Luzerner Zeitung", SourceRegion.CH, CENTER, listOf(f("https://www.luzernerzeitung.ch/schweiz.rss", null, CHR))),
        Source("republik", "Republik", SourceRegion.CH, LEFT, listOf(f("https://www.republik.ch/feed.xml"))),
        Source("woz", "WOZ", SourceRegion.CH, LEFT, listOf(f("https://www.woz.ch/t/startseite/feed"))),
        Source("infosperber", "Infosperber", SourceRegion.CH, CENTER_LEFT, listOf(f("https://www.infosperber.ch/feed/"))),
        Source("schweizerzeit", "Schweizerzeit", SourceRegion.CH, RIGHT, listOf(f("https://schweizerzeit.ch/feed/"))),
        Source("ip", "Inside Paradeplatz", SourceRegion.CH, CENTER_RIGHT, listOf(f("https://insideparadeplatz.ch/feed/", ECONOMY))),
        Source("finews", "finews.ch", SourceRegion.CH, CENTER, listOf(f("https://www.finews.ch/news?format=feed", ECONOMY))),
        // ---- Deutschland / Österreich (deutsch, international) ----
        Source("tagesschau", "tagesschau", SourceRegion.DE, CENTER, listOf(f("https://www.tagesschau.de/xml/rss2/"))),
        Source("spiegel", "Spiegel", SourceRegion.DE, CENTER_LEFT, listOf(f("https://www.spiegel.de/schlagzeilen/index.rss"))),
        Source("zeit", "Zeit", SourceRegion.DE, CENTER_LEFT, listOf(f("https://newsfeed.zeit.de/index"))),
        Source("faz", "FAZ", SourceRegion.DE, CENTER_RIGHT, listOf(f("https://www.faz.net/rss/aktuell/"))),
        Source("welt", "Welt", SourceRegion.DE, CENTER_RIGHT, listOf(f("https://www.welt.de/feeds/latest.rss"))),
        Source("taz", "taz", SourceRegion.DE, LEFT, listOf(f("https://taz.de/!p4608;rss/"))),
        Source("dw", "DW", SourceRegion.DE, CENTER, listOf(f("https://rss.dw.com/xml/rss-de-all"))),
        Source("orf", "ORF", SourceRegion.AT, CENTER, listOf(f("https://rss.orf.at/news.xml"))),
        Source("standard", "Der Standard", SourceRegion.AT, CENTER_LEFT, listOf(f("https://www.derstandard.at/rss"))),
        // ---- International, englisch (standardmässig aus: werden nicht mit deutschen Meldungen gebündelt) ----
        Source("bbc", "BBC", SourceRegion.INT, CENTER, listOf(f("https://feeds.bbci.co.uk/news/world/rss.xml", null, W)), "en", false),
        Source("nyt", "New York Times", SourceRegion.INT, CENTER_LEFT, listOf(f("https://rss.nytimes.com/services/xml/rss/nyt/World.xml", null, W)), "en", false),
        Source("npr", "NPR", SourceRegion.INT, CENTER_LEFT, listOf(f("https://feeds.npr.org/1004/rss.xml", null, W)), "en", false),
        Source("aljazeera", "Al Jazeera", SourceRegion.INT, CENTER, listOf(f("https://www.aljazeera.com/xml/rss/all.xml", null, W)), "en", false),
        Source("fox", "Fox News", SourceRegion.INT, RIGHT, listOf(f("https://moxie.foxnews.com/google-publisher/world.xml", null, W)), "en", false),
    )

    private val byId = all.associateBy { it.id }
    fun get(id: String): Source? = byId[id]
    fun name(id: String) = byId[id]?.name ?: id
}
