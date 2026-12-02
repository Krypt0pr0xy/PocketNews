package app.pocketnews.algo

import app.pocketnews.data.Article
import app.pocketnews.data.Feed
import app.pocketnews.data.Region
import app.pocketnews.net.FeedParser

/** Real feeds captured on 2026-12-02 ~18:40 CET (src/test/resources/feeds). */
object Fixtures {
    val NOW: Long = java.time.OffsetDateTime.parse("2026-12-02T18:40:00+01:00").toInstant().toEpochMilli()
    val files = mapOf(
        "srf_news" to ("srf" to Feed("x")), "srf_int" to ("srf" to Feed("x", region = Region.WORLD)), "nzz_schweiz" to ("nzz" to Feed("x", region = Region.CH)),
        "nzz_int" to ("nzz" to Feed("x", region = Region.WORLD)), "tagi" to ("tagi" to Feed("x")), "20min" to ("20min" to Feed("x")),
        "watson" to ("watson" to Feed("x")), "luzerner" to ("chmedia" to Feed("x", region = Region.CH)), "republik" to ("republik" to Feed("x")),
        "woz" to ("woz" to Feed("x")), "tagesschau" to ("tagesschau" to Feed("x")), "spiegel" to ("spiegel" to Feed("x")),
        "faz" to ("faz" to Feed("x")), "welt" to ("welt" to Feed("x")), "taz" to ("taz" to Feed("x")), "dw" to ("dw" to Feed("x")),
        "orf" to ("orf" to Feed("x")), "derstandard" to ("standard" to Feed("x")), "infosperber" to ("infosperber" to Feed("x")),
        "schweizerzeit" to ("schweizerzeit" to Feed("x")), "ip" to ("ip" to Feed("x")), "bazonline" to ("baz" to Feed("x")),
        "bernerz" to ("bz" to Feed("x")),
    )
    fun read(name: String) = Fixtures::class.java.getResource("/feeds/$name")!!.readText()
    val articles: List<Article> by lazy {
        files.flatMap { (f, sf) -> FeedParser.parse(read("$f.xml"), sf.first, sf.second) }
    }
}
