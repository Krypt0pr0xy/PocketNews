package app.pocketnews.algo

import app.pocketnews.data.Article
import app.pocketnews.data.Category
import app.pocketnews.data.Category.*
import app.pocketnews.data.Region
import app.pocketnews.data.SourceRegion
import app.pocketnews.data.Sources

/**
 * Topic and region tags from keywords, the feed section, the feed's own category text and the URL path.
 * Keys are folded (ä→a, ß→ss) and lower-case; keys with 5+ letters also match inside compound words
 * ("Zusatzfinanzierung" contains "finanz"), shorter keys must match the word start.
 */
object Classifier {

    private val KEYS: Map<Category, List<String>> = mapOf(
        POLITICS to """bundesrat nationalrat standerat parlament regierung minister prasident kanzler wahl abstimm initiative referendum
            partei svp sp fdp glp grune mitte-partei cdu spd afd ovp fpo demokrat republikan senat kongress diplomat botschaft sanktion
            nato krieg waffenruhe armee militar verteidigung gipfel abkommen verhandl gesetz vorlage politik putin selenskyj trump
            koalition opposition ukraine russland gaza israel hamas iran asyl migration grenze eu-kommission brussel bundestag landtag
            gemeinderat kantonsrat stadtrat volksinitiative""",
        ECONOMY to """wirtschaft konjunktur inflation zins notenbank snb ezb fed borse aktie dax smi nasdaq unternehmen konzern firma
            umsatz gewinn verlust quartal bank ubs credit finanz investor markt handel export import zoll preis lohn arbeitsmarkt
            arbeitslos stellen entlass insolvenz konkurs ubernahme fusion milliard million franken euro dollar steuer budget haushalt
            immobili miete mieten wohnung energiepreis olpreis detailhandel migros coop nestle novartis roche""",
        SCIENCE to """forsch wissenschaft studie universitat eth epfl physik chemie biolog astronom weltraum nasa esa rakete mars mond
            planet galaxie teleskop archaolog fossil dinosaur evolution genetik molekul experiment labor entdeck""",
        TECH to """technolog digital internet software app smartphone iphone apple google microsoft meta openai chatgpt ki kunstlich
            algorithm computer chip halbleiter nvidia hacker cyber datenschutz daten roboter elektroauto tesla start-up startup netzwerk""",
        HEALTH to """gesundheit spital klinik arzt arztin medizin patient krank virus pandemie impf krebs therapie medikament pharma
            pflege psych sucht drogen ernahrung herz demenz alzheimer krankenkasse pramie""",
        CLIMATE to """klima umwelt co2 emission erwarm hitze durre uberschwemm unwetter sturm gletscher wetter schnee lawine energie
            solar wind atom kernkraft biodiversitat artensterben natur wald tier wolf""",
        CRIME to """polizei gericht urteil prozess anklage staatsanwalt verhaft festnahm mord totung tot getotet schuss schusse messer
            raub diebstahl betrug gefangnis haft strafbefehl ermittl verdacht unfall brand feuer""",
        SOCIETY to """gesellschaft schule bildung familie kinder jugend frauen gleichstellung religion kirche rente ahv pension sozial
            armut wohnen verkehr sbb bahn zug flughafen tourismus bevolker""",
        CULTURE to """kultur film kino musik konzert album sanger sangerin kunst ausstellung museum theater oper buch roman autor
            literatur festival serie netflix schauspiel""",
        SPORT to """sport fussball fifa uefa nati super-league champions-league tor trainer spieler eishockey hockey nhl ski
            weltcup tennis federer formel olympia wm em-final meisterschaft rennen sieg niederlage liga match""",
    ).mapValues { (_, v) -> v.trim().split(Regex("\\s+")) }

    private val PATH_HINTS = listOf(
        "/politik" to POLITICS, "/schweiz/politik" to POLITICS, "/wirtschaft" to ECONOMY, "/finanz" to ECONOMY, "/boerse" to ECONOMY,
        "/wissen" to SCIENCE, "/wissenschaft" to SCIENCE, "/digital" to TECH, "/technik" to TECH, "/netzwelt" to TECH,
        "/gesundheit" to HEALTH, "/klima" to CLIMATE, "/umwelt" to CLIMATE, "/sport" to SPORT, "/kultur" to CULTURE,
        "/panorama" to PANORAMA, "/vermischtes" to PANORAMA, "/leben" to SOCIETY, "/gesellschaft" to SOCIETY, "/blaulicht" to CRIME,
    )

    fun fold(s: String) = s.lowercase().replace("ä", "a").replace("ö", "o").replace("ü", "u").replace("ß", "ss").replace("é", "e").replace("è", "e")

