package app.pocketnews.algo

import app.pocketnews.merge

import app.pocketnews.data.Article
import app.pocketnews.data.Story

/**
 * Worldwide relevance from English media (BBC, NYT, NPR, Al Jazeera, Fox): German and English texts share
 * no vocabulary, but they share names ("Buffett", "Kim Jong Un", "Rubio", "Pentagon"). A story counts as
 * reported abroad when an English article shares at least two names with it, one of them rare.
 */
object GlobalSignal {
    private val CAP = Regex("\\b[A-Z][a-zA-Z'\\-]{2,}\\b")
    private val EN_COMMON = """The This That These Those There Their They Then When What Which Who Why How After Before While Where
        With From Into Over Under About Amid Says Said Will Would Could Should Has Have Had Was Were Are For And But Not New
        More Most Some Many Much One Two Three First Last Year Years Day Days Week Monday Tuesday Wednesday Thursday Friday
        Saturday Sunday January February March April May June July August September October November December
        President Minister Prime Government Police Court People World News Report Live Video Watch Read Here Why""".trim().split(Regex("\\s+")).toSet()

    /** Names that are in almost every world story: they never count as the rare shared name. */
    val GENERIC = setOf("ukraine", "nato", "china", "israel", "gaza", "trump", "usa", "europe", "iran", "russia", "kiew", "kyiv",
        "washington", "moscow", "beijing", "london", "berlin", "white", "house", "donald", "putin", "american", "chinese", "russian", "israeli",
        "league", "premier", "cup", "champions", "super", "final", "open", "grand", "prix", "united", "city", "real", "national", "north", "south", "east", "west")

    /** Names in an English text: capitalised words that are not the first word of a sentence and not common words. */
    fun englishNames(text: String): Set<String> {
        val out = HashSet<String>()
        for (sentence in Text.sentences(text)) {
            for ((i, m) in CAP.findAll(sentence).withIndex()) {
                if (m.range.first == 0 || i == 0 && sentence.substring(0, m.range.first).isBlank()) continue
                val w = m.value.trimEnd('\'', '-').removeSuffix("'s")
                if (w !in EN_COMMON && w.length >= 3) out += Classifier.fold(w)
            }
        }
        return out
    }

    /** Adds [Story.worldwide] and raises [Story.globalScore] by the number of English outlets. */
    fun apply(stories: List<Story>, english: List<Article>): List<Story> {
        if (english.isEmpty()) return stories
        val enDocs = english.map { it to englishNames(it.title + ". " + it.teaser) }
        val df = HashMap<String, Int>().apply { for ((_, n) in enDocs) for (w in n) merge(w, 1, Int::plus) }
        val vocab = df.keys
        return stories.map { s ->
            if (s.articles.all { app.pocketnews.data.Sources.get(it.sourceId)?.lang == "en" }) return@map s
            val words = s.articles.flatMap { Text.words(it.title + " " + it.teaser, app.pocketnews.data.Sources.lang(it.sourceId)) }.map { Classifier.fold(it) }.filter { it in vocab }.toSet()
            if (words.isEmpty()) return@map s
            val outlets = enDocs.filter { (_, names) ->
                val shared = names.intersect(words)
                shared.size >= 2 && shared.any { it !in GENERIC && (df[it] ?: 0) <= 2 }
            }.map { it.first.sourceId }.distinct()
            if (outlets.isEmpty()) s
            else s.copy(worldwide = outlets, globalScore = s.globalScore * (1.0 + 0.35 * outlets.size.coerceAtMost(4)))
        }
    }
}
