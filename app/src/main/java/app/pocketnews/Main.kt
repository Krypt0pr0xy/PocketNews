package app.pocketnews

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import app.pocketnews.ui.DetailScreen
import app.pocketnews.ui.HomeScreen
import app.pocketnews.ui.SavedScreen
import app.pocketnews.ui.SearchScreen
import app.pocketnews.ui.SettingsScreen

@Composable
fun Main(a: AppState) {
    BackHandler(enabled = a.screen != Screen.HOME) { a.back() }
    when (a.screen) {
        Screen.HOME -> HomeScreen(a)
        Screen.DETAIL -> DetailScreen(a)
        Screen.SETTINGS -> SettingsScreen(a)
        Screen.SEARCH -> SearchScreen(a)
        Screen.SAVED -> SavedScreen(a)
        Screen.REPORT -> app.pocketnews.ui.ReportScreen(a)
    }
}
