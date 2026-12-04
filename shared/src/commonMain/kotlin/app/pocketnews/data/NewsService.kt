package app.pocketnews.data

import app.pocketnews.merge

import app.pocketnews.algo.Digest
import app.pocketnews.algo.GlobalSignal
import app.pocketnews.algo.Summarizer
import app.pocketnews.algo.Text
import app.pocketnews.algo.Vec
import app.pocketnews.net.ArticleExtractor
import app.pocketnews.net.FeedParser
import app.pocketnews.net.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Fetching feeds and article pages, building the digest and the detailed summaries. */
class NewsService(private val store: Store, private val http: (String) -> Http.Response = { Http.get(it) }) {

    data class FetchResult(val articles: List<Article>, val failedSources: List<String>, val fetchedAt: Long)

    /** Fetches all feeds of the enabled sources in parallel; sources that fail keep their cached articles. */
    suspend fun fetch(settings: Settings, now: Long = app.pocketnews.nowMillis()): FetchResult = withContext(app.pocketnews.ioDispatcher) {
        // English feeds are also fetched for the worldwide ranking when they are not shown
        val sources = Sources.all.filter { settings.enabled(it) || (settings.globalSignal && it.signal) }
        val limit = Semaphore(8)
        val results = coroutineScope {
            sources.flatMap { s -> s.feeds.map { f -> s to f } }.map { (s, f) ->
                async {
                    limit.withPermit {
                        s.id to runCatching {
                            val r = http(f.url)
                            if (r.code != 200) error("HTTP ${r.code}")
                            FeedParser.parse(r.text(), s.id, f)
                        }
                    }
                }
            }.awaitAll()
        }
        val ok = HashMap<String, MutableList<Article>>()
        val failed = LinkedHashSet<String>()
        for ((id, r) in results) r.fold({ ok.getOrPut(id) { ArrayList() } += it }, { failed += id })
        failed.removeAll(ok.keys)   // some feeds of the source worked
        failed.retainAll(settings.enabledSources.map { it.id }.toSet())   // background-only feeds are not reported
        val cached = store.loadArticles()?.first.orEmpty()
        val keep = cached.filter { it.sourceId in failed && now - it.published < 3 * 86_400_000L }
        val all = ok.values.flatten() + keep
        store.saveArticles(all, now)
        FetchResult(all, failed.map { Sources.name(it) }, now)
    }

    fun digest(articles: List<Article>, settings: Settings, now: Long = app.pocketnews.nowMillis()): List<Story> {
        val enabled = settings.enabledSources.map { it.id }.toSet()
        val stories = Digest(now = now, maxAgeHours = settings.maxAgeHours, home = settings.home).build(articles.filter { it.sourceId in enabled })
        if (!settings.globalSignal) return stories
        val minTime = now - settings.maxAgeHours * 3_600_000L
        // world signal: English articles of sources the reader does not read in a story's language
        val english = articles.filter { Sources.get(it.sourceId)?.lang == "en" && it.published >= minTime }
        return GlobalSignal.apply(stories, english)
    }

    // ---------- detailed summary ----------

    data class Detail(
        val summary: List<String>,
        val keywords: List<String>,
        val textsFound: Int,
        val textsTried: Int,
        val facts: List<Summarizer.Fact> = emptyList(),
        /** true: [summary] only has what is new compared with the story's previous day */
        val onlyNew: Boolean = false,
    )

    /** Centroid of a story: term frequencies of its titles (twice) and teasers. */
    /** Main language of a story (stories of mixed language are summarised in their main language). */
    fun lang(story: Story): String = story.articles.groupingBy { Sources.lang(it.sourceId) }.eachCount().maxByOrNull { it.value }?.key ?: "de"

    fun centroid(story: Story): Vec {
        val lang = lang(story)
        val arts = story.articles.filter { Sources.lang(it.sourceId) == lang }
        val tf = HashMap<String, Double>()
        for (a in arts) {
            for (t in Text.terms(a.title, lang)) tf.merge(t, 2.0, Double::plus)
            for (t in Text.terms(a.teaser, lang)) tf.merge(t, 1.0, Double::plus)
        }
        // terms used by only one article are noise for "what all sources say"
        val docFreq = HashMap<String, Int>()
        for (a in arts) for (t in (Text.terms(a.title, lang) + Text.terms(a.teaser, lang)).toSet()) docFreq.merge(t, 1, Int::plus)
        val n = arts.size
        return Vec.normalised(tf.mapValues { (t, v) -> if (n >= 3 && (docFreq[t] ?: 0) < 2) v * 0.3 else v })
    }

    /** Loads the article pages (max. 5, one per editorial group) and summarises all texts together. */
    suspend fun detail(story: Story): Detail = withContext(app.pocketnews.ioDispatcher) {
        val lang = lang(story)
        val picks = story.articles.filter { Sources.lang(it.sourceId) == lang }.distinctBy { Sources.get(it.sourceId)?.group ?: it.sourceId }.take(5)
        val texts = coroutineScope {
            picks.map { a ->
                async {
                    store.loadText(a.url) ?: runCatching {
                        val r = http(a.url)
                        if (r.code != 200) null else ArticleExtractor.extract(r.text(), a.url).also { store.saveText(a.url, it) }
                    }.getOrNull()
                }
            }.awaitAll()
        }
        detailFromTexts(story, picks.zip(texts))
    }

    fun detailFromTexts(story: Story, texts: List<Pair<Article, String?>>): Detail {
        val c = centroid(story)
        val inputs = ArrayList<Summarizer.Input>()
        var found = 0
        for ((a, t) in texts) {
            // a body that is barely longer than the teaser is a paywall stub: use the teaser instead
            if (t != null && t.length > a.teaser.length + 200) { inputs += Summarizer.Input(a.sourceId, t); found++ }
            else inputs += Summarizer.Input(a.sourceId, a.teaser)
        }
        val lang = lang(story)
        for (a in story.articles) if (texts.none { it.first == a } && a.teaser.isNotBlank() && Sources.lang(a.sourceId) == lang) inputs += Summarizer.Input(a.sourceId, a.teaser)
        val kw = Summarizer.keywords(story.articles.filter { Sources.lang(it.sourceId) == lang }.flatMap { listOf(it.title, it.teaser) }, c, 6, lang)
        val facts = Summarizer.facts(inputs, 4)
        val previous = story.earlier.lastOrNull()?.summary.orEmpty()
        if (previous.isNotEmpty()) {
            val fresh = Summarizer.summarize(inputs, c, maxSentences = 4, maxWords = 100, previous = previous)
            if (fresh.size >= 2) return Detail(fresh, kw, found, texts.size, facts, onlyNew = true)
        }
        val summary = Summarizer.summarize(inputs, c, maxSentences = 5, maxWords = 120)
        return Detail(summary.ifEmpty { story.teaserSummary }, kw, found, texts.size, facts)
    }
}
