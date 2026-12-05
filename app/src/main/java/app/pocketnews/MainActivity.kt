package app.pocketnews

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import app.pocketnews.data.NewsService
import app.pocketnews.data.Store
import app.pocketnews.ui.AppTheme

/** Keeps the AppState across rotations. */
class MainViewModel(app: android.app.Application) : androidx.lifecycle.AndroidViewModel(app) {
    val store = Store(app.filesDir)
    val state = AppState(store, NewsService(store), viewModelScope)
    init {
        state.start()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { store.prune() }
    }
}

class MainActivity : ComponentActivity() {
    private val askNotify = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val vm = ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(application))[MainViewModel::class.java]
        val a = vm.state
        a.onSettingsChanged = { s ->
            DailyWorker.schedule(applicationContext, s)
            if (s.backgroundCheck && Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        a.onStoriesChanged = { NewsWidget.updateAll(applicationContext) }
        PlatformUi.startup = { app.pocketnews.update.UpdateCheck(auto = true) }
        PlatformUi.settingsUpdate = { app.pocketnews.update.UpdateCheck(auto = false) }
        setContent {
            val dark = when (a.settings.theme) {
                app.pocketnews.data.ThemeMode.LIGHT -> false
                app.pocketnews.data.ThemeMode.DARK -> true
                app.pocketnews.data.ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            AppTheme(dark = dark, style = a.settings.style) { Main(a) }
        }
        handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Tap on a widget line: open that story. */
    private fun handle(intent: Intent?) {
        intent?.getStringExtra(EXTRA_SEARCH)?.let { q ->
            intent.removeExtra(EXTRA_SEARCH)
            vm().state.go(Screen.SEARCH)
            vm().state.search(q)
            return
        }
        if (intent?.getBooleanExtra(EXTRA_REPORT, false) == true) {
            intent.removeExtra(EXTRA_REPORT)
            vm().state.go(Screen.REPORT)
            return
        }
        val id = intent?.getStringExtra(NewsWidget.EXTRA_STORY) ?: return
        intent.removeExtra(NewsWidget.EXTRA_STORY)
        vm().state.openById(id)
    }

    private fun vm() = ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(application))[MainViewModel::class.java]

    override fun onResume() {
        super.onResume()
        // opened again later in the day: fetch new stories if the last fetch is old
        vm().state.refreshIfOld()
    }

    companion object {
        const val EXTRA_REPORT = "report"
        const val EXTRA_SEARCH = "search"
    }
}
