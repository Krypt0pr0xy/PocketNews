package app.pocketnews.data

import app.pocketnews.I18n
import app.pocketnews.I18nTexts
import app.pocketnews.algo.Digest
import app.pocketnews.algo.Fixtures
import app.pocketnews.tr
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class I18nTest {
    @After fun reset() { I18n.lang = "de" }

    /** Every tr("…") key in the code has an English, French and Italian text (run tools/i18n_build.py). */
    @Test fun allKeysTranslated() {
        val keys = LinkedHashSet<String>()
        val call = Regex("""\btr\(\s*"((?:[^"\\]|\\.)*)"""")
        File("../shared/src/commonMain/kotlin").walkTopDown().filter { it.extension == "kt" && !it.name.startsWith("I18n") }.forEach { f ->
            call.findAll(f.readText()).forEach { keys += it.groupValues[1].replace("\\\"", "\"").replace("\\$", "$") }
        }
        keys += Category.entries.map { it.label } + Leaning.entries.map { it.label } + Country.entries.map { it.label } +
            ThemeMode.entries.map { it.label } + Blindspot.entries.flatMap { listOf(it.label, it.explain) }
        assertTrue(keys.size > 120)
        for (lang in listOf("en", "fr", "it")) {
            val missing = keys.filter { it !in I18nTexts.all.getValue(lang) }
            assertTrue("$lang missing: $missing", missing.isEmpty())
            // placeholders survive translation
            for (k in keys) for (p in Regex("\\{\\d}").findAll(k)) assertTrue("$lang: $k", p.value in I18nTexts.all.getValue(lang).getValue(k))
        }
    }

    @Test fun translatesWithArguments() {
        I18n.lang = "fr"
        assertEquals("Rechercher", tr("Suchen"))
        assertEquals("il y a 5 min", tr("vor {0} min", 5))
        I18n.lang = "it"
        assertEquals("3 fonti", tr("{0} Quellen", 3))
        I18n.lang = "en"
        assertEquals("Switzerland", tr(Country.CH.label))
    }
}

class CountryTest {
    private fun ids(s: Settings) = s.enabledSources.map { it.id }.toSet()

    @Test fun defaultSourcesFollowCountryAndLanguage() {
        val chDe = ids(Settings(country = Country.CH, uiLang = "de"))
        assertTrue("srf" in chDe && "tagesschau" in chDe && "orf" in chDe)
        assertTrue("rts" !in chDe && "lemonde" !in chDe && "bbc" !in chDe)

        val chDeFr = ids(Settings(country = Country.CH, uiLang = "de", newsLangs = setOf("de", "fr")))
        assertTrue("rts" in chDeFr && "letemps" in chDeFr && "lemonde" in chDeFr && "srf" in chDeFr)

        val chFr = Settings(country = Country.CH, uiLang = "fr")
        assertEquals(setOf("fr"), chFr.langs)   // French app in Switzerland -> French news
        assertTrue("rts" in ids(chFr) && "srf" !in ids(chFr))

        val de = ids(Settings(country = Country.DE, uiLang = "de"))
        assertTrue("tagesschau" in de && "bild" in de && "srf" !in de)

        val fr = ids(Settings(country = Country.FR, uiLang = "en"))   // English app in France: French news
        assertTrue("lemonde" in fr && "rts" !in fr)

        val us = ids(Settings(country = Country.US, uiLang = "en"))
        assertTrue("nythome" in us && "guardian" in us && "bbc" !in us && "srf" !in us)

        val chEn = ids(Settings(country = Country.CH, uiLang = "en", newsLangs = setOf("en")))
        assertTrue("bbc" in chEn && "aljazeera" in chEn)   // English news for a Swiss reader = world feeds
    }

    @Test fun overridesAreRelativeToDefaults() {
        val s = Settings(country = Country.CH, uiLang = "de")
        val off = s.withSource(Sources.get("srf")!!, false)
        assertEquals(mapOf("srf" to false), off.sourceOverrides)
        assertEquals(emptyMap<String, Boolean>(), off.withSource(Sources.get("srf")!!, true).sourceOverrides)
    }

    @Test fun localeDecidesCountryAndLanguage() {
        val old = Settings.systemLocale
        try {
            Settings.systemLocale = { app.pocketnews.SysLocale("it", "IT") }
            assertEquals(Country.IT, Settings().home); assertEquals("it", Settings().lang); assertEquals(setOf("it"), Settings().langs)
            Settings.systemLocale = { app.pocketnews.SysLocale("fr", "CH") }
            assertEquals(Country.CH, Settings().home); assertEquals(setOf("fr"), Settings().langs)
            Settings.systemLocale = { app.pocketnews.SysLocale("en", "GB") }
            assertEquals(Country.UK, Settings().home)
            Settings.systemLocale = { app.pocketnews.SysLocale("ja", "JP") }
            assertEquals("en", Settings().lang)
        } finally { Settings.systemLocale = old }
    }
}

class MultiLanguageDigestTest {
    private val now = Fixtures.NOW2

    private fun digest(home: Country, vararg src: String) =
        Digest(now = now, home = home).build(Fixtures.moreArticles.filter { it.sourceId in src })

    @Test fun french() {
        val st = digest(Country.FR, "lemonde", "figaro", "liberation", "franceinfo")
        val multi = st.filter { it.sourceCount >= 2 }
        assertTrue("multi-source FR: ${multi.size}", multi.size >= 3)
        assertTrue(st.take(20).any { it.region == Region.HOME })
        assertTrue(st.take(20).all { it.shortTitle.split(' ').size <= 10 })
    }

    @Test fun italian() {
        val st = digest(Country.IT, "corriere", "repubblica", "ansa")
        assertTrue("multi-source IT", st.count { it.sourceCount >= 2 } >= 2)
        assertTrue(st.take(20).any { it.region == Region.HOME })
    }

    @Test fun english() {
        val uk = digest(Country.UK, "bbcuk", "guardian", "sky", "dailymail")
        assertTrue("multi-source UK", uk.count { it.sourceCount >= 2 } >= 2)
        val us = digest(Country.US, "nythome", "nprnews", "foxus", "wsj")
        assertTrue(us.isNotEmpty())
    }

    @Test fun swissFrenchIsHomeForSwitzerland() {
        val st = digest(Country.CH, "rts", "letemps", "24h", "20minfr", "watsonfr")
        val home = st.take(30).count { it.region == Region.HOME }
        assertTrue("home stories $home", home >= 5)
    }

    @Test fun summariesInFrench() {
        val st = digest(Country.FR, "lemonde", "figaro", "liberation", "franceinfo").first { it.sourceCount >= 2 }
        val d = NewsService(Store(kotlin.io.path.createTempDirectory().toFile())) { error("offline") }.detailFromTexts(st, st.articles.map { it to null })
        assertTrue(d.summary.isNotEmpty())
        assertTrue(d.summary.none { "Abonnez" in it })
    }
}

class MarketsCountryTest {
    @After fun reset() { I18n.lang = "de" }

    @Test fun indicesAndCurrencyPerCountry() {
        assertEquals("^FTSE", Markets.forCountry(Country.UK).first().symbol)
        assertEquals("^FCHI", Markets.forCountry(Country.FR).first().symbol)
        assertEquals("FTSEMIB.MI", Markets.forCountry(Country.IT).first().symbol)
        assertEquals("^GSPC", Markets.forCountry(Country.US).first().symbol)
        val q = Quote("^FTSE", "FTSE 100", 9500.0, 0.8, "GBP", emptyList(), 0)
        val gbp = Quote("GBPUSD=X", "GBP/USD", 1.27, 0.5, "USD", emptyList(), 0)
        I18n.lang = "en"
        val s = Markets.summary(listOf(q, gbp), Country.UK)
        assertTrue(s, s.startsWith("Markets up: FTSE 100 +0.8 %."))
        assertTrue(s, "The pound gains against the dollar" in s)
        I18n.lang = "fr"
        assertTrue(Markets.summary(listOf(q.copy(symbol = "^FCHI", name = "CAC 40", changePct = -2.0)), Country.FR).startsWith("Nettes baisses en Bourse : CAC 40 -2,0 %."))
    }
}
