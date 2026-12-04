package app.pocketnews.algo

import app.pocketnews.putIfAbsent

import app.pocketnews.merge

import kotlin.math.max

/**
 * Extractive multi-source summary: every sentence of every source text is scored by
 *  - relevance: similarity to the story centroid (what all sources have in common),
 *  - support: how many *other* sources say something similar (cross-source agreement),
 *  - position: leads of news texts carry the key facts,
 * then sentences are picked greedily with a redundancy penalty (MMR) until the budget is used,
 * and returned in reading order.
 */
object Summarizer {

    data class Input(val sourceId: String, val text: String)

    private class Sent(val text: String, val doc: Int, val pos: Int, val src: String, val v: Vec, val words: Int, val terms: Set<String>) {
        var score = 0.0
        var rel = 0.0
    }

    private val JUNK = Regex(
        "(?i)(©|copyright|foto:|bild:|keystone|getty|reuters/|dpa/|abonn|abo\\b|jetzt lesen|lesen sie|mehr zum thema|newsletter|" +
            "cookies|javascript|registrier|anmelden|melden sie sich|teilen|whatsapp|facebook|twitter|instagram|https?://|www\\.|@|" +
            "dieser artikel|dieser beitrag|zum artikel|zur startseite|alle rechte|werbung|neuesten meldungen|aus dem feuilleton|mehr news|alle news|hier finden sie|klicken sie|berichtet aus|korrespondent|reporterin|reporter |" +
            "abonnez|abonnement|lire aussi|lire la suite|à lire|publicité|inscrivez|iscriviti|abbonati|abbonamento|leggi anche|pubblicità|" +
            "subscribe|sign up|read more|click here|follow us|all rights reserved|advertisement)")

    /** "D er Text" (drop cap split off by the page layout) -> "Der Text" */
    private val DROP_CAP = Regex("(?<=^|[.!?»«\"] )([A-ZÄÖÜ]) ([a-zäöü]{2,})")
    /** an agency credit inside a sentence means a headline was glued to the text ("… Nato-Staaten dpa Die USA …") */
    private val AGENCY = Regex("\\s(dpa|AFP|sda|SDA|Keystone-SDA|AP|Reuters)\\s+[A-ZÄÖÜ]")
    private val EN = setOf("the", "was", "of", "and", "is", "to", "for", "with", "that", "has", "are")
    private fun englishInGerman(s: String): Boolean = s.lowercase().split(Regex("\\W+")).count { it in EN } >= 2

    /** Sentence openers that refer back to an earlier sentence ("Er sagte …", "Dabei …"): weak on their own. */
    private val ANAPHOR = mapOf(
        "de" to Regex("^(Er|Sie|Es|Dies|Diese|Dieser|Dieses|Das|Dabei|Zudem|Auch|Deshalb|Daher|Doch|Aber|Dort|Damit|Danach|Trotzdem|Ausserdem|Außerdem|Seine|Ihre|Ihm|Ihr|Ihn|Denn|So|Hier|Dazu|Darauf|Demnach)\\b"),
        "en" to Regex("^(He|She|It|They|This|That|These|Those|But|And|Also|However|There|His|Her|Their)\\b"),
        "fr" to Regex("^(Il|Elle|Ils|Elles|Cela|Ceci|Ce|Cette|Mais|Ainsi|Aussi|Donc|Par ailleurs|En outre|Son|Sa|Ses|Leur)\\b"),
        "it" to Regex("^(Lui|Lei|Loro|Questo|Questa|Questi|Ma|Inoltre|Anche|Così|Tuttavia|Suo|Sua|Ciò)\\b"),
    )
    /** "Raleigh (North Carolina) – Der …" dateline */
    private val DATELINE = Regex("^[A-ZÄÖÜ][\\p{L} ./()-]{1,40}\\s[–—]\\s(?=[A-ZÄÖÜ])")
    /** short parenthetical: ages "(65)", parties "(SVP)", places "(ZH)" */
    private val PAREN = Regex("\\s\\([^()]{1,25}\\)")

    /** Removes datelines and short parentheticals: the sentence says the same with fewer words. */
    fun compress(s: String): String {
        var t = DATELINE.replace(s, "")
        t = PAREN.replace(t, "")
        return Text.clean(t).replaceFirstChar { it.uppercaseChar() }
    }

