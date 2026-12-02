package app.pocketnews.net

import app.pocketnews.algo.Text
import app.pocketnews.data.Article
import app.pocketnews.data.Feed
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Parses RSS 2.0 and Atom feeds into [Article]s. Pure JVM (jsoup), no android.* */
object FeedParser {

    fun parse(xml: String, sourceId: String, feed: Feed): List<Article> {
        val doc = Jsoup.parse(xml, "", Parser.xmlParser())
        val items = doc.getElementsByTag("item").ifEmpty { doc.getElementsByTag("entry") }
        return items.mapNotNull { item(it, sourceId, feed) }
    }

    private fun item(e: Element, sourceId: String, feed: Feed): Article? {
        val title = Text.clean(htmlToText(child(e, "title") ?: return null))
        if (title.isBlank() || title.length < 8) return null
        val url = link(e)?.takeIf { Http.isWebUrl(it) } ?: return null
        val rawDesc = child(e, "description") ?: child(e, "summary") ?: child(e, "content:encoded") ?: child(e, "content") ?: ""
        var teaser = Text.clean(htmlToText(rawDesc))
        if (JUNK.any { teaser.equals(it, true) } || teaser.length < 20) {
            val alt = child(e, "content:encoded") ?: child(e, "content")
            teaser = if (alt != null) Text.clean(htmlToText(alt)) else ""
        }
        teaser = JUNK_TAIL.replace(teaser, "").trim()
        if (teaser.equals(title, true)) teaser = ""
        if (teaser.length > 700) teaser = teaser.take(700).substringBeforeLast(' ') + " …"
        val date = (child(e, "pubDate") ?: child(e, "dc:date") ?: child(e, "published") ?: child(e, "updated"))?.let { parseDate(it) } ?: 0L
        val cat = e.getElementsByTag("category").firstOrNull()?.let { (it.attr("term").ifBlank { it.text() }).trim() }?.takeIf { it.isNotBlank() }
        return Article(sourceId, title, teaser, url, date, image(e, rawDesc)?.takeIf { Http.isWebUrl(it) }, cat, feed.hint, feed.region)
    }

    private val JUNK = listOf("Beitrag öffnen", "Weiterlesen", "Mehr lesen", "read more")
    private val JUNK_TAIL = Regex("""(\(Auf https?://\S+ lesen\)|Beitrag öffnen|Weiterlesen\s*…?|\[…]|Read more|The post .* appeared first on .*)$""")

    private fun child(e: Element, tag: String): String? =
        e.children().firstOrNull { it.tagName().equals(tag, true) }?.let { it.wholeText().ifBlank { it.text() } }?.trim()?.takeIf { it.isNotEmpty() }

    private fun link(e: Element): String? {
        for (l in e.children()) if (l.tagName() == "link") {
            val href = l.attr("href")
            if (href.isNotBlank() && (l.attr("rel").isBlank() || l.attr("rel") == "alternate")) return href.trim()
            if (l.text().isNotBlank()) return l.text().trim()
        }
        val guid = e.children().firstOrNull { it.tagName() == "guid" }?.text()?.trim()
        return guid?.takeIf { it.startsWith("http") }
    }

    private fun image(e: Element, desc: String): String? {
        for (tag in listOf("media:thumbnail", "media:content", "enclosure")) {
            for (m in e.getElementsByTag(tag)) {
                val u = m.attr("url")
                val type = m.attr("type")
                if (u.isNotBlank() && (type.isBlank() || type.startsWith("image"))) return u
            }
        }
        return IMG.find(desc)?.groupValues?.get(1)
    }

    private val IMG = Regex("""<img[^>]+src=["']([^"']+)["']""")

    fun htmlToText(s: String): String =
        if ('<' in s || '&' in s) Jsoup.parse(s).text() else s

    private val RFC = DateTimeFormatter.RFC_1123_DATE_TIME
    private val RFC_ALT = DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm[:ss] zzz", Locale.ENGLISH)

    fun parseDate(s: String): Long? {
        val t = s.trim()
        return runCatching { OffsetDateTime.parse(t).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { ZonedDateTime.parse(t, RFC).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { ZonedDateTime.parse(t, RFC_ALT).toInstant().toEpochMilli() }.getOrNull()
    }
}
