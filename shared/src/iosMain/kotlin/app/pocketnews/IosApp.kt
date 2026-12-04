package app.pocketnews

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.window.ComposeUIViewController
import app.pocketnews.data.KFile
import app.pocketnews.data.NewsService
import app.pocketnews.data.Settings
import app.pocketnews.data.Store
import app.pocketnews.data.ThemeMode
import app.pocketnews.ui.AppTheme
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import platform.BackgroundTasks.BGAppRefreshTask
import platform.BackgroundTasks.BGAppRefreshTaskRequest
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSDate
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.UIKit.UIViewController
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationPresentationOptionBanner
import platform.UserNotifications.UNNotificationPresentationOptionList
import platform.UserNotifications.UNNotificationPresentationOptions
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationResponse
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject

/** Entry point of the iPhone app (called from Swift): app state, background refresh, notifications. */
object IosApp {
    const val TASK = "app.pocketnews.refresh"

    val dir: KFile by lazy {
        val base = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String
        KFile("$base/PocketNews").also { it.mkdirs() }
    }
    private val store by lazy { Store(dir) }

    val state: AppState by lazy {
        AppState(store, NewsService(store), MainScope()).also { a ->
            a.onSettingsChanged = { s ->
                schedule(s)
                if (s.backgroundCheck) requestNotifications()
            }
            a.start()
            CoroutineScope(ioDispatcher).launch { store.prune() }
        }
    }

    private val delegate = NoteDelegate()

    /** Call from application(_:didFinishLaunchingWithOptions:) – background tasks must be registered at launch. */
    fun setup() {
        UNUserNotificationCenter.currentNotificationCenter().delegate = delegate
        BGTaskScheduler.sharedScheduler.registerForTaskWithIdentifier(TASK, usingQueue = null) { task ->
            (task as? BGAppRefreshTask)?.let { refresh(it) }
        }
        schedule(store.loadSettings())
    }

    /** App back in the foreground: fetch new stories if the last fetch is old. */
    fun onResume() = state.refreshIfOld()

    fun open(storyId: String?, search: String?, report: Boolean) {
        val a = state
        when {
            search != null -> { a.go(Screen.SEARCH); a.search(search) }
            report -> a.go(Screen.REPORT)
            storyId != null -> a.openById(storyId)
        }
    }

    /** iOS decides when the task runs; it is asked for the first run after the chosen hour. */
    @OptIn(ExperimentalForeignApi::class)
    fun schedule(s: Settings) {
        val bg = BGTaskScheduler.sharedScheduler
        bg.cancelTaskRequestWithIdentifier(TASK)
        if (!s.backgroundCheck) return
        val now = nowMillis()
        val dayStart = Dates.localEpochDay(now) * 86_400_000L - localOffsetMillis(now)
        var next = dayStart + s.notifyHour * 3_600_000L
        if (next <= now) next += 86_400_000L
        val req = BGAppRefreshTaskRequest(identifier = TASK)
        req.earliestBeginDate = NSDate.dateWithTimeIntervalSince1970(next / 1000.0)
        bg.submitTaskRequest(req, error = null)
    }

    private fun refresh(task: BGAppRefreshTask) {
        schedule(store.loadSettings())   // the next morning
        val job = CoroutineScope(Dispatchers.Default).launch {
            val r = runCatching { BackgroundCheck.run(dir) }.getOrNull()
            r?.notes?.forEach { show(it) }
            task.setTaskCompletedWithSuccess(r != null)
        }
        task.expirationHandler = {
            job.cancel()
            task.setTaskCompletedWithSuccess(false)
        }
    }

    fun requestNotifications() {
        UNUserNotificationCenter.currentNotificationCenter()
            .requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { _, _ -> }
    }

    private fun show(n: Note) {
        val c = UNMutableNotificationContent()
        c.setTitle(n.title)
        c.setBody((n.lines + listOfNotNull(n.summary)).joinToString("\n"))
        c.setThreadIdentifier(n.channel)
        val info = HashMap<Any?, Any?>()
        n.storyId?.let { info["story"] = it }
        n.search?.let { info["search"] = it }
        if (n.report) info["report"] = "1"
        c.setUserInfo(info)
        val req = UNNotificationRequest.requestWithIdentifier("pn-${n.id}", c, null)
        UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(req, null)
    }
}

/** Tap on a notification: open the story, the search or the daily report. */
private class NoteDelegate : NSObject(), UNUserNotificationCenterDelegateProtocol {
    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        didReceiveNotificationResponse: UNNotificationResponse,
        withCompletionHandler: () -> Unit,
    ) {
        val info = didReceiveNotificationResponse.notification.request.content.userInfo
        IosApp.open(info["story"] as? String, info["search"] as? String, info["report"] != null)
        withCompletionHandler()
    }

    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        willPresentNotification: UNNotification,
        withCompletionHandler: (UNNotificationPresentationOptions) -> Unit,
    ) = withCompletionHandler(UNNotificationPresentationOptionBanner or UNNotificationPresentationOptionList)
}

/** The Compose UI in a UIViewController (used by the SwiftUI app). */
fun MainViewController(): UIViewController = ComposeUIViewController {
    val a = IosApp.state
    val dark = when (a.settings.theme) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    AppTheme(dark = dark, style = a.settings.style) { Main(a) }
}
