package app.pocketnews.algo

import app.pocketnews.data.Article
import app.pocketnews.data.Feed
import app.pocketnews.data.Region
import app.pocketnews.net.FeedParser

/** Real feeds captured on 2026-12-02 ~18:40 CET (src/test/resources/feeds). */
object Fixtures {
    init { app.pocketnews.data.Settings.systemLocale = { app.pocketnews.SysLocale("de", "CH") } }
    /** Swiss reader, German app and news (the 1.0 default). */
    val de = app.pocketnews.data.Settings(country = app.pocketnews.data.Country.CH, uiLang = "de", newsLangs = setOf("de"))

    val NOW: Long = java.time.OffsetDateTime.parse("2026-12-02T18:40:00+01:00").toInstant().toEpochMilli()
    val files = mapOf(
        "srf_news" to ("srf" to Feed("x")), "srf_int" to ("srf" to Feed("x", region = Region.WORLD)), "nzz_schweiz" to ("nzz" to Feed("x", region = Region.HOME)),
        "nzz_int" to ("nzz" to Feed("x", region = Region.WORLD)), "tagi" to ("tagi" to Feed("x")), "20min" to ("20min" to Feed("x")),
        "watson" to ("watson" to Feed("x")), "luzerner" to ("chmedia" to Feed("x", region = Region.HOME)), "republik" to ("republik" to Feed("x")),
        "woz" to ("woz" to Feed("x")), "tagesschau" to ("tagesschau" to Feed("x")), "spiegel" to ("spiegel" to Feed("x")),
        "faz" to ("faz" to Feed("x")), "welt" to ("welt" to Feed("x")), "taz" to ("taz" to Feed("x")), "dw" to ("dw" to Feed("x")),
        "orf" to ("orf" to Feed("x")), "derstandard" to ("standard" to Feed("x")), "infosperber" to ("infosperber" to Feed("x")),
        "schweizerzeit" to ("schweizerzeit" to Feed("x")), "ip" to ("ip" to Feed("x")), "bazonline" to ("baz" to Feed("x")),
        "bernerz" to ("bz" to Feed("x")),
    )
    fun read(name: String) = Fixtures::class.java.getResource("/feeds/$name")!!.readText()
    /** Other languages, captured 2026-12-02 ~20:40 CET: file -> (source, feed). */
    val more = mapOf(
        "rts" to ("rts" to Feed("x")), "rts2" to ("rts" to Feed("x", region = Region.HOME)), "letemps" to ("letemps" to Feed("x")),
        "24h" to ("24h" to Feed("x")), "watsonfr" to ("watsonfr" to Feed("x")), "20minfr" to ("20minfr" to Feed("x")),
        "lemonde" to ("lemonde" to Feed("x")), "figaro" to ("figaro" to Feed("x")), "liberation" to ("liberation" to Feed("x")),
        "franceinfo" to ("franceinfo" to Feed("x")), "corriere" to ("corriere" to Feed("x")), "repubblica" to ("repubblica" to Feed("x")),
        "ansa" to ("ansa" to Feed("x")), "rsi" to ("rsi" to Feed("x")), "bbcuk" to ("bbcuk" to Feed("x")), "guardian" to ("guardian" to Feed("x")),
        "sky" to ("sky" to Feed("x")), "dailymail" to ("dailymail" to Feed("x")), "nythome" to ("nythome" to Feed("x")),
        "nprnews" to ("nprnews" to Feed("x")), "foxus" to ("foxus" to Feed("x")), "wsj" to ("wsj" to Feed("x", region = Region.WORLD)),
    )
    val NOW2: Long = java.time.OffsetDateTime.parse("2026-12-02T20:45:00+01:00").toInstant().toEpochMilli()
    val moreArticles: List<Article> by lazy { more.flatMap { (f, sf) -> FeedParser.parse(read("$f.xml"), sf.first, sf.second) } }

    val articles: List<Article> by lazy {
        files.flatMap { (f, sf) -> FeedParser.parse(read("$f.xml"), sf.first, sf.second) }
    }
}
