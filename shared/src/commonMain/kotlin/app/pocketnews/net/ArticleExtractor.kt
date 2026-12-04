package app.pocketnews.net

import app.pocketnews.merge

import app.pocketnews.algo.Text
import app.pocketnews.json.JSONArray
import app.pocketnews.json.JSONObject
import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.nodes.Element

/**
 * Extracts the main text of a news article page:
 *  1. schema.org JSON-LD `articleBody` (SRF, 20 Minuten, many CMS),
 *  2. otherwise the container with the most paragraph text ("readability light").
 * Paywalled pages usually only give the lead; the summary then also uses the feed teasers.
 */
object ArticleExtractor {

    fun extract(html: String, url: String = ""): String {
        val doc = Ksoup.parse(html = html, baseUri = url)
        val ld = fromJsonLd(doc)
        if (ld != null && ld.length >= 300) return Text.clean(FeedParser.htmlToText(ld))
        val body = fromParagraphs(doc)
        return if (ld != null && ld.length > body.length) Text.clean(FeedParser.htmlToText(ld)) else body
    }

    private fun fromJsonLd(doc: Document): String? {
        var best: String? = null
        for (s in doc.select("script[type=application/ld+json]")) {
            val json = s.data().trim()
            if ("articleBody" !in json) continue
            val v = runCatching { if (json.startsWith("[")) JSONArray(json) else JSONObject(json) }.getOrNull() ?: continue
            val found = findBody(v)
            if (found != null && found.length > (best?.length ?: 0)) best = found
        }
        return best
    }

    private fun findBody(v: Any?): String? = when (v) {
        is JSONObject -> v.optString("articleBody").takeIf { it.isNotBlank() }
            ?: v.keys().asSequence().firstNotNullOfOrNull { findBody(v.opt(it)) }
        is JSONArray -> (0 until v.length()).firstNotNullOfOrNull { findBody(v.opt(it)) }
        else -> null
    }

    private const val BOILER = "script, style, noscript, nav, aside, footer, header, form, figure, figcaption, iframe, button, svg, " +
        "[class*=teaser], [class*=related], [class*=newsletter], [class*=comment], [class*=share], [class*=social], [class*=paywall], " +
        "[class*=advert], [class*=banner], [class*=footer], [class*=navigation], [id*=comment], [aria-hidden=true]"

    private fun fromParagraphs(doc: Document): String {
        doc.select(BOILER).remove()
        val scores = HashMap<Element, Int>()
        for (p in doc.select("p")) {
            val t = p.text()
            if (t.length < 60) continue
            val linkText = p.select("a").sumOf { it.text().length }
            if (linkText > t.length / 2) continue
            val parent = p.parent() ?: continue
            scores.merge(parent, t.length, Int::plus)
            parent.parent()?.let { scores.merge(it, t.length / 2, Int::plus) }
        }
        val best = scores.maxByOrNull { it.value }?.key ?: return ""
        val paras = best.select("p").map { it.text().trim() }.filter { it.length >= 40 }
        return Text.clean(paras.distinct().joinToString("\n\n"))
    }
}
