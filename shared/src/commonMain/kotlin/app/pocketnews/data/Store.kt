package app.pocketnews.data

import app.pocketnews.json.JSONArray
import app.pocketnews.json.JSONObject

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Hell"), DARK("Dunkel") }

/** Look of the app (colours, fonts, layout); see ui/Theme.kt. */
enum class ThemeStyle(val label: String) { KONTRAST("Kontrast"), FEUILLETON("Feuilleton"), MAGAZIN("Magazin"), TERMINAL("Terminal") }

/** User settings. */
data class Settings(
    /** sources switched on/off by the user; all others follow [Sources.defaultEnabled] */
    val sourceOverrides: Map<String, Boolean> = emptyMap(),
    /** null = from the phone's region */
    val country: Country? = null,
    /** "system", "de", "en", "fr" or "it" */
    val uiLang: String = "system",
    /** null = the app language (or the country's main language) */
    val newsLangs: Set<String>? = null,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val style: ThemeStyle = ThemeStyle.KONTRAST,
    val maxAgeHours: Int = 36,
    val dailyNotification: Boolean = false,
    val notifyHour: Int = 7,
    val hideSingleSource: Boolean = false,
    val hiddenCategories: Set<Category> = emptySet(),
    val showImages: Boolean = true,
    /** fetch English feeds (even when not shown) to see what is reported worldwide */
    val globalSignal: Boolean = true,
    /** own shares for the market box, e.g. "NESN.SW, UBSG.SW" */
    val watchlist: String = "",
    val showMarkets: Boolean = true,
    /** keyword alerts ("Naturschutz", "natur", "Klima Gipfel") */
    val alertWords: List<String> = emptyList(),
) {
    /** The background check runs when the daily report or keyword alerts are on. */
    val backgroundCheck: Boolean get() = dailyNotification || alertWords.isNotEmpty()

    /** Resolved app language. */
    val lang: String get() = uiLang.takeIf { it in LANGS } ?: systemLocale().language.takeIf { it in LANGS } ?: "en"

    /** Resolved home country. */
    val home: Country get() = country ?: Country.fromCode(systemLocale().country) ?: when (systemLocale().language) {
        "fr" -> Country.FR; "it" -> Country.IT; "en" -> Country.US; else -> Country.CH
    }

    /** Resolved news languages. */
    val langs: Set<String> get() = newsLangs?.takeIf { it.isNotEmpty() } ?: setOf(if (lang in home.langs) lang else home.langs.first())

    fun enabled(s: Source) = sourceOverrides[s.id] ?: Sources.defaultEnabled(s, home, langs)
    val enabledSources get() = Sources.all.filter { enabled(it) }

    /** Returns settings with [s] switched on/off (an override only when it differs from the default). */
    fun withSource(s: Source, on: Boolean): Settings {
        val def = Sources.defaultEnabled(s, home, langs)
        return copy(sourceOverrides = if (on == def) sourceOverrides - s.id else sourceOverrides + (s.id to on))
    }

    companion object {
        val LANGS = listOf("de", "en", "fr", "it")
        /** Replaceable in tests. */
        var systemLocale: () -> app.pocketnews.SysLocale = { app.pocketnews.systemLocale() }
    }
}

/**
 * Files in the app directory: fetched articles (cache), settings, read stories and extracted article texts.
 * Uses org.json (built into Android).
 */
class Store(private val dir: KFile) {
    private val articlesFile = KFile(dir, "articles.json")
    private val settingsFile = KFile(dir, "settings.json")
    private val readFile = KFile(dir, "read.json")
    private val textDir = KFile(dir, "texts").apply { mkdirs() }
    private val archiveFile = KFile(dir, "archive.json")
    private val savedFile = KFile(dir, "saved.json")
    private val widgetFile = KFile(dir, "widget.json")
    private val marketsFile = KFile(dir, "markets.json")

    // ---------- market quotes ----------
    fun saveQuotes(list: List<Quote>, at: Long) {
        val arr = JSONArray()
        for (q in list) arr.put(JSONObject().put("s", q.symbol).put("n", q.name).put("p", q.price).put("c", q.changePct)
            .put("cur", q.currency).put("cl", JSONArray(q.closes)).put("t", q.time))
        write(marketsFile, JSONObject().put("at", at).put("q", arr).toString())
    }

