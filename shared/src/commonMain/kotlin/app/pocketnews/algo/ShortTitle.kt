package app.pocketnews.algo

/**
 * Picks a short title (a few words) for a story from the headlines of its articles:
 * headlines are split into kicker and main part ("Tod von US-Investor – Der Mythos Buffett",
 * "Marktbericht: DAX schliesst im Plus"), every part is a candidate, and the candidate that is
 * short and close to the story's centroid (its common content) wins.
 */
object ShortTitle {
    const val IDEAL_WORDS = 6
    const val MAX_WORDS = 9

    private val SPLIT = Regex("\\s+[–—|]\\s+|:\\s+|\\s+-\\s+")
    private val QUOTED_KICKER = Regex("^[«»\"„“].{1,40}[«»\"“”]$")

    fun candidates(title: String): List<String> {
        val t = Text.clean(title)
        val parts = SPLIT.split(t).map { it.trim() }.filter { it.isNotEmpty() }
        val out = LinkedHashSet<String>()
        out += t
        if (parts.size > 1) {
            for (p in parts) if (!QUOTED_KICKER.matches(p) && wordCount(p) >= 2) out += p
            out += parts.drop(1).joinToString(" – ")
        }
        // a part starting lower-case is a fragment ("doch Finma warnt …"), not a title
        return out.map { tidy(it) }.filter { it.isNotEmpty() && (it == tidy(t) || !it.first().isLowerCase()) }
    }

    fun of(titles: List<String>, centroid: Vec, lang: String = "de"): String {
        var best = ""
        var bestScore = Double.NEGATIVE_INFINITY
        for ((i, t) in titles.withIndex()) for (c in candidates(t)) {
            val words = wordCount(c)
            val terms = Text.terms(c, lang)
            if (terms.isEmpty()) continue
            val tv = Vec.normalised(terms.groupingBy { it }.eachCount().mapValues { it.value.toDouble() })
            val sim = tv.dot(centroid)
            val lenPenalty = when {
                words < 3 -> 0.1 * (3 - words)
                words <= IDEAL_WORDS -> 0.0
                words <= MAX_WORDS -> 0.04 * (words - IDEAL_WORDS)
                else -> 0.12 + 0.06 * (words - MAX_WORDS)
            }
            val questionPenalty = if (c.endsWith("?")) 0.05 else 0.0
            val s = sim - lenPenalty - questionPenalty - 0.01 * i
            if (s > bestScore) { bestScore = s; best = c }
        }
        if (best.isEmpty()) best = tidy(titles.firstOrNull() ?: "")
        return shorten(best)
    }

    /** Shortens a too long title at a clause boundary, never in the middle of a phrase without marking it. */
    fun shorten(t: String): String {
        if (wordCount(t) <= MAX_WORDS) return t
        val clause = Regex(",\\s+|\\s+–\\s+|;\\s+").split(t).first()
        // "Kicker: A, B, C …" -> the kicker says more than "Kicker: A"
        val colon = clause.indexOf(": ")
        if (colon > 0 && wordCount(clause.substring(colon + 2)) < 3 && wordCount(clause.substring(0, colon)) >= 2) return clause.substring(0, colon)
        if (wordCount(clause) in 3..MAX_WORDS) return clause
        val words = t.split(' ')
        return words.take(MAX_WORDS).joinToString(" ").trimEnd(',', ';', ':', '–', '-') + " …"
    }

    private fun tidy(s: String) = s.trim().trim('–', '-', ':', '|', ' ').let { Text.clean(it) }
    fun wordCount(s: String) = s.split(' ').count { w -> w.any { it.isLetterOrDigit() } }
}
