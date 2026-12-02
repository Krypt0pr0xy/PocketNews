package app.pocketnews.data

import app.pocketnews.algo.Text
import org.json.JSONObject
import java.io.File

/**
 * Keyword alerts: a story matches a keyword when its titles or teasers contain every word of the keyword
 * as a word part, ignoring case and accents ("natur" finds "Naturschutzgebiet", "Klima Gipfel" needs both).
 */
object Alerts {
    /** Normalised keyword list from user input: trimmed, at least 3 letters, no duplicates, max. 20. */
    fun clean(words: List<String>): List<String> =
        words.map { it.trim().replace(Regex("\\s+"), " ") }.filter { it.count(Char::isLetterOrDigit) >= 3 }.distinctBy { Text.fold(it) }.take(20)

    private fun haystack(s: Story) = Text.fold(s.articles.joinToString(" ") { it.title + " " + it.teaser })

    fun matches(s: Story, keyword: String): Boolean {
        val h = haystack(s)
        return Text.fold(keyword).split(' ').filter { it.isNotEmpty() }.all { it in h }
    }

    /** Keywords a story matches (for the bell tag in the list). */
    fun matching(s: Story, keywords: List<String>): List<String> {
        if (keywords.isEmpty()) return emptyList()
        val h = haystack(s)
        return keywords.filter { k -> Text.fold(k).split(' ').filter { it.isNotEmpty() }.all { it in h } }
    }

    /** New hits per keyword: stories not reported before (by story id and by article URL, as clusters change). */
    fun newHits(stories: List<Story>, keywords: List<String>, seen: Set<String>): Map<String, List<Story>> {
        val out = LinkedHashMap<String, List<Story>>()
        for (k in keywords) {
            val hits = stories.filter { s -> matches(s, k) && s.id !in seen && s.articles.none { it.url in seen } }
            if (hits.isNotEmpty()) out[k] = hits
        }
        return out
    }

    /** Ids and URLs already notified (7 days), so a story is reported once. */
    class Seen(dir: File) {
        private val f = File(dir, "alerts_seen.json")

        fun load(now: Long = System.currentTimeMillis()): Set<String> = runCatching {
            val o = JSONObject(f.readText())
            o.keys().asSequence().filter { now - o.getLong(it) < 7 * 86_400_000L }.toSet()
        }.getOrElse { emptySet() }

        fun add(keys: Collection<String>, now: Long = System.currentTimeMillis()) {
            val o = runCatching { JSONObject(f.readText()) }.getOrElse { JSONObject() }
            for (k in o.keys().asSequence().toList()) if (now - o.getLong(k) >= 7 * 86_400_000L) o.remove(k)
            for (k in keys) o.put(k, now)
            f.writeText(o.toString())
        }
    }
}
