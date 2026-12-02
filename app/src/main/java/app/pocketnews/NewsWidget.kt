package app.pocketnews

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.pocketnews.data.Archive
import app.pocketnews.data.NewsService
import app.pocketnews.data.Store
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Home screen widget: the top 5 stories; a tap opens the story in the app. Refreshed every 3 h by [WidgetWorker]. */
class NewsWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = render(context, manager, ids)

    override fun onEnabled(context: Context) = WidgetWorker.schedule(context, true)
    override fun onDisabled(context: Context) = WidgetWorker.schedule(context, false)

    companion object {
        const val EXTRA_STORY = "story"
        private val ROWS = intArrayOf(R.id.w1, R.id.w2, R.id.w3, R.id.w4, R.id.w5)

        /** Redraws all widgets from the saved top list (called after every refresh). */
        fun updateAll(context: Context) {
            val m = AppWidgetManager.getInstance(context)
            val ids = m.getAppWidgetIds(ComponentName(context, NewsWidget::class.java))
            if (ids.isNotEmpty()) render(context, m, ids)
        }

        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val store = Store(context.filesDir)
            I18n.lang = store.loadSettings().lang
            val (items, at) = store.loadWidget()
            val v = RemoteViews(context.packageName, R.layout.widget_news)
            v.setTextViewText(R.id.w_title, "PocketNews · " + tr("Top-News"))
            v.setTextViewText(R.id.w_time, if (at == 0L) "" else SimpleDateFormat("HH:mm", Locale.GERMAN).format(Date(at)))
            v.setOnClickPendingIntent(R.id.widget_root, openIntent(context, null, 0))
            for ((i, row) in ROWS.withIndex()) {
                val item = items.getOrNull(i)
                when {
                    item != null -> {
                        v.setViewVisibility(row, View.VISIBLE)
                        v.setTextViewText(row, "${i + 1}  ${item.title}")
                        v.setOnClickPendingIntent(row, openIntent(context, item.id, i + 1))
                    }
                    i == 0 -> { v.setViewVisibility(row, View.VISIBLE); v.setTextViewText(row, tr("App öffnen, um News zu laden")) }
                    else -> v.setViewVisibility(row, View.GONE)
                }
            }
            manager.updateAppWidget(ids, v)
        }

        private fun openIntent(context: Context, storyId: String?, req: Int): PendingIntent {
            val i = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (storyId != null) i.putExtra(EXTRA_STORY, storyId)
            return PendingIntent.getActivity(context, req, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
    }
}

/** Fetches the news in the background for the widget (only while a widget exists). */
class WidgetWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val store = Store(applicationContext.filesDir)
        val settings = store.loadSettings()
        val service = NewsService(store)
        val r = runCatching { service.fetch(settings) }.getOrElse { return Result.retry() }
        val now = System.currentTimeMillis()
        val archiver = Archive()
        val stories = archiver.link(service.digest(r.articles, settings, now), store.loadArchive(), now)
        store.saveArchive(archiver.record(store.loadArchive(), stories, emptyMap(), now))
        store.saveWidget(
            stories.filter { it.category !in settings.hiddenCategories && (!settings.hideSingleSource || it.sourceCount > 1) }
                .take(6).map { Store.WidgetItem(it.id, it.shortTitle, it.category.label) }, now,
        )
        NewsWidget.updateAll(applicationContext)
        return Result.success()
    }

    companion object {
        private const val WORK = "widget-refresh"
        fun schedule(ctx: Context, on: Boolean) {
            val wm = WorkManager.getInstance(ctx)
            if (!on) { wm.cancelUniqueWork(WORK); return }
            val req = PeriodicWorkRequestBuilder<WidgetWorker>(3, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