    /** Category scores of one article. */
    fun scores(a: Article): Map<Category, Double> {
        val s = HashMap<Category, Double>()
        val title = Text.words(a.title).map(::fold)
        val teaser = Text.words(a.teaser).map(::fold)
        for ((cat, keys) in KEYS) {
            var v = 0.0
            for (w in title) if (keys.any { matches(w, it) }) v += 2.0
            for (w in teaser) if (keys.any { matches(w, it) }) v += 1.0
            if (v > 0) s[cat] = v
        }
        a.hint?.let { s.merge(it, 4.0, Double::plus) }
        a.feedCategory?.let { fc -> categoryOfText(fc)?.let { s.merge(it, 3.0, Double::plus) } }
        val path = runCatching { java.net.URI(a.url).path.lowercase() }.getOrDefault("")
        for ((p, c) in PATH_HINTS) if (path.contains(p)) { s.merge(c, 3.0, Double::plus); break }
        return s
    }

    private fun matches(w: String, key: String) = when {
        key.length >= 5 -> w.contains(key)
        key.length <= 3 -> w == key
        else -> w.startsWith(key) && w.length <= key.length + 3
    }

    fun categoryOfText(t: String): Category? {
        val f = fold(t)
        return when {
            "politik" in f || "ausland" in f || "international" in f -> POLITICS
            "wirtschaft" in f || "finanz" in f || "geld" in f || "borse" in f -> ECONOMY
            "wissen" in f || "science" in f -> SCIENCE
            "digital" in f || "tech" in f -> TECH
            "gesundheit" in f || "health" in f -> HEALTH
            "klima" in f || "umwelt" in f -> CLIMATE
            "sport" in f || "fussball" in f -> SPORT
            "kultur" in f || "musik" in f || "film" in f -> CULTURE
            "panorama" in f || "vermischt" in f || "people" in f -> PANORAMA
            else -> null
        }
    }

    fun category(articles: List<Article>): Category {
        val total = HashMap<Category, Double>()
        for (a in articles) for ((c, v) in scores(a)) total.merge(c, v, Double::plus)
        val best = total.maxByOrNull { it.value } ?: return PANORAMA
        return if (best.value >= 2.0) best.key else PANORAMA
    }

    // ---- region ----
    private val SWISS = """schweiz schweizer schweizerin eidgenoss bundesrat nationalrat standerat bundesbern svp fdp glp sbb ahv snb ubs
        zurich zurcher bern berner basel basler luzern luzerner genf genfer lausanne waadt st.gallen aargau thurgau graubund wallis tessin
        solothurn schwyz zug zuger winterthur biel freiburg neuenburg jura glarus uri obwalden nidwalden appenzell schaffhaus
        kanton kantons kantonal gemeinde franken""".trim().split(Regex("\\s+"))
    private val FOREIGN = """usa us amerika amerikan trump biden vance rubio washington russland russisch putin moskau kreml ukrain kiew kyjiw selenskyj
        china chinesisch peking xi japan korea nordkorea sudkorea indien pakistan israel israelisch gaza hamas hisbollah iran syrien libanon
        turkei erdogan deutschland deutsch berlin merz bundestag frankreich franzosisch paris macron italien rom meloni grossbritannien britisch
        london spanien madrid polen ungarn orban osterreich wien eu nato uno afrika brasilien mexiko kanada australien venezuela argentinien
        pentagon hollywood new-york kalifornien europa europaisch international weltweit global""".trim().split(Regex("\\s+"))
    private val WORLD_PATH = listOf("/international", "/ausland", "/welt", "/world")
    private val CH_PATH = listOf("/schweiz", "/regional", "/zuerich", "/zurich", "/bern", "/basel", "/luzern", "/region")

    fun regionVote(a: Article): Double {   // > 0 Switzerland, < 0 world
        a.regionHint?.let { return if (it == Region.CH) 3.0 else -3.0 }
        val path = runCatching { java.net.URI(a.url).path.lowercase() }.getOrDefault("")
        if (WORLD_PATH.any { path.startsWith(it) || path.contains("$it/") }) return -2.0
        if (CH_PATH.any { path.startsWith(it) }) return 2.0
        val words = (Text.words(a.title) + Text.words(a.teaser)).map(::fold)
        val swiss = words.count { w -> SWISS.any { w == it || (it.length >= 6 && w.startsWith(it)) } }
        val foreign = words.count { w -> FOREIGN.any { w == it || (it.length >= 5 && w.startsWith(it)) } }
        val src = Sources.get(a.sourceId)?.region
        return when {
            swiss > foreign -> 1.0 + swiss.coerceAtMost(3)
            foreign > 0 -> -1.0 - foreign.coerceAtMost(3) + swiss
            src == SourceRegion.CH -> 0.3   // Swiss source, nothing foreign in the text: Swiss news
            else -> -1.0
        }
    }

    fun region(articles: List<Article>): Region = if (articles.sumOf { regionVote(it) } > 0) Region.CH else Region.WORLD
}
