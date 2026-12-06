package app.pocketnews.screens

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.pocketnews.AppState
import app.pocketnews.Main
import app.pocketnews.algo.Fixtures
import app.pocketnews.data.NewsService
import app.pocketnews.data.Store
import app.pocketnews.ui.AppTheme
import app.pocketnews.data.ThemeStyle
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screenshots of every theme style (home and detail, light and dark) into app/build/theme-preview/. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w393dp-h851dp-xxhdpi")
class ThemePreviewTest {
    @get:Rule val compose = createComposeRule()

    @Test fun render() {
        app.pocketnews.ui.Images.download = { null }
        val store = Store(kotlin.io.path.createTempDirectory().toFile())
        store.saveSettings(Fixtures.de)
        val service = NewsService(store) { error("offline") }
        val stories = service.digest(Fixtures.articles, Fixtures.de, Fixtures.NOW)
        val a = AppState(store, service, CoroutineScope(Dispatchers.Unconfined)) { Fixtures.NOW }
        a.setStoriesForTest(stories, Fixtures.NOW)
        val s = stories.first()
        a.setDetailForTest(s.id, service.detailFromTexts(s, s.articles.take(3).map { it to null }))
        a.read[stories[2].id] = Fixtures.NOW
        val smi = app.pocketnews.data.Markets.parse(Fixtures.read("yahoo_smi.json"), app.pocketnews.data.Instrument("^SSMI", "SMI", true))!!
        a.setQuotesForTest(listOf(smi, smi.copy(symbol = "^GDAXI", name = "DAX", changePct = -0.7), smi.copy(symbol = "EURCHF=X", name = "EUR/CHF", price = 0.9202, changePct = 0.1),
            smi.copy(symbol = "BTC-USD", name = "Bitcoin", price = 59670.0, changePct = 0.6)))
        val style = mutableStateOf(ThemeStyle.KONTRAST)
        val dark = mutableStateOf(false)
        compose.setContent { AppTheme(dark = dark.value, style = style.value) { Main(a) } }
        for (st in ThemeStyle.entries) for (d in listOf(false, true)) {
            style.value = st; dark.value = d
            for (page in listOf("home", "detail", "report", "search", "settings")) {
                when (page) { "detail" -> a.open(s); "report" -> a.go(app.pocketnews.Screen.REPORT); "settings" -> a.go(app.pocketnews.Screen.SETTINGS); "search" -> { a.go(app.pocketnews.Screen.SEARCH); a.search("Ukraine") } }
                compose.waitForIdle(); compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
                compose.onRoot().captureRoboImage("build/theme-preview/${st.name.lowercase()}-${if (d) "dark" else "light"}-$page.png", RoborazziOptions(taskType = RoborazziTaskType.Record))
                if (page != "home") a.back()
            }
        }
    }
}
