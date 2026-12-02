package app.pocketnews.data

import app.pocketnews.data.Category.*
import app.pocketnews.data.Country.*
import app.pocketnews.data.Leaning.*

/**
 * News sources by country and language. The leaning is a rough, commonly used classification of the
 * editorial line (media studies / public perception), not a judgement of individual articles; it is shown
 * in the app as an approximate classification.
 */
object Sources {
    private fun f(url: String, hint: Category? = null, region: Region? = null) = Feed(url, hint, region)
    private val H = Region.HOME
    private val W = Region.WORLD

    private fun s(id: String, name: String, c: Country, l: Leaning, lang: String, vararg feeds: Feed, group: String = id, signal: Boolean = false) =
        Source(id, name, c, l, feeds.toList(), lang, signal, group)

    val all: List<Source> = listOf(
        // ---- Schweiz, deutsch ----
        s("srf", "SRF", CH, CENTER, "de",
            f("https://www.srf.ch/news/bnf/rss/1890", null, H), f("https://www.srf.ch/news/bnf/rss/1922", null, W),
            f("https://www.srf.ch/news/bnf/rss/1926", ECONOMY), f("https://www.srf.ch/news/bnf/rss/1646"),
            f("https://www.srf.ch/wissen/bnf/rss/630", SCIENCE), f("https://www.srf.ch/kultur/bnf/rss/454", CULTURE),
            f("https://www.srf.ch/sport/bnf/rss/718", SPORT)),
        s("nzz", "NZZ", CH, CENTER_RIGHT, "de",
            f("https://www.nzz.ch/recent.rss"), f("https://www.nzz.ch/schweiz.rss", null, H), f("https://www.nzz.ch/international.rss", null, W),
            f("https://www.nzz.ch/wirtschaft.rss", ECONOMY), f("https://www.nzz.ch/wissenschaft.rss", SCIENCE)),
        s("tagi", "Tages-Anzeiger", CH, CENTER_LEFT, "de", f("https://www.tagesanzeiger.ch/rss.html"), group = "tamedia"),
        s("baz", "Basler Zeitung", CH, CENTER, "de", f("https://www.bazonline.ch/rss.html"), group = "tamedia"),
        s("bz", "Berner Zeitung", CH, CENTER, "de", f("https://www.bernerzeitung.ch/rss.html"), group = "tamedia"),
        s("20min", "20 Minuten", CH, CENTER, "de", f("https://partner-feeds.20min.ch/rss/20minuten")),
        s("watson", "watson", CH, CENTER_LEFT, "de", f("https://www.watson.ch/api/2.0/rss/index.xml")),
        s("chmedia", "Luzerner Zeitung", CH, CENTER, "de", f("https://www.luzernerzeitung.ch/schweiz.rss", null, H)),
        s("republik", "Republik", CH, LEFT, "de", f("https://www.republik.ch/feed.xml")),
        s("woz", "WOZ", CH, LEFT, "de", f("https://www.woz.ch/t/startseite/feed")),
        s("infosperber", "Infosperber", CH, CENTER_LEFT, "de", f("https://www.infosperber.ch/feed/")),
        s("schweizerzeit", "Schweizerzeit", CH, RIGHT, "de", f("https://schweizerzeit.ch/feed/")),
        s("ip", "Inside Paradeplatz", CH, CENTER_RIGHT, "de", f("https://insideparadeplatz.ch/feed/", ECONOMY)),
        s("finews", "finews.ch", CH, CENTER, "de", f("https://www.finews.ch/news?format=feed", ECONOMY)),
        // ---- Schweiz, französisch ----
        s("rts", "RTS", CH, CENTER, "fr", f("https://www.rts.ch/info/suisse/?format=rss/news", null, H), f("https://www.rts.ch/info/monde/?format=rss/news", null, W),
            f("https://www.rts.ch/info/?format=rss/news")),
        s("letemps", "Le Temps", CH, CENTER, "fr", f("https://www.letemps.ch/articles.rss")),
        s("24h", "24 heures", CH, CENTER, "fr", f("https://www.24heures.ch/rss.html"), group = "tamediafr"),
        s("tdg", "Tribune de Genève", CH, CENTER, "fr", f("https://www.tdg.ch/rss.html"), group = "tamediafr"),
        s("20minfr", "20 minutes (CH)", CH, CENTER, "fr", f("https://partner-feeds.20min.ch/rss/20minutes")),
        s("watsonfr", "watson.ch/fr", CH, CENTER_LEFT, "fr", f("https://www.watson.ch/fr/api/2.0/rss/index.xml")),
        // ---- Schweiz, italienisch ----
        s("rsi", "RSI", CH, CENTER, "it", f("https://www.rsi.ch/info/?f=rss"), f("https://www.rsi.ch/info/mondo/?f=rss", null, W)),
        // ---- Deutschland ----
        s("tagesschau", "tagesschau", DE, CENTER, "de", f("https://www.tagesschau.de/xml/rss2/")),
        s("spiegel", "Spiegel", DE, CENTER_LEFT, "de", f("https://www.spiegel.de/schlagzeilen/index.rss")),
        s("zeit", "Zeit", DE, CENTER_LEFT, "de", f("https://newsfeed.zeit.de/index")),
        s("sz", "Süddeutsche Zeitung", DE, CENTER_LEFT, "de", f("https://rss.sueddeutsche.de/rss/Topthemen")),
        s("faz", "FAZ", DE, CENTER_RIGHT, "de", f("https://www.faz.net/rss/aktuell/")),
        s("welt", "Welt", DE, CENTER_RIGHT, "de", f("https://www.welt.de/feeds/latest.rss")),
        s("taz", "taz", DE, LEFT, "de", f("https://taz.de/!p4608;rss/")),
        s("dw", "DW", DE, CENTER, "de", f("https://rss.dw.com/xml/rss-de-all")),
        s("ntv", "n-tv", DE, CENTER, "de", f("https://www.n-tv.de/rss")),
        s("tagesspiegel", "Tagesspiegel", DE, CENTER_LEFT, "de", f("https://www.tagesspiegel.de/contentexport/feed/home")),
        s("bild", "Bild", DE, RIGHT, "de", f("https://www.bild.de/feed/alles.xml")),
        // ---- Österreich ----
        s("orf", "ORF", AT, CENTER, "de", f("https://rss.orf.at/news.xml")),
        s("standard", "Der Standard", AT, CENTER_LEFT, "de", f("https://www.derstandard.at/rss")),
        s("kurier", "Kurier", AT, CENTER, "de", f("https://kurier.at/xml/rss")),
        s("presse", "Die Presse", AT, CENTER_RIGHT, "de", f("https://www.diepresse.com/rss")),
        s("exxpress", "eXXpress", AT, RIGHT, "de", f("https://exxpress.at/feed/")),
        // ---- Frankreich ----
        s("lemonde", "Le Monde", FR, CENTER_LEFT, "fr", f("https://www.lemonde.fr/rss/une.xml")),
        s("figaro", "Le Figaro", FR, CENTER_RIGHT, "fr", f("https://www.lefigaro.fr/rss/figaro_actualites.xml")),
        s("liberation", "Libération", FR, LEFT, "fr", f("https://www.liberation.fr/arc/outboundfeeds/rss-all/?outputType=xml")),
        s("franceinfo", "franceinfo", FR, CENTER, "fr", f("https://www.francetvinfo.fr/titres.rss")),
        s("lexpress", "L'Express", FR, CENTER, "fr", f("https://www.lexpress.fr/arc/outboundfeeds/rss/alaune.xml")),
        s("va", "Valeurs actuelles", FR, RIGHT, "fr", f("https://www.valeursactuelles.com/feed")),
        // ---- Italien ----
        s("corriere", "Corriere della Sera", IT, CENTER, "it", f("https://xml2.corriereobjects.it/rss/homepage.xml")),
        s("repubblica", "la Repubblica", IT, CENTER_LEFT, "it", f("https://www.repubblica.it/rss/homepage/rss2.0.xml")),
        s("ansa", "ANSA", IT, CENTER, "it", f("https://www.ansa.it/sito/ansait_rss.xml")),
        s("sole", "Il Sole 24 Ore", IT, CENTER_RIGHT, "it", f("https://www.ilsole24ore.com/rss/italia.xml")),
        s("fatto", "Il Fatto Quotidiano", IT, CENTER_LEFT, "it", f("https://www.ilfattoquotidiano.it/feed/")),
        // ---- Grossbritannien ----
        s("bbcuk", "BBC", UK, CENTER, "en", f("https://feeds.bbci.co.uk/news/uk/rss.xml", null, H), f("https://feeds.bbci.co.uk/news/rss.xml")),
        s("guardian", "The Guardian", UK, CENTER_LEFT, "en", f("https://www.theguardian.com/uk/rss")),
        s("sky", "Sky News", UK, CENTER, "en", f("https://feeds.skynews.com/feeds/rss/uk.xml", null, H)),
        s("dailymail", "Daily Mail", UK, RIGHT, "en", f("https://www.dailymail.co.uk/news/index.rss")),
        s("gbnews", "GB News", UK, RIGHT, "en", f("https://www.gbnews.com/feeds/news.rss")),
        // ---- USA ----
        s("nythome", "New York Times", US, CENTER_LEFT, "en", f("https://rss.nytimes.com/services/xml/rss/nyt/HomePage.xml")),
        s("wapo", "Washington Post", US, CENTER_LEFT, "en", f("https://feeds.washingtonpost.com/rss/national", null, H)),
        s("nprnews", "NPR", US, CENTER_LEFT, "en", f("https://feeds.npr.org/1001/rss.xml")),
        s("abc", "ABC News", US, CENTER, "en", f("https://abcnews.go.com/abcnews/topstories")),
        s("cbs", "CBS News", US, CENTER, "en", f("https://www.cbsnews.com/latest/rss/main")),
        s("wsj", "Wall Street Journal", US, CENTER_RIGHT, "en", f("https://feeds.content.dowjones.io/public/rss/RSSWorldNews", null, W)),
        s("foxus", "Fox News", US, RIGHT, "en", f("https://moxie.foxnews.com/google-publisher/latest.xml")),
        s("nypost", "New York Post", US, RIGHT, "en", f("https://nypost.com/feed/")),
        // ---- International (englisch): Welt-Signal im Hintergrund ----
        s("bbc", "BBC World", UK, CENTER, "en", f("https://feeds.bbci.co.uk/news/world/rss.xml", null, W), signal = true),
        s("nyt", "NYT World", US, CENTER_LEFT, "en", f("https://rss.nytimes.com/services/xml/rss/nyt/World.xml", null, W), signal = true),
        s("npr", "NPR World", US, CENTER_LEFT, "en", f("https://feeds.npr.org/1004/rss.xml", null, W), signal = true),
        s("aljazeera", "Al Jazeera", INT, CENTER, "en", f("https://www.aljazeera.com/xml/rss/all.xml", null, W), signal = true),
        s("fox", "Fox News World", US, RIGHT, "en", f("https://moxie.foxnews.com/google-publisher/world.xml", null, W), signal = true),
    )

    private val byId = all.associateBy { it.id }
    fun get(id: String): Source? = byId[id]
    fun name(id: String) = byId[id]?.name ?: id
    fun lang(id: String) = byId[id]?.lang ?: "de"

    /** Countries whose media a reader in [home] reading [lang] gets by default (same language area). */
    fun neighbours(home: Country, lang: String): Set<Country> = when (lang) {
        "de" -> if (home == CH) setOf(CH, DE, AT) else setOf(DE, AT)
        "fr" -> if (home == CH) setOf(CH, FR) else setOf(FR)
        "it" -> if (home == CH) setOf(CH, IT) else setOf(IT)
        "en" -> if (home == UK || home == US) setOf(UK, US) else emptySet()
        else -> emptySet()
    }

    /**
     * Default selection: sources in one of the reader's news languages from the home country or the same
     * language area. English world feeds ([Source.signal]) are the English news of readers outside UK/US.
     */
    fun defaultEnabled(s: Source, home: Country, langs: Set<String>): Boolean {
        if (s.lang !in langs) return false
        if (s.signal) return home != UK && home != US
        return s.country in neighbours(home, s.lang)
    }
}
