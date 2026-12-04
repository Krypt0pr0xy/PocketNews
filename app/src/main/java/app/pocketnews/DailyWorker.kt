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
import app.pocketnews.data.Settings
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Fetches the news once a day in the background and shows the top titles as a notification. */
class DailyWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val r = BackgroundCheck.run(app.pocketnews.data.KFile(applicationContext.filesDir.path)) ?: return Result.retry()
        NewsWidget.updateAll(applicationContext)
        for ((i, n) in r.notes.withIndex()) show(n, i)
        return Result.success()
    }

    private fun show(note: Note, req: Int) {
        val ctx = applicationContext
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val name = if (note.channel == BackgroundCheck.CHANNEL_ALERTS) tr("Stichwort-Alarm") else tr("Tagesbericht")
        nm.createNotificationChannel(NotificationChannel(note.channel, name, NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        note.storyId?.let { intent.putExtra(NewsWidget.EXTRA_STORY, it) }
        note.search?.let { intent.putExtra(MainActivity.EXTRA_SEARCH, it) }
        if (note.report) intent.putExtra(MainActivity.EXTRA_REPORT, true)
        val open = PendingIntent.getActivity(ctx, 100 + req, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val style = NotificationCompat.InboxStyle()
        note.lines.forEach { style.addLine(it) }
        note.summary?.let { style.setSummaryText(it) }
        val n = NotificationCompat.Builder(ctx, note.channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(note.title)
            .setContentText(note.text)
            .setStyle(style)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(note.id, n)
    }

    companion object {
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