    /**
     * @param previous sentences the reader already knows (summary of the same story from an earlier day):
     *   similar sentences are skipped, so the summary says what is new.
     */
    fun summarize(inputs: List<Input>, centroid: Vec, maxSentences: Int = 5, maxWords: Int = 130, previous: List<String> = emptyList()): List<String> {
        val lang = inputs.groupingBy { app.pocketnews.data.Sources.lang(it.sourceId) }.eachCount().maxByOrNull { it.value }?.key ?: "de"
        val anaphor = ANAPHOR[lang] ?: ANAPHOR.getValue("de")
        val raw = ArrayList<Triple<String, Int, Int>>()   // sentence, doc, pos
        for ((d, inp) in inputs.withIndex()) {
            var pos = 0
            for (s0 in Text.sentences(DROP_CAP.replace(inp.text) { it.groupValues[1] + it.groupValues[2] })) {
                val s = s0.trim()
                val wc = ShortTitle.wordCount(s)
                if (wc < 5 || wc > 50 || JUNK.containsMatchIn(s) || AGENCY.containsMatchIn(s) || lang == "de" && englishInGerman(s)) continue
                if (!s.last().let { it == '.' || it == '!' || it == '?' || it == '«' || it == '»' || it == '"' || it == '“' || it == '…' }) continue
                raw += Triple(compress(s), d, pos++)
            }
        }
        if (raw.isEmpty()) return inputs.map { it.text }.filter { it.isNotBlank() }.take(1).map { truncateWords(it, maxWords) }
        val idf = Idf(raw.map { Text.terms(it.first, lang) })
        val sents = raw.map { (s, d, p) -> Sent(s, d, p, inputs[d].sourceId, idf.vec(Text.terms(s, lang)), ShortTitle.wordCount(s), Text.terms(s, lang).toSet()) }
            .distinctBy { Classifier.fold(it.text) }
        val sourceCount = sents.map { it.src }.distinct().size

        for (s in sents) {
            val rel = s.v.dot(centroid)
            s.rel = rel
            val supporters = if (sourceCount <= 1) 0 else sents.filter { it.src != s.src && it.v.dot(s.v) >= 0.28 }.map { it.src }.distinct().size
            val support = if (sourceCount <= 1) 0.0 else supporters.toDouble() / (sourceCount - 1)
            val pos = 1.0 / (1.0 + 0.3 * s.pos)
            s.score = 0.55 * rel + 0.25 * pos + 0.20 * support - (if (anaphor.containsMatchIn(s.text)) 0.12 else 0.0)
        }
        val known = previous.map { p -> Text.terms(p, lang).toSet() }.filter { it.isNotEmpty() }
        val knownVecs = previous.map { idf.vec(Text.terms(it, lang)) }

        val chosen = ArrayList<Sent>()
        var words = 0
        val pool = sents.toMutableList()
        while (pool.isNotEmpty() && chosen.size < maxSentences) {
            var best: Sent? = null
            var bestVal = Double.NEGATIVE_INFINITY
            for (s in pool) {
                if (s.rel < 0.05 && chosen.isNotEmpty()) continue   // nothing to do with the story
                val redundancy = chosen.maxOfOrNull { it.v.dot(s.v) } ?: 0.0
                if (redundancy > 0.4 || chosen.any { overlap(it, s) >= 0.5 }) continue
                if (knownVecs.any { it.dot(s.v) > 0.45 } || known.any { k -> overlapTerms(s.terms, k) >= 0.6 }) continue
                val v = s.score - 0.8 * redundancy
                if (v > bestVal) { bestVal = v; best = s }
            }
            val b = best ?: break
            pool.remove(b)
            if (chosen.isNotEmpty() && words + b.words > maxWords) continue
            chosen += b
            words += b.words
        }
        // best sentence first (the core fact), the rest in reading order
        val lead = chosen.maxByOrNull { it.score } ?: return emptyList()
        return (listOf(lead) + (chosen - lead).sortedWith(compareBy({ it.doc }, { it.pos }))).map { it.text }
    }

    /** Share of the shorter sentence's terms that also occur in the other one. */
    private fun overlap(a: Sent, b: Sent): Double = overlapTerms(a.terms, b.terms)

    private fun overlapTerms(a: Set<String>, b: Set<String>): Double {
        val (x, y) = if (a.size <= b.size) a to b else b to a
        if (x.isEmpty()) return 1.0
        return x.count { it in y }.toDouble() / x.size
    }

    // ---------- numbers & facts ----------

    data class Fact(val text: String, val sources: Int)