    fun loadQuotes(): Pair<List<Quote>, Long> = runCatching {
        val o = JSONObject(marketsFile.readText())
        val arr = o.getJSONArray("q")
        (0 until arr.length()).map { i ->
            val j = arr.getJSONObject(i)
            val cl = j.getJSONArray("cl")
            Quote(j.getString("s"), j.getString("n"), j.getDouble("p"), j.getDouble("c"), j.optString("cur"), (0 until cl.length()).map { cl.getDouble(it) }, j.optLong("t"))
        } to o.getLong("at")
    }.getOrElse { emptyList<Quote>() to 0L }

    // ---------- archive (7 days) and bookmarks ----------
    fun loadArchive(): List<ArchivedStory> = loadStories(archiveFile)
    fun saveArchive(list: List<ArchivedStory>) = saveStories(archiveFile, list)
    fun loadSaved(): List<ArchivedStory> = loadStories(savedFile)
    fun saveSaved(list: List<ArchivedStory>) = saveStories(savedFile, list)

    private fun loadStories(f: KFile): List<ArchivedStory> = runCatching {
        val arr = JSONArray(f.readText())
        (0 until arr.length()).mapNotNull { runCatching { Json.story(arr.getJSONObject(it)) }.getOrNull() }
    }.getOrElse { emptyList() }

    private fun saveStories(f: KFile, list: List<ArchivedStory>) {
        val arr = JSONArray()
        for (s in list) arr.put(Json.story(s))
        write(f, arr.toString())
    }

    // ---------- widget: top stories (id, title, tag) ----------
    data class WidgetItem(val id: String, val title: String, val tag: String)

    fun saveWidget(items: List<WidgetItem>, at: Long) {
        val arr = JSONArray()
        for (i in items) arr.put(JSONObject().put("id", i.id).put("t", i.title).put("g", i.tag))
        write(widgetFile, JSONObject().put("at", at).put("items", arr).toString())
    }

    fun loadWidget(): Pair<List<WidgetItem>, Long> = runCatching {
        val o = JSONObject(widgetFile.readText())
        val arr = o.getJSONArray("items")
        (0 until arr.length()).map { arr.getJSONObject(it).let { j -> WidgetItem(j.getString("id"), j.getString("t"), j.optString("g")) } } to o.getLong("at")
    }.getOrElse { emptyList<WidgetItem>() to 0L }

    // ---------- articles ----------
    fun saveArticles(list: List<Article>, fetchedAt: Long) {
        val arr = JSONArray()
        for (a in list) arr.put(Json.article(a))
        write(articlesFile, JSONObject().put("fetchedAt", fetchedAt).put("articles", arr).toString())
    }

    /** Cached articles and their fetch time, or null. */
    fun loadArticles(): Pair<List<Article>, Long>? = runCatching {
        val o = JSONObject(articlesFile.readText())
        val arr = o.getJSONArray("articles")
        val out = ArrayList<Article>(arr.length())
        for (i in 0 until arr.length()) out += Json.article(arr.getJSONObject(i))
        out to o.getLong("fetchedAt")
    }.getOrNull()

    // ---------- settings ----------
    fun loadSettings(): Settings = runCatching {
        val o = JSONObject(settingsFile.readText())
        Settings(
            sourceOverrides = buildMap {
                // 1.0/1.1 stored switched-off sources as a list
                o.optJSONArray("disabled")?.let { a -> for (i in 0 until a.length()) put(a.getString(i), false) }
                o.optJSONObject("sources")?.let { j -> for (k in j.keys()) put(k, j.getBoolean(k)) }
            },
            country = Country.fromCode(o.optString("country").ifEmpty { null }),
            uiLang = o.optString("uiLang", "system"),
            newsLangs = o.optJSONArray("newsLangs")?.let { a -> (0 until a.length()).map { a.getString(it) }.filter { it in Settings.LANGS }.toSet() }?.takeIf { it.isNotEmpty() },
            theme = ThemeMode.entries.firstOrNull { it.name == o.optString("theme") } ?: ThemeMode.SYSTEM,
            style = ThemeStyle.entries.firstOrNull { it.name == o.optString("style") } ?: ThemeStyle.KONTRAST,
            maxAgeHours = o.optInt("maxAge", 36),
            dailyNotification = o.optBoolean("notify", false),
            notifyHour = o.optInt("notifyHour", 7),
            hideSingleSource = o.optBoolean("hideSingle", false),
            hiddenCategories = o.optJSONArray("hiddenCats")?.let { a -> (0 until a.length()).mapNotNull { i -> Category.entries.firstOrNull { it.name == a.getString(i) } }.toSet() } ?: emptySet(),
            showImages = o.optBoolean("images", true),
            globalSignal = o.optBoolean("global", true),
            watchlist = o.optString("watch", ""),
            showMarkets = o.optBoolean("markets", true),
            alertWords = o.optJSONArray("alerts")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
        )
    }.getOrElse { Settings() }

