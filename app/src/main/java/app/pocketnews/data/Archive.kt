package app.pocketnews.data

import app.pocketnews.algo.Classifier
import app.pocketnews.algo.Vec
import java.time.Instant
import java.time.ZoneId

/**
 * 7-day story archive: links today's stories to the same story on earlier days ("Fortsetzung"),
 * and is the base for the search. Pure logic; persistence via [Store].
 */
class Archive(private val zone: ZoneId = ZoneId.systemDefault()) {

    fun day(t: Long): String = Instant.ofEpochMilli(t).atZone(zone).toLocalDate().toString()

    private fun vec(terms: Map<String, Double>) = Vec.normalised(terms)

    /** Adds the best match of every earlier day (cosine of the term vectors >= [LINK]) as [Story.earlier]. */
    fun link(stories: List<Story>, archive: List<ArchivedStory>, now: Long): List<Story> {
        val today = day(now)
        val older = archive.filter { it.day < today }.map { it to vec(it.terms) }
        if (older.isEmpty()) return stories
        return stories.map { s ->
            val v = vec(s.terms)
            val matches = older.map { (a, av) -> a to av.dot(v) }.filter { it.second >= LINK }
            if (matches.isEmpty()) s
            else s.copy(earlier = matches.groupBy { it.first.day }.values.map { day -> day.maxBy { it.second }.first }.sortedBy { it.firstSeen })
        }
    }

    /**
     * Stores the top stories: same id -> updated; a story of the same day that is the same event under
     * another id (clusters change between refreshes) -> replaced; otherwise added. Drops entries older than 7 days.
     */
    fun record(archive: List<ArchivedStory>, stories: List<Story>, summaries: Map<String, List<String>>, now: Long): List<ArchivedStory> {
        val today = day(now)
        val list = archive.filter { now - it.firstSeen < 7 * 86_400_000L }.toMutableList()
        for (s in stories.take(KEEP)) {
            val sum = summaries[s.id] ?: s.teaserSummary
            val v = vec(s.terms)
            val idx = list.indexOfFirst { it.id == s.id }.takeIf { it >= 0 }
                ?: list.indexOfFirst { it.day == today && vec(it.terms).dot(v) >= SAME }.takeIf { it >= 0 }
            val entry = ArchivedStory(s.id, today, now, s.shortTitle, s.category, s.region, sum, s.articles.take(12), s.terms)
            if (idx != null) {
                val old = list[idx]
                list[idx] = entry.copy(day = old.day, firstSeen = old.firstSeen, summary = if (summaries[s.id] == null && old.summary.size > sum.size) old.summary else sum)
            } else list += entry
        }
        return list
    }

    /** Stories (today first, then archive, newest first) whose titles, teasers or summary contain all query words. */
    fun search(query: String, today: List<Story>, archive: List<ArchivedStory>, saved: List<ArchivedStory>, now: Long): List<ArchivedStory> {
        val words = query.trim().split(Regex("\\s+")).map { Classifier.fold(it) }.filter { it.length >= 2 }
        if (words.isEmpty()) return emptyList()
        fun hay(a: ArchivedStory) = Classifier.fold(buildString {
            append(a.shortTitle).append(' ')
            a.summary.forEach { append(it).append(' ') }
            a.articles.forEach { append(it.title).append(' ').append(it.teaser).append(' ').append(Sources.name(it.sourceId)).append(' ') }
        })
        val todayArchived = today.map { toArchived(it, now) }
        val all = (todayArchived + archive.sortedByDescending { it.firstSeen } + saved).distinctBy { it.id }
        return all.filter { a -> val h = hay(a); words.all { it in h } }
    }

    fun toArchived(s: Story, now: Long, summary: List<String>? = null) =
        ArchivedStory(s.id, day(now), now, s.shortTitle, s.category, s.region, summary ?: s.teaserSummary, s.articles, s.terms)

    companion object {
        const val LINK = 0.35
        const val SAME = 0.6
        const val KEEP = 60

        /** Shows an archived story with the normal detail screen. */
        fun toStory(a: ArchivedStory): Story {
            val sources = a.articles.map { it.sourceId }.distinct().mapNotNull { Sources.get(it) }
            val lv = sources.map { it.leaning.value }
            return Story(
                id = a.id, shortTitle = a.shortTitle, headline = a.articles.firstOrNull()?.title ?: a.shortTitle, articles = a.articles,
                category = a.category, region = a.region,
                leaning = if (lv.isEmpty()) null else Leaning.of(lv.average()), leaningSpread = if (lv.isEmpty()) null else lv.min() to lv.max(),
                score = 0.0, newest = a.articles.maxOfOrNull { it.published } ?: a.firstSeen, teaserSummary = a.summary,
                imageUrl = a.articles.firstNotNullOfOrNull { it.imageUrl }, terms = a.terms,
            )
        }
    }
}