    private const val PRE = "(?:[Mm]indestens|[Üü]ber|[Rr]und|[Ff]ast|[Kk]napp|[Mm]ehr als|[Aa]t least|[Mm]ore than|[Aa]bout|[Nn]early|[Aa]u moins|[Pp]rès de|[Pp]lus de|[Aa]lmeno|[Oo]ltre|[Cc]irca)"
    private const val NUMBER = "(\\d{1,3}(?:['’. ,]\\d{3})+(?:[.,]\\d+)?|\\d+(?:[.,]\\d+)?)"
    private const val SCALE = "(Prozent|%|Millionen|Milliarden|Mio\\.|Mrd\\.|percent|per cent|million|millions|billion|billions|pour cent|milliards?|per cento|milioni|miliardi)?"
    /** German nouns are capitalised; in the other languages any word may follow the number. */
    private val NUM = mapOf(
        "de" to Regex("(?<![\\p{L}\\d])($PRE )?$NUMBER\\s?$SCALE\\s?([A-ZÄÖÜ][\\p{L}-]{2,}|Jahre[n]?|Franken|Euro|Dollar)"),
        "x" to Regex("(?<![\\p{L}\\d])($PRE )?$NUMBER\\s?$SCALE\\s?([\\p{L}][\\p{L}-]{2,})"),
    )
    private val SKIP_NOUN = setOf(
        "Uhr", "Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember", "Ausgabe", "Seite", "Folge", "Mal",
        "january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december", "pm", "am",
        "janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre", "heures", "h",
        "gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre", "ore",
        "the", "and", "of", "de", "et", "le", "la", "les", "des", "di", "e", "il", "per", "in", "to", "a", "à",
    )

    /**
     * Numbers with what they count ("1,4 Prozent", "639 Corona-Fälle", "96 Jahren"), preferring numbers
     * reported by several sources. Years (1900-2099) and dates are ignored.
     */
    fun facts(inputs: List<Input>, max: Int = 4): List<Fact> {
        val bySource = HashMap<String, MutableSet<String>>()   // key -> sources
        val surface = HashMap<String, String>()
        for (inp in inputs) for (m in (if (app.pocketnews.data.Sources.lang(inp.sourceId) == "de") NUM.getValue("de") else NUM.getValue("x")).findAll(inp.text)) {
            val num = m.groupValues[2]
            val scale = m.groupValues[3]
            val noun = m.groupValues[4]
            val plain = num.replace("'", "").replace("’", "").replace(".", "").replace(" ", "")
            if (scale.isEmpty() && plain.length == 4 && plain.startsWith("19") || scale.isEmpty() && plain.length == 4 && plain.startsWith("20")) continue
            if (noun in SKIP_NOUN || noun.lowercase() in SKIP_NOUN) continue
            val label = listOf(m.groupValues[1].trim(), num, scale, noun).filter { it.isNotEmpty() }.joinToString(" ")
            val key = num.replace(',', '.') + "|" + scale + "|" + Text.stem(noun.lowercase(), app.pocketnews.data.Sources.lang(inp.sourceId))
            bySource.getOrPut(key) { HashSet() } += inp.sourceId
            surface.putIfAbsent(key, label)
        }
        // only numbers that at least two sources report: single mentions are often side details or parse noise
        return bySource.entries.filter { it.value.size >= 2 || inputs.map { i -> i.sourceId }.distinct().size == 1 }.sortedWith(compareByDescending<Map.Entry<String, MutableSet<String>>> { it.value.size }.thenBy { surface[it.key]!!.length })
            .map { Fact(surface[it.key]!!, it.value.size) }
            .distinctBy { it.text.substringBefore(' ') + it.text.substringAfterLast(' ').take(4) }
            .take(max)
    }

    /** The most characteristic words of a story (original spelling), e.g. for keyword chips. */
    fun keywords(texts: List<String>, centroid: Vec, n: Int = 5, lang: String = "de"): List<String> {
        val surface = HashMap<String, HashMap<String, Int>>()
        for (t in texts) for (m in Regex("[\\p{L}][\\p{L}\\-]+").findAll(t)) {
            val w = m.value
            val lw = w.lowercase()
            if (lw in Text.stop(lang) || w.length < 3) continue
            val st = Text.stem(lw, lang)
            surface.getOrPut(st) { HashMap() }.merge(w, 1, Int::plus)
        }
        return centroid.w.entries.sortedByDescending { it.value }
            .mapNotNull { (t, _) -> surface[t]?.maxByOrNull { it.value }?.key }
            .filter { it.first().isUpperCase() || lang != "de" && it.length >= 5 }
            .distinctBy { it.lowercase() }
            .take(n)
    }

    fun truncateWords(s: String, n: Int): String {
        val w = s.split(' ')
        return if (w.size <= n) s else w.take(max(1, n)).joinToString(" ") + " …"
    }
}
