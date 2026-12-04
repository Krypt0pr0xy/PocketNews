package app.pocketnews.screens

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import app.pocketnews.AppState
import app.pocketnews.Main
import app.pocketnews.Screen
import app.pocketnews.algo.Fixtures
import app.pocketnews.data.NewsService
import app.pocketnews.data.Settings
import app.pocketnews.data.Store
import app.pocketnews.ui.AppTheme
import app.pocketnews.data.ThemeStyle
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Release check for the UI layout: visits the list, a story and the settings on several screen sizes,
 * font scales, light and dark, and fails when a UI text is cut off or an element sticks out of the screen.
 * Screenshots land in app/build/layout-audit/<screen>/.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class)
class LayoutAuditTest(private val screen: Cfg) {

    data class Cfg(val name: String, val qualifiers: String, val fontScale: Float, val dark: Boolean, val lang: String = "de", val style: ThemeStyle = ThemeStyle.KONTRAST) {
        override fun toString() = name
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun screens() = listOf(
            Cfg("small-de", "w320dp-h640dp-mdpi", 1f, true, "de", ThemeStyle.TERMINAL),
            Cfg("small-largefont-fr", "w320dp-h640dp-mdpi", 1.3f, true, "fr", ThemeStyle.FEUILLETON),
            Cfg("phone-de", "w393dp-h851dp-xxhdpi", 1f, true, "de"),
            Cfg("phone-light-en", "w393dp-h851dp-xxhdpi", 1f, false, "en", ThemeStyle.MAGAZIN),
            Cfg("phone-largefont-it", "w411dp-h891dp-xxhdpi", 1.3f, true, "it", ThemeStyle.TERMINAL),
            Cfg("landscape-fr", "w851dp-h393dp-land-xxhdpi", 1f, true, "fr", ThemeStyle.FEUILLETON),
            Cfg("small-largefont-de-kontrast", "w320dp-h640dp-mdpi", 1.3f, false, "de", ThemeStyle.KONTRAST),
            Cfg("small-largefont-de-magazin", "w320dp-h640dp-mdpi", 1.3f, true, "de", ThemeStyle.MAGAZIN),
            Cfg("small-largefont-de-terminal", "w320dp-h640dp-mdpi", 1.3f, false, "de", ThemeStyle.TERMINAL),
            Cfg("tablet-it", "w800dp-h1280dp-mdpi", 1f, false, "it", ThemeStyle.MAGAZIN),
        )
    }

    private val configure = object : TestWatcher() {
        override fun starting(description: Description) {
            RuntimeEnvironment.setQualifiers(screen.qualifiers)
            RuntimeEnvironment.setFontScale(screen.fontScale)
        }
    }
    private val compose = createComposeRule()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(configure).around(compose)

    private val problems = LinkedHashMap<String, MutableList<String>>()
    private fun report(page: String, text: String, kind: String) { problems.getOrPut("\"${text.take(60)}\" $kind") { ArrayList() } += page }

    @Test fun noTruncatedTextsOrOverflow() {
        app.pocketnews.ui.Images.download = { null }
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val store = Store(dir)
        store.saveSettings(Fixtures.de.copy(uiLang = screen.lang))
        val service = NewsService(store) { error("offline") }
        val archiver = app.pocketnews.data.Archive()
        val raw = service.digest(Fixtures.articles, Fixtures.de, Fixtures.NOW)
        val yesterday = archiver.record(emptyList(), raw, emptyMap(), Fixtures.NOW - 86_400_000L)
            .map { it.copy(day = archiver.day(Fixtures.NOW - 86_400_000L)) }
        val stories = archiver.link(raw, yesterday, Fixtures.NOW)
        val a = AppState(store, service, CoroutineScope(Dispatchers.Unconfined)) { Fixtures.NOW }
        a.setStoriesForTest(stories, Fixtures.NOW)
        val s = stories.first()
        a.setDetailForTest(s.id, service.detailFromTexts(s, s.articles.take(3).map { it to null }))
        val blind = stories.firstOrNull { it.blindspot != null }
        a.read[stories[2].id] = Fixtures.NOW
        val smi = app.pocketnews.data.Markets.parse(Fixtures.read("yahoo_smi.json"), app.pocketnews.data.Instrument("^SSMI", "SMI", true))!!
        a.setQuotesForTest(listOf(smi, smi.copy(symbol = "^GDAXI", name = "DAX", changePct = -0.7), smi.copy(symbol = "EURCHF=X", name = "EUR/CHF", price = 0.9202, changePct = 0.1),
            smi.copy(symbol = "BZ=F", name = "Öl (Brent)", price = 61.2, changePct = -2.4), smi.copy(symbol = "BTC-USD", name = "Bitcoin", price = 59670.0, changePct = 0.6)))
        compose.setContent { AppTheme(dark = screen.dark, style = screen.style) { Main(a) } }
        compose.waitForIdle()

        visit("home") { }
        visit("report") { a.go(Screen.REPORT) }
        a.back()
        a.filter = app.pocketnews.Filter.ByRegion(app.pocketnews.data.Region.WORLD)
        visit("home-world") { }
        a.filter = app.pocketnews.Filter.All
        visit("detail") { a.open(s) }
        visit("detail-long") { a.back(); a.open(stories.maxBy { it.articles.size }) }
        if (blind != null) visit("detail-blindspot") { a.back(); a.open(blind) }
        a.back()
        a.toggleSaved(s)
        visit("saved") { a.go(Screen.SAVED) }
        a.back()
        visit("search") { a.go(Screen.SEARCH); a.search("Drohne Kiew") }
        a.back()
        visit("settings") { a.go(Screen.SETTINGS) }
        a.updateSettings(a.settings.copy(dailyNotification = true, alertWords = listOf("Naturschutz", "Drohne", "Klima Gipfel")))
        visit("settings-notify") { }
        a.back()
        a.filter = app.pocketnews.Filter.Blindspot
        visit("home-blindspot") { }

        assertTrue("${screen.name}: ${problems.size} layout problem(s):\n" +
            problems.entries.joinToString("\n") { (p, pages) -> "  $p  [${pages.distinct().joinToString()}]" }, problems.isEmpty())
    }

