package app.pocketnews.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** User settings. */
data class Settings(
    val disabledSources: Set<String> = Sources.all.filter { !it.enabledByDefault }.map { it.id }.toSet(),
    val maxAgeHours: Int = 36,
    val dailyNotification: Boolean = false,
    val notifyHour: Int = 7,
    val hideSingleSource: Boolean = false,
    val hiddenCategories: Set<Category> = emptySet(),
    val showImages: Boolean = true,
) {
    fun enabled(s: Source) = s.id !in disabledSources
    val enabledSources get() = Sources.all.filter { enabled(it) }
}

/**
 * Files in the app directory: fetched articles (cache), settings, read stories and extracted article texts.
 * Uses org.json (built into Android).
 */
class Store(private val dir: File) {
    private val articlesFile = File(dir, "articles.json")
    private val settingsFile = File(dir, "settings.json")
    private val readFile = File(dir, "read.json")
    private val textDir = File(dir, "texts").apply { mkdirs() }
    private val archiveFile = File(dir, "archive.json")
    private val savedFile = File(dir, "saved.json")
    private val widgetFile = File(dir, "widget.json")

    // ---------- archive (7 days) and bookmarks ----------
    fun loadArchive(): List<ArchivedStory> = loadStories(archiveFile)
    fun saveArchive(list: List<ArchivedStory>) = saveStories(archiveFile, list)
    fun loadSaved(): List<ArchivedStory> = loadStories(savedFile)
    fun saveSaved(list: List<ArchivedStory>) = saveStories(savedFile, list)

    private fun loadStories(f: File): List<ArchivedStory> = runCatching {
        val arr = JSONArray(f.readText())
        (0 until arr.length()).mapNotNull { runCatching { Json.story(arr.getJSONObject(it)) }.getOrNull() }
    }.getOrElse { emptyList() }

    private fun saveStories(f: File, list: List<ArchivedStory>) {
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
            disabledSources = o.optJSONArray("disabled")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: Settings().disabledSources,
            maxAgeHours = o.optInt("maxAge", 36),
            dailyNotification = o.optBoolean("notify", false),
            notifyHour = o.optInt("notifyHour", 7),
            hideSingleSource = o.optBoolean("hideSingle", false),
            hiddenCategories = o.optJSONArray("hiddenCats")?.let { a -> (0 until a.length()).mapNotNull { i -> Category.entries.firstOrNull { it.name == a.getString(i) } }.toSet() } ?: emptySet(),
            showImages = o.optBoolean("images", true),
        )
    }.getOrElse { Settings() }

    fun saveSettings(s: Settings) {
        write(settingsFile, JSONObject().apply {
            put("disabled", JSONArray(s.disabledSources.sorted()))
            put("maxAge", s.maxAgeHours); put("notify", s.dailyNotification); put("notifyHour", s.notifyHour)
            put("hideSingle", s.hideSingleSource); put("hiddenCats", JSONArray(s.hiddenCategories.map { it.name }.sorted()))
            put("images", s.showImages)
        }.toString())
    }

    // ---------- read stories (story id -> time read), kept 7 days ----------
    fun loadRead(): Map<String, Long> = runCatching {
        val o = JSONObject(readFile.readText())
        o.keys().asSequence().associateWith { o.getLong(it) }
    }.getOrElse { emptyMap() }

    fun saveRead(m: Map<String, Long>, now: Long = System.currentTimeMillis()) {
        val o = JSONObject()
        for ((k, v) in m) if (now - v < 7 * 86_400_000L) o.put(k, v)
        write(readFile, o.toString())
    }

    // ---------- extracted article texts ----------
    private fun textFile(url: String) = File(textDir, Integer.toHexString(url.hashCode()) + ".txt")
    fun loadText(url: String): String? = textFile(url).takeIf { it.exists() }?.readText()
    fun saveText(url: String, text: String) = write(textFile(url), text)

    /** Deletes cached article texts older than 3 days. */
    fun prune(now: Long = System.currentTimeMillis()) {
        textDir.listFiles()?.forEach { if (now - it.lastModified() > 3 * 86_400_000L) it.delete() }
    }

    @Synchronized
    private fun write(f: File, s: String) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(s)
        tmp.renameTo(f)
    }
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
        a.optString("r").ifEmpty { null }?.let { n -> Region.entries.firstOrNull { it.name == n } },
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
            Category.valueOf(o.getString("cat")), Region.valueOf(o.getString("reg")),
            (0 until sum.length()).map { sum.getString(it) },
            (0 until arts.length()).map { article(arts.getJSONObject(it)) },
            terms.keys().asSequence().associateWith { terms.getDouble(it) },
        )
    }
}
