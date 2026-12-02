package app.pocketnews.data

import app.pocketnews.algo.Digest
import app.pocketnews.algo.Fixtures
import app.pocketnews.algo.Summarizer
import app.pocketnews.algo.Text
import app.pocketnews.algo.Vec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class ArchiveTest {
    private val zone = ZoneId.of("Europe/Zurich")
    private val arch = Archive(zone)
    private val stories by lazy { Digest(now = Fixtures.NOW).build(Fixtures.articles) }
    private val day = 86_400_000L

    @Test fun linksSameStoryOnNextDay() {
        val yesterday = arch.record(emptyList(), stories, emptyMap(), Fixtures.NOW)
        assertEquals(Archive.KEEP, yesterday.size)
        // the next day: the drone story again (other articles, same topic) is linked, an unrelated story is not
        val drohne = stories.first { s -> s.articles.any { "Drohne" in it.title && "Botschaft" in it.title } }
        val next = Fixtures.NOW + day
        val linked = arch.link(listOf(drohne.copy(id = "x"), stories.first { "Clooney" in it.shortTitle }.copy(id = "y")), yesterday, next)
        assertEquals(1, linked[0].earlier.size)
        assertEquals(arch.day(Fixtures.NOW), linked[0].earlier[0].day)
        assertTrue(linked[1].earlier.none { "Drohne" in it.shortTitle })
        // same day: never linked to itself
        assertTrue(arch.link(listOf(drohne), yesterday, Fixtures.NOW)[0].earlier.isEmpty())
    }

    @Test fun recordUpdatesAndPrunes() {
        val a1 = arch.record(emptyList(), stories, emptyMap(), Fixtures.NOW)
        val a2 = arch.record(a1, stories, mapOf(stories[0].id to listOf("Volle Zusammenfassung.")), Fixtures.NOW + 3_600_000L)
        assertEquals(a1.size, a2.size)
        assertEquals(listOf("Volle Zusammenfassung."), a2.first { it.id == stories[0].id }.summary)
        assertEquals(Fixtures.NOW, a2.first { it.id == stories[0].id }.firstSeen)
        assertTrue(arch.record(a2, emptyList(), emptyMap(), Fixtures.NOW + 8 * day).isEmpty())
    }

    @Test fun search() {
        val a = arch.record(emptyList(), stories, emptyMap(), Fixtures.NOW - day)
        val r = arch.search("clooney zürich", emptyList(), a, emptyList(), Fixtures.NOW)
        assertTrue(r.isNotEmpty() && r.all { s -> s.articles.any { "Clooney" in it.title || "Clooney" in it.teaser } })
        assertTrue(arch.search("srf", stories.take(5), emptyList(), emptyList(), Fixtures.NOW).isNotEmpty())   // source names
        assertTrue(arch.search("x", stories, a, emptyList(), Fixtures.NOW).isEmpty())
    }

    @Test fun archiveRoundTripsThroughJson() {
        val a = arch.record(emptyList(), stories.take(3), emptyMap(), Fixtures.NOW)
        val dir = kotlin.io.path.createTempDirectory().toFile()
        Store(dir).saveArchive(a)
        assertEquals(a, Store(dir).loadArchive())
        val back = Archive.toStory(a[0])
        assertEquals(a[0].articles, back.articles)
    }
}

class BlindspotAndFactsTest {
    @Test fun blindspotNeedsOneSidedCoverage() {
        fun story(vararg src: String) = Digest(now = Fixtures.NOW).build(src.mapIndexed { i, s ->
            Article(s, "Neue Studie zu Mikroplastik im Bodensee $i", "Forschende finden Mikroplastik im Bodensee und warnen vor Folgen.", "https://x/$s/$i", Fixtures.NOW - 3_600_000L)
        }).single()
        assertEquals(Blindspot.RIGHT, story("woz", "republik", "srf", "20min").blindspot)
        assertEquals(Blindspot.LEFT, story("nzz", "schweizerzeit", "srf", "20min").blindspot)
        assertEquals(null, story("woz", "nzz", "srf", "20min").blindspot)
        assertEquals(null, story("woz", "republik", "srf").blindspot)          // too few groups
        assertEquals(null, story("tagi", "baz", "bz", "woz").blindspot)        // Tamedia = one group
    }

    @Test fun factsPreferNumbersSeveralSourcesReport() {
        val f = Summarizer.facts(listOf(
            Summarizer.Input("a", "Die Inflation sank im November auf 1,4 Prozent. Am 2. Dezember 2026 meldete das BFS 639 Corona-Fälle."),
            Summarizer.Input("b", "Mit 1,4 Prozent ist die Teuerung tief. Mindestens 8 Menschen starben in Kiew."),
        ))
        assertEquals("1,4 Prozent", f.first().text)
        assertEquals(2, f.first().sources)
        assertTrue(f.none { "639" in it.text })   // only one source
        assertTrue(f.none { "2026" in it.text || "Dezember" in it.text })
        val single = Summarizer.facts(listOf(Summarizer.Input("a", "Mindestens 8 Menschen starben. Die Firma zahlt 100 000 Franken.")))
        assertTrue(single.any { it.text == "Mindestens 8 Menschen" })
        assertTrue(single.any { it.text == "100 000 Franken" })
    }

    @Test fun compressAndNovelty() {
        assertEquals("Der US-Saxofonist Maceo Parker ist tot.", Summarizer.compress("Raleigh (North Carolina) – Der US-Saxofonist Maceo Parker (83) ist tot."))
        val c = Vec.normalised(Text.terms("Parker Saxofonist tot Musik").associateWith { 1.0 })
        val inputs = listOf(
            Summarizer.Input("a", "Der Saxofonist Maceo Parker ist tot. Er spielte mit James Brown und Prince auf vielen Bühnen."),
            Summarizer.Input("b", "Maceo Parker ist gestorben. Am Freitag findet in Kinston eine öffentliche Trauerfeier für den Musiker statt."),
        )
        val fresh = Summarizer.summarize(inputs, c, previous = listOf("Der Saxofonist Maceo Parker ist tot."))
        assertTrue(fresh.none { "ist tot" in it || "gestorben" in it })
        assertTrue(fresh.any { "Trauerfeier" in it })
    }
}
