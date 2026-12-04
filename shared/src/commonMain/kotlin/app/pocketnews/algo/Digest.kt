package app.pocketnews.algo

import app.pocketnews.data.Article
import app.pocketnews.data.Category
import app.pocketnews.data.Leaning
import app.pocketnews.data.Country
import app.pocketnews.data.Sources
import app.pocketnews.data.Story

/**
 * The "packing" algorithm: groups articles of all sources into stories (same event), ranks the stories
 * by how many independent sources report them and how fresh they are, and gives each story a short
 * title, topic/region tags, the political spectrum of its sources and a first summary from the teasers.
 *
 * Steps:
 *  1. filter (age window, adverts/newsletters/briefings) and de-duplicate (same URL or same title)
 *  2. TF-IDF vector per article (title terms count twice)
 *  3. greedy clustering against cluster centroids (cosine >= [joinThreshold], within 48 h),
 *     then merging of clusters whose centroids are very similar
 *  4. ranking: weighted number of distinct sources x freshness x topic factor
 */
class Digest(
    private val now: Long = app.pocketnews.nowMillis(),
    private val maxAgeHours: Int = 36,
    private val joinThreshold: Double = 0.30,
    private val mergeThreshold: Double = 0.42,
    /** the reader's country: decides HOME/WORLD and the home ranking */
    private val home: Country = Country.CH,
) {
    private class Doc(val a: Article, val terms: List<String>, var v: Vec = Vec.EMPTY, val lang: String)
    private class Cluster(val docs: MutableList<Doc>, var sum: HashMap<String, Double>) {
        var centroid: Vec = Vec.normalised(sum)
        fun add(d: Doc) {
            docs += d
            for ((k, x) in d.v.w) sum[k] = (sum[k] ?: 0.0) + x
            centroid = Vec.normalised(sum)
        }
    }

    fun build(articles: List<Article>): List<Story> {
        val docs = prepare(articles)
        if (docs.isEmpty()) return emptyList()
        val idf = Idf(docs.map { it.terms })
        for (d in docs) d.v = idf.vec(d.terms)
        val clusters = cluster(docs)
        return clusters.map { toStory(it.docs, it.centroid) }
            .sortedByDescending { it.score }
    }

    // ---------- 1. filter + de-duplicate ----------
    private val SKIP = Regex(
        "(?i)(wichtigste des tages|das wichtigste in kürze|news-briefing|briefing|newsletter|republik heute|diese woche|podcast|" +
            "quiz|rätsel|horoskop|kreuzworträtsel|gewinnspiel|liveticker zum nachlesen|sponsored|anzeige|promotion|werbung)")
    private val SKIP_URL = Regex("(?i)(/werbung/|/sponsored|/promo|republik-heute|/podcast|/quiz|/newsletter)")

    private fun prepare(articles: List<Article>): List<Doc> {
        val minTime = now - maxAgeHours * 3_600_000L
        val seenUrl = HashSet<String>()
        val seenTitle = HashSet<String>()
        val out = ArrayList<Doc>()
        // unknown date: treat as 6 h old; future dates (weekly papers stamp their issue date): now
        val norm = articles.map { a -> when { a.published == 0L -> a.copy(published = now - 6 * 3_600_000L); a.published > now -> a.copy(published = now); else -> a } }
        for (a in norm.sortedByDescending { it.published }) {
            if (a.published != 0L && a.published < minTime) continue
            if (SKIP.containsMatchIn(a.title) || SKIP_URL.containsMatchIn(a.url)) continue
            val u = a.url.substringBefore('?').substringBefore('#').trimEnd('/')
            val tk = a.sourceId + "|" + Classifier.fold(a.title)
            if (!seenUrl.add(u) || !seenTitle.add(tk)) continue
            val lang = Sources.lang(a.sourceId)
            val terms = Text.terms(a.title, lang).let { it + it } + Text.terms(a.teaser, lang).take(60)
            if (terms.size < 3) continue
            out += Doc(a, terms, lang = lang)
        }
        return out
    }

    // ---------- 3. clustering ----------
    private fun cluster(docs: List<Doc>): List<Cluster> {
        val clusters = ArrayList<Cluster>()
        // inverted index term -> clusters, so each article is only compared with clusters sharing a term
        val index = HashMap<String, MutableSet<Int>>()
        for (d in docs) {
            val cand = HashSet<Int>()
            for (t in d.v.w.keys) index[t]?.let { cand += it }
            var best = -1
            var bestSim = 0.0
            for (ci in cand) {
                val c = clusters[ci]
                if (c.docs[0].lang != d.lang) continue
                val newest = c.docs.maxOf { it.a.published }
                if (newest != 0L && d.a.published != 0L && kotlin.math.abs(newest - d.a.published) > 48 * 3_600_000L) continue
                val s = c.centroid.dot(d.v)
                if (s > bestSim) { bestSim = s; best = ci }
            }
            if (best >= 0 && bestSim >= joinThreshold) {
                clusters[best].add(d)
                for (t in d.v.w.keys) index.getOrPut(t) { HashSet() } += best
            } else {
                clusters += Cluster(mutableListOf(d), HashMap(d.v.w))
                for (t in d.v.w.keys) index.getOrPut(t) { HashSet() } += clusters.size - 1
            }
        }
        // merge pass: two clusters about the same event that formed separately
        val alive = clusters.toMutableList()
        var merged = true
        var rounds = 0
        while (merged && rounds++ < 3) {
            merged = false
            val multi = alive.sortedByDescending { it.docs.size }
            val removed = HashSet<Cluster>()
            for (i in multi.indices) {
                val a = multi[i]
                if (a in removed) continue
                for (j in i + 1 until multi.size) {
                    val b = multi[j]
                    if (b in removed || a.docs[0].lang != b.docs[0].lang) continue
                    if (a.centroid.dot(b.centroid) >= mergeThreshold) {
                        for (d in b.docs) a.add(d)
                        removed += b
                        merged = true
                    }
                }
            }
            alive.removeAll(removed)
        }
        return crossLanguage(alive)
    }

    /**
     * Same event in two languages (Swiss readers with German + French sources): texts share no vocabulary but
     * names. Clusters of different languages are merged when they share at least 3 names, 2 of them specific.
     */
    private fun crossLanguage(clusters: MutableList<Cluster>): MutableList<Cluster> {
        if (clusters.map { it.docs[0].lang }.distinct().size < 2) return clusters
        fun names(c: Cluster): Set<String> = c.docs.flatMap { d ->
            NAME.findAll(d.a.title + " " + d.a.teaser).map { Text.fold(it.value) }.filter { it.length >= 3 && it !in Text.stop(d.lang) }.toList()
        }.toSet()
        val big = clusters.filter { it.docs.map { d -> d.a.sourceId }.distinct().size >= 2 }.sortedByDescending { it.docs.size }
        val nameSets = big.associateWith { names(it) }
        val removed = HashSet<Cluster>()
        for (i in big.indices) {
            val a = big[i]
            if (a in removed) continue
            for (j in i + 1 until big.size) {
                val b = big[j]
                if (b in removed || b.docs[0].lang == a.docs[0].lang) continue
                val shared = nameSets[a]!!.intersect(nameSets[b]!!)
                val ta = a.docs.maxOf { it.a.published }
                val tb = b.docs.maxOf { it.a.published }
                if (shared.size >= 3 && shared.count { it !in GlobalSignal.GENERIC } >= 2 && kotlin.math.abs(ta - tb) < 36 * 3_600_000L) {
                    a.docs += b.docs   // centroid stays the one of the bigger cluster (its language)
                    removed += b
                }
            }
        }
        clusters.removeAll(removed)
        return clusters
    }

    private val NAME = Regex("\\b\\p{Lu}[\\p{L}'’\\-]{2,}")

    // ---------- 4. story ----------
    private fun toStory(docs: List<Doc>, centroid: Vec): Story {
        val lang = docs.groupingBy { it.lang }.eachCount().maxBy { it.value }.key
        // order: closest to the centroid first, one article per source before repeats
        val ordered = docs.sortedByDescending { it.v.dot(centroid) }
        val firstPerSource = ordered.distinctBy { it.a.sourceId }
        val articles = (firstPerSource + (ordered - firstPerSource.toSet())).map { it.a }

        val sources = articles.map { it.sourceId }.distinct().mapNotNull { Sources.get(it) }
        val leanVals = sources.map { it.leaning.value }
        val leaning = if (leanVals.isEmpty()) null else Leaning.of(leanVals.average())
        val spread = if (leanVals.isEmpty()) null else leanVals.min() to leanVals.max()

        val category = Classifier.category(articles)
        val region = Classifier.region(articles, home)
        val newest = articles.maxOf { if (it.published == 0L) now else it.published }

        // one vote per editorial group (Tamedia papers print the same article)
        val groups = sources.groupBy { it.group }.values.map { g -> g.first() }
        val weight = groups.sumOf { if (it.country == home) 1.0 else 0.8 }.let { if (groups.size == 1) it * 0.6 else it }
        val ageH = ((now - newest).coerceAtLeast(0)) / 3_600_000.0
        val fresh = 1.0 / (1.0 + ageH / 14.0)
        val topic = when (category) { Category.SPORT -> 0.6; Category.PANORAMA -> 0.7; Category.CULTURE -> 0.8; else -> 1.0 }
        // Swiss stories have fewer possible sources than world news covered by DE/AT media as well
        val homeBoost = if (region == app.pocketnews.data.Region.HOME) 1.3 else 1.0
        val score = homeBoost * (weight + 0.1 * (articles.size - groups.size).coerceAtMost(5)) * fresh * topic
        // importance for Switzerland: how many Swiss newsrooms cover it (foreign media count little)
        val chGroups = groups.count { it.country == home }
        val swissScore = (chGroups + 0.25 * (groups.size - chGroups)).let { if (groups.size == 1) it * 0.6 else it } *
            (if (region == app.pocketnews.data.Region.HOME) 1.2 else 1.0) * fresh * topic
        // importance worldwide: newsrooms in several countries; English media are added later by GlobalSignal
        val countries = sources.map { it.country }.distinct().size
        val globalScore = (groups.size * 0.6 + (countries - 1) * 1.0).let { if (groups.size == 1) it * 0.6 else it } *
            (if (region == app.pocketnews.data.Region.WORLD) 1.0 else 0.7) * fresh * topic

        // blind spot: a hard-news story covered by at least 4 independent groups, all on one side or the centre,
        // at least 2 clearly on that side (soft news like culture or sport is not a political blind spot)
        val hard = category !in setOf(Category.CULTURE, Category.SPORT, Category.PANORAMA)
        val blindspot = when {
            groups.size < 4 || !hard -> null
            sources.none { it.leaning.value > 0 } && sources.count { it.leaning.value < 0 } >= 2 -> app.pocketnews.data.Blindspot.RIGHT
            sources.none { it.leaning.value < 0 } && sources.count { it.leaning.value > 0 } >= 2 -> app.pocketnews.data.Blindspot.LEFT
            else -> null
        }
        val oldest = articles.minBy { if (it.published == 0L) now else it.published }
        return Story(
            id = app.pocketnews.Fmt.hex(oldest.url.substringBefore('?').hashCode()),
            shortTitle = ShortTitle.of(articles.filter { Sources.lang(it.sourceId) == lang }.map { it.title }.ifEmpty { articles.map { it.title } }, centroid, lang),
            headline = articles.first().title,
            articles = articles,
            category = category,
            region = region,
            leaning = leaning,
            leaningSpread = spread,
            score = score,
            swissScore = swissScore,
            globalScore = globalScore,
            newest = newest,
            teaserSummary = Summarizer.summarize(articles.filter { Sources.lang(it.sourceId) == lang }.map { Summarizer.Input(it.sourceId, it.teaser) }, centroid, maxSentences = 3, maxWords = 70),
            imageUrl = articles.firstNotNullOfOrNull { it.imageUrl },
            terms = centroid.w.entries.sortedByDescending { it.value }.take(30).associate { it.key to it.value },
            blindspot = blindspot,
        )
    }
}
