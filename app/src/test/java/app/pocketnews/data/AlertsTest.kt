package app.pocketnews.data

import app.pocketnews.algo.Digest
import app.pocketnews.algo.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AlertsTest {
    @get:Rule val tmp = TemporaryFolder()
    private val stories by lazy { Digest(now = Fixtures.NOW).build(Fixtures.articles) }

    private fun story(title: String, teaser: String = "") =
        Digest(now = Fixtures.NOW).build(listOf(Article("srf", title, teaser, "https://www.srf.ch/x/" + title.hashCode(), Fixtures.NOW - 3_600_000L))).single()

    @Test fun wordPartsIgnoringCaseAndAccents() {
        val s = story("Neues Naturschutzgebiet am Zürichsee eröffnet", "Der Kanton schützt seltene Vögel.")
        assertTrue(Alerts.matches(s, "Naturschutz"))
        assertTrue(Alerts.matches(s, "natur"))          // part of a word
        assertTrue(Alerts.matches(s, "zurichsee"))      // without umlaut
        assertTrue(Alerts.matches(s, "natur vögel"))    // all words of a phrase
        assertTrue(!Alerts.matches(s, "natur wolf"))
        assertEquals(listOf("natur"), Alerts.matching(s, listOf("natur", "Atomkraft")))
    }

    @Test fun realFeeds() {
        val hits = Alerts.newHits(stories, listOf("Clooney", "Drohne", "xyzunbekannt"), emptySet())
        assertEquals(setOf("Clooney", "Drohne"), hits.keys)
        assertTrue(hits.getValue("Clooney").all { s -> s.articles.any { "Clooney" in it.title || "Clooney" in it.teaser } })
    }

    @Test fun reportedOnlyOnce() {
        val first = Alerts.newHits(stories, listOf("Clooney"), emptySet())
        val seen = Alerts.Seen(KFile(tmp.root.path))
        seen.add(first.values.flatten().flatMap { s -> listOf(s.id) + s.articles.map { it.url } }, Fixtures.NOW)
        // the same articles in a re-clustered story (other id) are not reported again
        val again = stories.map { it.copy(id = it.id + "x") }
        assertTrue(Alerts.newHits(again, listOf("Clooney"), seen.load(Fixtures.NOW)).isEmpty())
        // after 7 days they are forgotten
        assertTrue(seen.load(Fixtures.NOW + 8 * 86_400_000L).isEmpty())
    }

    @Test fun cleanAndSettings() {
        assertEquals(listOf("Naturschutz", "Klima Gipfel"), Alerts.clean(listOf(" Naturschutz ", "naturschutz", "ab", "Klima   Gipfel", "")))
        val s = Fixtures.de.copy(alertWords = listOf("Naturschutz", "Klima Gipfel"))
        assertTrue(s.backgroundCheck && !Fixtures.de.backgroundCheck)
        val store = Store(tmp.newFolder())
        store.saveSettings(s)
        assertEquals(s, store.loadSettings())
    }
}
