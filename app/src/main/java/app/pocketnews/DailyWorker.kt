package app.pocketnews

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.pocketnews.data.NewsService
import app.pocketnews.data.Settings
import app.pocketnews.data.Store
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Fetches the news once a day in the background and shows the top titles as a notification. */
class DailyWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val store = Store(applicationContext.filesDir)
        val settings = store.loadSettings()
        I18n.lang = settings.lang
        if (!settings.backgroundCheck) return Result.success()
        val service = NewsService(store)
        // the morning refresh: the app shows these stories at once when it is opened
        val r = runCatching { service.fetch(settings) }.getOrElse { return Result.retry() }
        val now = System.currentTimeMillis()
        val archiver = app.pocketnews.data.Archive()
        val all = archiver.link(service.digest(r.articles, settings, now), store.loadArchive(), now)
        store.saveArchive(archiver.record(store.loadArchive(), all, emptyMap(), now))
        val visible = all.filter { it.category !in settings.hiddenCategories && (!settings.hideSingleSource || it.sourceCount > 1) }
        store.saveWidget(visible.take(6).map { Store.WidgetItem(it.id, it.shortTitle, it.category.label) }, now)
        NewsWidget.updateAll(applicationContext)

        if (settings.alertWords.isNotEmpty()) alerts(store, all, settings.alertWords)
        if (settings.dailyNotification && visible.isNotEmpty()) {
            val quotes = if (settings.showMarkets) runCatching { app.pocketnews.data.Markets.fetch(app.pocketnews.data.Markets.forCountry(settings.home)) }.getOrDefault(emptyList()) else emptyList()
            val market = app.pocketnews.data.Markets.summary(quotes, settings.home).substringBefore(". ").trimEnd('.').takeIf { it.isNotBlank() }
            notify(visible.take(5).map { it.shortTitle } + listOfNotNull(market))
        }
        return Result.success()
    }

    /** One notification per keyword with new stories; each story is reported only once. */
    private fun alerts(store: Store, stories: List<app.pocketnews.data.Story>, words: List<String>) {
        val seen = app.pocketnews.data.Alerts.Seen(applicationContext.filesDir)
        val hits = app.pocketnews.data.Alerts.newHits(stories, words, seen.load())
        if (hits.isEmpty()) return
        val ctx = applicationContext
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(ALERT_CHANNEL, tr("Stichwort-Alarm"), NotificationManager.IMPORTANCE_DEFAULT))
        for ((i, e) in hits.entries.withIndex()) {
            val (word, list) = e
            // one story: open it; several: open the search for the keyword
            val intent = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (list.size == 1) intent.putExtra(NewsWidget.EXTRA_STORY, list[0].id) else intent.putExtra(MainActivity.EXTRA_SEARCH, word)
            val open = PendingIntent.getActivity(ctx, 100 + i, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val style = NotificationCompat.InboxStyle()
            list.take(5).forEach { style.addLine("• ${it.shortTitle}") }
            if (list.size > 5) style.setSummaryText(tr("und {0} weitere", list.size - 5))
            val n = NotificationCompat.Builder(ctx, ALERT_CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(tr("Neue News zu „{0}“", word))
                .setContentText(list[0].shortTitle)
                .setStyle(style)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(ctx).notify(100 + (word.lowercase().hashCode() and 0xffff), n)
        }
        seen.add(hits.values.flatten().flatMap { s -> listOf(s.id) + s.articles.map { it.url } })
    }

    private fun notify(titles: List<String>) {
        val ctx = applicationContext
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Tagesbericht"), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_REPORT, true),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val style = NotificationCompat.InboxStyle()
        titles.forEach { style.addLine("• $it") }
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(tr("Dein Tagesbericht"))
            .setContentText(titles.first())
            .setStyle(style)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(1, n)
    }

    companion object {
        private const val CHANNEL = "daily"
        private const val ALERT_CHANNEL = "alerts"
        private const val WORK = "daily-news"

        fun schedule(ctx: Context, s: Settings) {
            val wm = WorkManager.getInstance(ctx)
            if (!s.backgroundCheck) { wm.cancelUniqueWork(WORK); return }
            val now = LocalDateTime.now()
            var next = now.withHour(s.notifyHour).withMinute(0).withSecond(0).withNano(0)
            if (!next.isAfter(now)) next = next.plusDays(1)
            val req = PeriodicWorkRequestBuilder<DailyWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
