package app.pocketnews

import app.pocketnews.data.Alerts
import app.pocketnews.data.Archive
import app.pocketnews.data.KFile
import app.pocketnews.data.Markets
import app.pocketnews.data.NewsService
import app.pocketnews.data.Story
import app.pocketnews.data.Store

/** A notification to show; the platform turns it into an Android or iOS notification. */
data class Note(
    val id: Int,
    val channel: String,          // "daily" or "alerts"
    val title: String,
    val text: String,
    val lines: List<String>,
    val summary: String? = null,
    val storyId: String? = null,  // open this story
    val search: String? = null,   // open the search for this word
    val report: Boolean = false,  // open the daily report
)

/**
 * The morning background run, the same on Android (WorkManager) and iOS (BGAppRefreshTask): fetch, archive,
 * keyword alerts and the daily report. Returns the notifications to show, or null when the fetch failed.
 */
object BackgroundCheck {
    const val CHANNEL_DAILY = "daily"
    const val CHANNEL_ALERTS = "alerts"

    class Result(val notes: List<Note>, val visible: List<Story>)

    suspend fun run(dir: KFile, now: Long = nowMillis()): Result? {
        val store = Store(dir)
        val settings = store.loadSettings()
        I18n.lang = settings.lang
        if (!settings.backgroundCheck) return Result(emptyList(), emptyList())
        val service = NewsService(store)
        // the morning refresh: the app shows these stories at once when it is opened
        val r = runCatching { service.fetch(settings) }.getOrElse { return null }
        val archiver = Archive()
        val all = archiver.link(service.digest(r.articles, settings, now), store.loadArchive(), now)
        store.saveArchive(archiver.record(store.loadArchive(), all, emptyMap(), now))
        val visible = all.filter { it.category !in settings.hiddenCategories && (!settings.hideSingleSource || it.sourceCount > 1) }
        store.saveWidget(visible.take(6).map { Store.WidgetItem(it.id, it.shortTitle, it.category.label) }, now)

        val notes = ArrayList<Note>()
        if (settings.alertWords.isNotEmpty()) notes += alerts(dir, all, settings.alertWords, now)
        if (settings.dailyNotification && visible.isNotEmpty()) {
            val quotes = if (settings.showMarkets) runCatching { Markets.fetch(Markets.forCountry(settings.home)) }.getOrDefault(emptyList()) else emptyList()
            val market = Markets.summary(quotes, settings.home).substringBefore(". ").trimEnd('.').takeIf { it.isNotBlank() }
            val titles = visible.take(5).map { it.shortTitle } + listOfNotNull(market)
            notes += Note(1, CHANNEL_DAILY, tr("Dein Tagesbericht"), titles.first(), titles.map { "• $it" }, report = true)
        }
        return Result(notes, visible)
    }

    /** One notification per keyword with new stories; each story is reported only once. */
    private fun alerts(dir: KFile, stories: List<Story>, words: List<String>, now: Long): List<Note> {
        val seen = Alerts.Seen(dir)
        val hits = Alerts.newHits(stories, words, seen.load(now))
        if (hits.isEmpty()) return emptyList()
        val out = hits.map { (word, list) ->
            Note(
                id = 100 + (word.lowercase().hashCode() and 0xffff),
                channel = CHANNEL_ALERTS,
                title = tr("Neue News zu „{0}“", word),
                text = list[0].shortTitle,
                lines = list.take(5).map { "• ${it.shortTitle}" },
                summary = if (list.size > 5) tr("und {0} weitere", list.size - 5) else null,
                // one story: open it; several: open the search for the keyword
                storyId = if (list.size == 1) list[0].id else null,
                search = if (list.size == 1) null else word,
            )
        }
        seen.add(hits.values.flatten().flatMap { s -> listOf(s.id) + s.articles.map { it.url } }, now)
        return out
    }
}
