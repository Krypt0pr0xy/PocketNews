package app.pocketnews.algo

/** Text helpers for German (and some English) news text: cleaning, tokens, light stemming, sentences. */
object Text {

    private val WS = Regex("\\s+")
    fun clean(s: String): String = WS.replace(s.replace(' ', ' ').replace("​", ""), " ").trim()

    val STOP: Set<String> = """
        der die das den dem des ein eine einer eines einem einen und oder aber doch sondern denn als wie wenn weil dass ob
        ich du er sie es wir ihr mich dich sich uns euch ihm ihn ihnen mein dein sein ihr unser euer seine seiner seinen seinem
        ihre ihrer ihren ihrem unsere dieser diese dieses diesen diesem jener jene jenes welche welcher welches man
        in im an am auf aus bei mit nach von vom zu zum zur über unter vor hinter neben zwischen durch für gegen ohne um bis seit ab
        ist sind war waren wird werden wurde wurden worden sein bin bist hat haben hatte hatten habe kann können konnte konnten
        muss müssen musste soll sollen sollte will wollen wollte darf dürfen mag möchte möchten gibt geht gab
        nicht kein keine keinen keiner keinem nur noch schon auch sehr mehr weniger viel viele vielen immer wieder jetzt heute gestern morgen
        hier dort da dann so nun mal etwa rund fast bereits erst nochmals sowie bzw ca zb usw etc beim ins aufs übers
        was wer wo wann warum wieso weshalb welche wie alle allen alles andere anderen anderer ander jeder jede jedes jeden
        neue neuen neuer neues neu ersten erste erster zwei drei vier fünf sechs sieben acht neun zehn prozent jahr jahre jahren
        uhr tag tage tagen woche wochen monat monaten mittwoch montag dienstag donnerstag freitag samstag sonntag
        sagt sagte sagen laut soll sei seien wäre würde würden könnte könnten hätte hätten gegenüber sowohl weder
        mehrere einige wenig ganz gut groß große großen grosse grossen gross lang lange zudem jedoch damit dabei dafür dagegen darauf darüber
        live ticker liveticker news video podcast newsletter kommentar analyse interview update
        the a an and or of to in on for with at by from is are was were be been has have had it its this that as but not
        after over new says said will would could more than about into who what how why
    """.trim().split(WS).toSet()

    private val WORD = Regex("[\\p{L}\\p{Nd}][\\p{L}\\p{Nd}\\-]*")

    /** Lower-case word tokens (original order), without stop words. Hyphenated words are also split. */
    fun words(s: String): List<String> {
        val out = ArrayList<String>()
        for (m in WORD.findAll(s.lowercase())) {
            val w = m.value.trim('-')
            val parts = if ('-' in w) w.split('-').filter { it.isNotEmpty() } + w.replace("-", "") else listOf(w)
            for (p in parts) if (p.length >= 2 && p !in STOP && !p.all { it.isDigit() }) out += p
        }
        return out
    }

    /** Light German stemmer: folds umlauts/ß and strips common inflection endings. */
    fun stem(w: String): String {
        var s = w.replace("ä", "a").replace("ö", "o").replace("ü", "u").replace("ß", "ss")
            .replace("é", "e").replace("è", "e").replace("à", "a")
        for (suf in SUFFIXES) {
            if (s.length - suf.length >= 4 && s.endsWith(suf)) { s = s.dropLast(suf.length); break }
        }
        return CANON[s] ?: s
    }

    /** Spelling variants and synonyms that mean the same in news ("Kyjiw" = "Kiew", "gestorben" = "tot"). */
    private val CANON = mapOf(
        "kyjiw" to "kiew", "kyiv" to "kiew", "kiev" to "kiew", "odesa" to "odessa", "charkiw" to "charkow",
        "gestorb" to "tod", "verstorb" to "tod", "stirbt" to "tod", "starb" to "tod", "tot" to "tod", "todes" to "tod",
        "us" to "usa", "amerikan" to "usa", "vereinigt" to "usa",
        "nato" to "nato", "russisch" to "russland", "russ" to "russland", "ukrainisch" to "ukrain", "ukrain" to "ukrain",
        "chinesisch" to "china", "israelisch" to "israel", "schweizerisch" to "schweiz", "schweiz" to "schweiz",
    )
    private val SUFFIXES = listOf("innen", "ungen", "erin", "ern", "ens", "em", "en", "er", "es", "in", "e", "s", "n")

    /** Stemmed tokens. */
    fun terms(s: String): List<String> = words(s).map { stem(it) }.filter { it.length >= 2 && it !in STOP }

    private val ABBREV = setOf("z", "b", "dr", "nr", "u", "a", "bzw", "ca", "st", "prof", "etc", "vgl", "inkl", "evtl", "mio", "mrd", "jh", "usw", "bspw", "sog", "ggf", "mr", "mrs", "ms", "jr", "co", "abs", "art", "fr", "chf", "us", "s", "d", "h", "i", "v", "chr")

    /** Splits text into sentences; keeps abbreviations ("z. B.", "Dr.") and ordinal dates ("2. Dezember") together. */
    fun sentences(text: String): List<String> {
        val t = clean(text)
        val out = ArrayList<String>()
        var start = 0
        var i = 0
        while (i < t.length) {
            val c = t[i]
            if ((c == '.' || c == '!' || c == '?' || c == '…') && i + 1 < t.length) {
                var j = i + 1
                while (j < t.length && (t[j] == '»' || t[j] == '«' || t[j] == '"' || t[j] == '“' || t[j] == '”' || t[j] == ')' || t[j] == '\'')) j++
                if (j < t.length && t[j] == ' ' && j + 1 < t.length) {
                    val next = t[j + 1]
                    val prevWord = t.substring(start, i).takeLastWhile { it.isLetterOrDigit() }
                    val isAbbrev = c == '.' && (prevWord.lowercase() in ABBREV || (prevWord.length == 1 && prevWord[0].isLetter()) || prevWord.all { it.isDigit() } && prevWord.isNotEmpty())
                    if (!isAbbrev && (next.isUpperCase() || next == '«' || next == '»' || next == '"' || next == '„' || next == '“' || next.isDigit())) {
                        out += t.substring(start, j).trim()
                        start = j + 1
                        i = j
                    }
                }
            }
            i++
        }
        if (start < t.length) out += t.substring(start).trim()
        return out.filter { it.isNotBlank() }
    }
}