    fun saveSettings(s: Settings) {
        write(settingsFile, JSONObject().apply {
            put("sources", JSONObject().apply { s.sourceOverrides.entries.sortedBy { it.key }.forEach { (k, v) -> put(k, v) } })
            s.country?.let { put("country", it.name) }
            put("uiLang", s.uiLang); put("theme", s.theme.name); put("style", s.style.name)
            s.newsLangs?.let { put("newsLangs", JSONArray(it.sorted())) }
            put("maxAge", s.maxAgeHours); put("notify", s.dailyNotification); put("notifyHour", s.notifyHour)
            put("hideSingle", s.hideSingleSource); put("hiddenCats", JSONArray(s.hiddenCategories.map { it.name }.sorted()))
            put("images", s.showImages); put("global", s.globalSignal); put("watch", s.watchlist); put("markets", s.showMarkets); put("alerts", JSONArray(s.alertWords))
        }.toString())
    }

    // ---------- read stories (story id -> time read), kept 7 days ----------
    fun loadRead(): Map<String, Long> = runCatching {
        val o = JSONObject(readFile.readText())
        o.keys().asSequence().associateWith { o.getLong(it) }
    }.getOrElse { emptyMap() }

    fun saveRead(m: Map<String, Long>, now: Long = app.pocketnews.nowMillis()) {
        val o = JSONObject()
        for ((k, v) in m) if (now - v < 7 * 86_400_000L) o.put(k, v)
        write(readFile, o.toString())
    }

    // ---------- extracted article texts ----------
    private fun textFile(url: String) = KFile(textDir, app.pocketnews.Fmt.hex(url.hashCode()) + ".txt")
    fun loadText(url: String): String? = textFile(url).takeIf { it.exists() }?.readText()
    fun saveText(url: String, text: String) = write(textFile(url), text)

    /** Deletes cached article texts older than 3 days. */
    fun prune(now: Long = app.pocketnews.nowMillis()) {
        textDir.listFiles()?.forEach { if (now - it.lastModified() > 3 * 86_400_000L) it.delete() }
    }

    private fun write(f: KFile, s: String) = f.writeAtomic(s)
}

/** JSON form of articles and archived stories. */
object Json {
    fun article(a: Article): JSONObject = JSONObject().apply {
        put("s", a.sourceId); put("t", a.title); put("d", a.teaser); put("u", a.url); put("p", a.published)
        a.imageUrl?.let { put("i", it) }; a.feedCategory?.let { put("c", it) }
        a.hint?.let { put("h", it.name) }; a.regionHint?.let { put("r", it.name) }
    }

    fun article(a: JSONObject) = Article(
        a.getString("s"), a.getString("t"), a.optString("d"), a.getString("u"), a.optLong("p"),
        a.optString("i").ifEmpty { null }, a.optString("c").ifEmpty { null },
        a.optString("h").ifEmpty { null }?.let { n -> Category.entries.firstOrNull { it.name == n } },
        a.optString("r").ifEmpty { null }?.let { Region.parse(it) },
    )

    fun story(s: ArchivedStory): JSONObject = JSONObject().apply {
        put("id", s.id); put("day", s.day); put("first", s.firstSeen); put("title", s.shortTitle)
        put("cat", s.category.name); put("reg", s.region.name)
        put("sum", JSONArray(s.summary))
        put("arts", JSONArray().apply { s.articles.forEach { put(article(it)) } })
        put("terms", JSONObject().apply { s.terms.forEach { (k, v) -> put(k, v) } })
    }

    fun story(o: JSONObject): ArchivedStory {
        val sum = o.getJSONArray("sum")
        val arts = o.getJSONArray("arts")
        val terms = o.getJSONObject("terms")
        return ArchivedStory(
            o.getString("id"), o.getString("day"), o.getLong("first"), o.getString("title"),
            Category.valueOf(o.getString("cat")), Region.parse(o.getString("reg")),
            (0 until sum.length()).map { sum.getString(it) },
            (0 until arts.length()).map { article(arts.getJSONObject(it)) },
            terms.keys().asSequence().associateWith { terms.getDouble(it) },
        )
    }
}
