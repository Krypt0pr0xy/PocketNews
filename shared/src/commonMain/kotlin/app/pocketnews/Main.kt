package app.pocketnews

import androidx.compose.runtime.Composable
import app.pocketnews.ui.DetailScreen
import app.pocketnews.ui.HomeScreen
import app.pocketnews.ui.SavedScreen
import app.pocketnews.ui.SearchScreen
import app.pocketnews.ui.SettingsScreen

@Composable
fun Main(a: AppState) {
    PlatformBackHandler(enabled = a.screen != Screen.HOME) { a.back() }
    when (a.screen) {
        Screen.HOME -> HomeScreen(a)
        Screen.DETAIL -> DetailScreen(a)
        Screen.SETTINGS -> SettingsScreen(a)
        Screen.SEARCH -> SearchScreen(a)
        Screen.SAVED -> SavedScreen(a)
        Screen.REPORT -> app.pocketnews.ui.ReportScreen(a)
    }
    PlatformUi.startup?.invoke()
}

/** System back (Android back button / gesture; iOS: no-op, the screens have back arrows). */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

/** Hooks only some platforms fill (Android self-updating builds: update check at start and in settings). */
object PlatformUi {
    var startup: (@Composable () -> Unit)? = null
    var settingsUpdate: (@Composable () -> Unit)? = null
}