    private fun visit(page: String, open: () -> Unit) {
        open()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/layout-audit/${screen.name}/$page.png", RoborazziOptions(taskType = RoborazziTaskType.Record))
        repeat(15) {
            audit(page)
            auditLabels(page)
            val lists = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy))
            val nodes = lists.fetchSemanticsNodes()
            val i = nodes.indices.maxByOrNull { nodes[it].boundsInRoot.height } ?: return
            val range = nodes[i].config[SemanticsProperties.VerticalScrollAxisRange]
            if (range.value() >= range.maxValue() - 1f) return
            lists[i].performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, nodes[i].boundsInRoot.height * 0.8f) }
            compose.waitForIdle()
        }
    }

    private fun audit(page: String) {
        val screenRect = compose.onRoot(useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val nodes = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes()
        for (n in nodes) {
            val text = n.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text } ?: continue
            if (text.isBlank() || !visible(n, screenRect)) continue
            val layout = layoutOf(n)
            if (layout != null) {
                when {
                    (0 until layout.lineCount).any { layout.isLineEllipsized(it) } -> report(page, text, "shortened with …")
                    layout.multiParagraph.didExceedMaxLines -> report(page, text, "lines cut off")
                    layout.didOverflowHeight -> report(page, text, "clipped at the bottom")
                    (0 until layout.lineCount).any { layout.getLineRight(it) > layout.size.width + 1f } -> report(page, text, "clipped at the side")
                    brokenWord(text, layout) -> report(page, text, "word broken across lines")
                }
            }
            if (!insideHorizontalScroll(n) && (n.boundsInRoot.right > screenRect.right + 1f || n.boundsInRoot.left < screenRect.left - 1f))
                report(page, text, "sticks out of the screen")
        }
    }

    private fun auditLabels(page: String) {
        val screenRect = compose.onRoot().fetchSemanticsNode().boundsInRoot
        for (n in compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).fetchSemanticsNodes()) {
            if (!visible(n, screenRect)) continue
            val c = n.config
            val labelled = c.getOrNull(SemanticsProperties.Text)?.isNotEmpty() == true || c.getOrNull(SemanticsProperties.ContentDescription)?.isNotEmpty() == true ||
                c.getOrNull(SemanticsProperties.EditableText) != null
            if (!labelled) report(page, "button at ${n.boundsInRoot.topLeft}", "has no text or content description")
        }
    }

    private fun visible(n: SemanticsNode, screen: Rect): Boolean {
        val b = n.boundsInRoot
        return b.width > 0f && b.height > 0f && b.top < screen.bottom && b.bottom > screen.top
    }

    private fun layoutOf(n: SemanticsNode): TextLayoutResult? {
        val out = ArrayList<TextLayoutResult>()
        n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(out)
        return out.firstOrNull()
    }

    /** True when a line ends in the middle of a word; hyphenated compounds may break at the hyphen. */
    private fun brokenWord(text: String, l: TextLayoutResult): Boolean {
        for (i in 0 until l.lineCount - 1) {
            val end = l.getLineEnd(i)
            if (end in 1 until text.length && text[end - 1].isLetter() && text[end].isLetter()) {
                // German compounds longer than ~16 letters cannot fit a small screen with a large font: hyphenated, allowed
                val word = text.substring(0, end).takeLastWhile { it.isLetter() } + text.substring(end).takeWhile { it.isLetter() }
                if (word.length < 16) return true
            }
        }
        return false
    }

    private fun insideHorizontalScroll(n: SemanticsNode): Boolean {
        var p = n.parent
        while (p != null) {
            if (p.config.contains(SemanticsProperties.HorizontalScrollAxisRange)) return true
            p = p.parent
        }
        return false
    }
}
