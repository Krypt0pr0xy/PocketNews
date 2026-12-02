package app.pocketnews.algo

/** Text helpers for German, English, French and Italian news text: cleaning, tokens, light stemming, sentences. */
object Text {

    private val WS = Regex("\\s+")
    fun clean(s: String): String = WS.replace(s.replace(' ', ' ').replace("​", ""), " ").trim()

    private fun set(s: String) = s.trim().split(WS).toSet()

    private val STOP_DE = set("""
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
    """)
    private val STOP_EN = set("""
        the a an and or of to in on for with at by from is are was were be been being has have had it its this that these those as but not
        after over new says said say will would could should may might more most than about into who what how why when where which
        he she they them his her their we our you your i me my us up out off down than then there here also just one two three
        first last year years day days week today yesterday monday tuesday wednesday thursday friday saturday sunday live news video
        update updates watch read latest report reports amid per can cannot no yes all any some many much very
    """)
    private val STOP_FR = set("""
        le la les un une des du de d l et ou mais donc or ni car que qui quoi dont où ce cet cette ces son sa ses leur leurs
        il elle ils elles on nous vous je tu me te se lui y en au aux dans sur sous par pour avec sans chez entre vers depuis pendant
        est sont était étaient sera seront a ont avait avaient été être avoir fait faire peut peuvent doit doivent
        ne pas plus moins très tout tous toute toutes aussi encore déjà bien comme si quand selon après avant contre
        nouveau nouvelle nouveaux un deux trois année ans an jour jours semaine aujourd hui hier lundi mardi mercredi jeudi vendredi samedi dimanche
        direct vidéo info infos newsletter podcast analyse entretien
    """)
    private val STOP_IT = set("""
        il lo la i gli le un uno una di a da in con su per tra fra e ed o ma però anche che chi cui non più meno molto
        del dello della dei degli delle al allo alla ai agli alle dal dallo dalla dai dagli dalle nel nello nella nei negli nelle
        sul sullo sulla sui sugli sulle è sono era erano sarà saranno ha hanno aveva avevano stato stata stati essere avere fa fare
        può possono deve devono questo questa questi queste quello quella quelli quelle suo sua suoi sue loro lui lei noi voi io
        come quando dove perché se già ancora dopo prima contro secondo oggi ieri anno anni giorno giorni settimana
        lunedì martedì mercoledì giovedì venerdì sabato domenica nuovo nuova nuovi due tre diretta video news podcast
    """)
    private val STOPS = mapOf("de" to STOP_DE, "en" to STOP_EN, "fr" to STOP_FR, "it" to STOP_IT)

    /** Stop words of [lang] (German is the default). */
    fun stop(lang: String = "de"): Set<String> = STOPS[lang] ?: STOP_DE
    val STOP: Set<String> get() = STOP_DE

    private val WORD = Regex("[\\p{L}\\p{Nd}][\\p{L}\\p{Nd}\\-’']*")

    /** Lower-case word tokens (original order), without stop words. Hyphenated words are also split. */
    fun words(s: String, lang: String = "de"): List<String> {
        val stop = stop(lang)
        val out = ArrayList<String>()
        for (m in WORD.findAll(s.lowercase())) {
            var w = m.value.trim('-', '’', '\'')
            // French/Italian elision: l’armée, dell'Italia -> armée, italia
            if (lang == "fr" || lang == "it") w = w.substringAfterLast('’').substringAfterLast('\'')
            if (lang == "en") w = w.removeSuffix("’s").removeSuffix("'s")
            val parts = if ('-' in w) w.split('-').filter { it.isNotEmpty() } + w.replace("-", "") else listOf(w)
            for (p in parts) if (p.length >= 2 && p !in stop && !p.all { it.isDigit() }) out += p
        }
        return out
    }

    private val MARKS = Regex("\\p{M}+")
    /** Lower case without accents/umlauts (ä -> a, é -> e, ß -> ss). */
    fun fold(w: String): String = MARKS.replace(java.text.Normalizer.normalize(w.lowercase().replace("ß", "ss"), java.text.Normalizer.Form.NFD), "")

    /** Light stemmer per language: folds accents and strips common inflection endings. */
    fun stem(w: String, lang: String = "de"): String {
        var s = fold(w)
        val suffixes = when (lang) { "en" -> SUF_EN; "fr" -> SUF_FR; "it" -> SUF_IT; else -> SUF_DE }
        if (lang == "en" && s.length > 5 && s.endsWith("ies")) s = s.dropLast(3) + "y"
        else for (suf in suffixes) {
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
        // English, French, Italian
        "died" to "tod", "dead" to "tod", "death" to "tod", "mort" to "tod", "morte" to "tod", "deced" to "tod", "decede" to "tod", "decesso" to "tod", "muore" to "tod",
        "russia" to "russland", "russian" to "russland", "russie" to "russland", "russo" to "russland", "ukraine" to "ukrain", "ukrainian" to "ukrain", "ucrain" to "ukrain",
        "suisse" to "schweiz", "svizzer" to "schweiz", "svizzera" to "schweiz", "swiss" to "schweiz", "switzerland" to "schweiz",
    )
    private val SUF_DE = listOf("innen", "ungen", "erin", "ern", "ens", "em", "en", "er", "es", "in", "e", "s", "n")
    private val SUF_EN = listOf("ing", "ed", "es", "s")
    private val SUF_FR = listOf("ements", "ement", "ations", "ation", "euses", "euse", "eurs", "eur", "ments", "ment", "es", "s", "e", "x")
    private val SUF_IT = listOf("zioni", "zione", "menti", "mento", "ismo", "iste", "isti", "ista", "are", "ere", "ire", "ato", "ata", "ati", "ate", "i", "e", "o", "a")

    /** Stemmed tokens. */
    fun terms(s: String, lang: String = "de"): List<String> = words(s, lang).map { stem(it, lang) }.filter { it.length >= 2 && it !in stop(lang) }

    private val ABBREV = setOf("z", "b", "dr", "nr", "u", "a", "bzw", "mme", "mm", "m", "sig", "dott", "ing", "avv", "on", "st", "vs", "gen", "gov", "sen", "rep", "inc", "ltd", "corp", "no", "cf", "ca", "st", "prof", "etc", "vgl", "inkl", "evtl", "mio", "mrd", "jh", "usw", "bspw", "sog", "ggf", "mr", "mrs", "ms", "jr", "co", "abs", "art", "fr", "chf", "us", "s", "d", "h", "i", "v", "chr")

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
