package app.pocketnews.algo

import app.pocketnews.data.Article
import app.pocketnews.data.Category
import app.pocketnews.data.Category.*
import app.pocketnews.data.Region
import app.pocketnews.data.Country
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
            gemeinderat kantonsrat stadtrat volksinitiative
            gouvernement ministre president election vote parti assemblee senat diplomat sanction guerre armee militaire sommet accord loi politique governo ministro presidente elezioni voto partito parlamento senato guerra esercito vertice accordo legge politica government minister president election vote party parliament senate congress war army military summit treaty law politics sanctions ceasefire""",
        ECONOMY to """wirtschaft konjunktur inflation zins notenbank snb ezb fed borse aktie dax smi nasdaq unternehmen konzern firma
            umsatz gewinn verlust quartal bank ubs credit finanz investor markt handel export import zoll preis lohn arbeitsmarkt
            arbeitslos stellen entlass insolvenz konkurs ubernahme fusion milliard million franken euro dollar steuer budget haushalt
            immobili miete mieten wohnung energiepreis olpreis detailhandel migros coop nestle novartis roche
            economie inflation banque entreprise bourse croissance chomage emploi impot budget prix salaire commerce economia inflazione banca impresa azienda borsa crescita disoccupazione lavoro tasse bilancio prezzi stipendi commercio economy inflation bank company stocks market growth unemployment jobs tax budget prices wages trade tariff""",
        SCIENCE to """forsch wissenschaft studie universitat eth epfl physik chemie biolog astronom weltraum nasa esa rakete mars mond
            planet galaxie teleskop archaolog fossil dinosaur evolution genetik molekul experiment labor entdeck
            science recherche etude universite chercheur espace scienza ricerca studio universita ricercatori spazio research study university scientists space astronom""",
        TECH to """technolog digital internet software app smartphone iphone apple google microsoft meta openai chatgpt ki kunstlich
            algorithm computer chip halbleiter nvidia hacker cyber datenschutz daten roboter elektroauto tesla start-up startup netzwerk
            technologie numerique intelligence logiciel tecnologia digitale intelligenza technology software artificial cyber""",
        HEALTH to """gesundheit spital klinik arzt arztin medizin patient krank virus pandemie impf krebs therapie medikament pharma
            pflege psych sucht drogen ernahrung herz demenz alzheimer krankenkasse pramie
            sante hopital medecin malade vaccin cancer salute ospedale medico malattia vaccino health hospital doctor patients disease vaccine""",
        CLIMATE to """klima umwelt co2 emission erwarm hitze durre uberschwemm unwetter sturm gletscher wetter schnee lawine energie
            solar wind atom kernkraft biodiversitat artensterben natur wald tier wolf
            climat environnement rechauffement inondation tempete ambiente clima riscaldamento alluvione tempesta climate environment warming flood storm wildfire emissions""",
        CRIME to """polizei gericht urteil prozess anklage staatsanwalt verhaft festnahm mord totung tot getotet schuss schusse messer
            raub diebstahl betrug gefangnis haft strafbefehl ermittl verdacht unfall brand feuer
            police tribunal proces condamne meurtre arrete enquete polizia tribunale processo condannato omicidio arrestato indagine police court trial sentenced murder arrested investigation shooting""",
        SOCIETY to """gesellschaft schule bildung familie kinder jugend frauen gleichstellung religion kirche rente ahv pension sozial
            armut wohnen verkehr sbb bahn zug flughafen tourismus bevolker
            societe ecole famille enfants femmes religion retraite societa scuola famiglia bambini donne pensioni society school family children women religion pension""",
        CULTURE to """kultur film kino musik konzert album sanger sangerin kunst ausstellung museum theater oper buch roman autor
            literatur festival serie netflix schauspiel
            culture cinema musique concert livre exposition cultura cinema musica concerto libro mostra culture film music concert book exhibition festival""",
        SPORT to """sport fussball fifa uefa nati super-league champions-league tor trainer spieler eishockey hockey nhl ski
            weltcup tennis federer formel olympia wm em-final meisterschaft rennen sieg niederlage liga match
            sport football match championnat calcio partita campionato football soccer match championship league olympics tennis""",
    ).mapValues { (_, v) -> v.trim().split(Regex("\\s+")) }

    private val PATH_HINTS = listOf(
        "/politik" to POLITICS, "/schweiz/politik" to POLITICS, "/wirtschaft" to ECONOMY, "/finanz" to ECONOMY, "/boerse" to ECONOMY,
        "/wissen" to SCIENCE, "/wissenschaft" to SCIENCE, "/digital" to TECH, "/technik" to TECH, "/netzwelt" to TECH,
        "/gesundheit" to HEALTH, "/klima" to CLIMATE, "/umwelt" to CLIMATE, "/sport" to SPORT, "/kultur" to CULTURE,
        "/panorama" to PANORAMA, "/vermischtes" to PANORAMA, "/leben" to SOCIETY, "/gesellschaft" to SOCIETY, "/blaulicht" to CRIME,
        "/politique" to POLITICS, "/economie" to ECONOMY, "/sciences" to SCIENCE, "/sante" to HEALTH, "/culture" to CULTURE,
        "/planete" to CLIMATE, "/faits-divers" to CRIME, "/societe" to SOCIETY, "/politica" to POLITICS, "/economia" to ECONOMY,
        "/scienza" to SCIENCE, "/salute" to HEALTH, "/cultura" to CULTURE, "/cronaca" to CRIME, "/ambiente" to CLIMATE,
        "/politics" to POLITICS, "/business" to ECONOMY, "/money" to ECONOMY, "/science" to SCIENCE, "/health" to HEALTH,
        "/technology" to TECH, "/tech" to TECH, "/environment" to CLIMATE, "/climate" to CLIMATE, "/crime" to CRIME, "/entertainment" to CULTURE,
    )

    fun fold(s: String) = Text.fold(s)

    /** Category scores of one article. */
    fun scores(a: Article): Map<Category, Double> {
        val s = HashMap<Category, Double>()
        val lang = Sources.lang(a.sourceId)
        val title = Text.words(a.title, lang).map(::fold)
        val teaser = Text.words(a.teaser, lang).map(::fold)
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
            "politi" in f || "ausland" in f || "international" in f || "monde" in f || "esteri" in f || "world" in f -> POLITICS
            "wirtschaft" in f || "finanz" in f || "geld" in f || "borse" in f || "econom" in f || "business" in f || "money" in f -> ECONOMY
            "wissen" in f || "scien" in f || "scienz" in f -> SCIENCE
            "digital" in f || "tech" in f -> TECH
            "gesundheit" in f || "health" in f || "sante" in f || "salute" in f -> HEALTH
            "klima" in f || "umwelt" in f || "climat" in f || "environment" in f || "ambiente" in f -> CLIMATE
            "sport" in f || "fussball" in f || "calcio" in f || "football" in f -> SPORT
            "kultur" in f || "musik" in f || "film" in f || "cultur" in f || "cinema" in f -> CULTURE
            "panorama" in f || "vermischt" in f || "people" in f || "cronaca" in f -> PANORAMA
            else -> null
        }
    }

    fun category(articles: List<Article>): Category {
        val total = HashMap<Category, Double>()
        for (a in articles) for ((c, v) in scores(a)) total.merge(c, v, Double::plus)
        val best = total.maxByOrNull { it.value } ?: return PANORAMA
        return if (best.value >= 2.0) best.key else PANORAMA
    }

    // ---- country / region ----

    /** Words (folded) that tie a text to a country, in all four languages. */
    private val COUNTRY_KEYS: Map<Country, List<String>> = mapOf(
        Country.CH to """schweiz schweizer schweizerin eidgenoss bundesrat nationalrat standerat bundesbern svp fdp glp sbb ahv snb ubs
            zurich zurcher bern berner basel basler luzern luzerner genf genfer lausanne waadt st.gallen aargau thurgau graubund wallis tessin
            solothurn schwyz zug zuger winterthur biel freiburg neuenburg jura glarus uri obwalden nidwalden appenzell schaffhaus
            kanton kantons kantonal franken suisse suisses helvetique conseil-federal geneve genevois vaudois valais valaisan neuchatel fribourg
            svizzera svizzero svizzeri elvetic ticino ticinese lugano bellinzona locarno mendrisio ginevra berna zurigo basilea
            switzerland swiss geneva""",
        Country.DE to """deutschland deutsche deutschen deutscher bundestag bundesregierung bundeskanzler merz scholz habeck berlin munchen hamburg
            koln frankfurt stuttgart dusseldorf dresden leipzig cdu csu spd afd fdp bundeswehr bayern sachsen thuringen brandenburg hessen
            niedersachsen nordrhein-westfalen allemagne allemand allemande germania tedesco tedesca germany german bundesliga""",
        Country.AT to """osterreich osterreicher osterreichisch wien wiener ovp fpo spo neos kickl stocker graz linz salzburg innsbruck klagenfurt
            karnten steiermark tirol vorarlberg burgenland autriche autrichien austria austriaco austrian vienna vienne""",
        Country.FR to """frankreich franzosisch france francais francaise macron elysee matignon assemblee-nationale paris lyon marseille toulouse
            bordeaux lille nantes strasbourg nice bretagne normandie lepen le-pen melenchon bardella rassemblement-national republicains
            francia francese french""",
        Country.IT to """italien italienisch italia italiano italiana italiani meloni salvini schlein mattarella quirinale palazzo-chigi roma milano
            napoli torino palermo firenze venezia bologna genova sicilia sardegna lombardia italie italien italy italian rome milan""",
        Country.UK to """grossbritannien britisch britain british england english scotland scottish wales welsh london starmer westminster
            downing labour tory tories conservatives farage nhs manchester birmingham liverpool glasgow edinburgh royaume-uni britannique
            regno-unito britannico londra londres""",
        Country.US to """usa amerika amerikanisch america american americans washington trump biden vance rubio congress senate senator
            pentagon californie california texas florida new-york chicago republican republicans democrat democrats white-house
            etats-unis americain americaine stati-uniti americano americana casa-bianca weisses-haus""",
    ).mapValues { (_, v) -> v.trim().split(Regex("\\s+")) }

    private val WORLD_PATH = listOf("/international", "/ausland", "/welt", "/world", "/monde", "/mondo", "/esteri", "/internazionale")
    private val HOME_PATH = listOf("/schweiz", "/suisse", "/svizzera", "/ticino", "/regional", "/region", "/inland", "/uk-news", "/us-news",
        "/italia", "/france", "/politique-france", "/zuerich", "/zurich", "/bern", "/basel", "/luzern")

    /** Hits per country for the words of a text. */
    fun countryHits(text: String, lang: String): Map<Country, Int> {
        val words = Text.words(text, lang).map(::fold)
        val out = HashMap<Country, Int>()
        for ((c, keys) in COUNTRY_KEYS) {
            val n = words.count { w -> keys.any { w == it || (it.length >= 6 && w.startsWith(it)) } }
            if (n > 0) out[c] = n
        }
        return out
    }

    /**
     * The country an article is about, or null for "abroad, not one of ours": feed section and URL path first,
     * then country words; an article without any clue is about the source's own country.
     */
    fun countryOf(a: Article): Country? {
        val src = Sources.get(a.sourceId)
        val own = src?.country?.takeIf { it != Country.INT }
        val hits = countryHits(a.title + " " + a.teaser, src?.lang ?: "de")
        val best = hits.maxByOrNull { it.value + if (it.key == own) 0.5 else 0.0 }?.key
        if (a.regionHint == Region.HOME) return own
        val path = runCatching { java.net.URI(a.url).path.lowercase() }.getOrDefault("")
        val worldPath = a.regionHint == Region.WORLD || WORLD_PATH.any { path.startsWith(it) || path.contains("$it/") }
        if (worldPath) return best?.takeIf { it != own }
        if (HOME_PATH.any { path.startsWith(it) }) return own
        return best ?: own
    }

    /** HOME when most articles are about [home]. */
    fun region(articles: List<Article>, home: Country = Country.CH): Region {
        var homeVotes = 0.0
        var other = 0.0
        for (a in articles) if (countryOf(a) == home) homeVotes += 1.0 else other += 1.0
        return if (homeVotes > other || homeVotes > 0 && homeVotes == other) Region.HOME else Region.WORLD
    }
}
