package app.pocketnews

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.pocketnews.data.Archive
import app.pocketnews.data.ArchivedStory
import app.pocketnews.data.Article
import app.pocketnews.data.Category
import app.pocketnews.data.NewsService
import app.pocketnews.data.Region
import app.pocketnews.data.Settings
import app.pocketnews.data.Store
import app.pocketnews.data.Story
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Filter of the story list. */
sealed class Filter(val label: String) {
    data object All : Filter("Alle")
    data object Blindspot : Filter("Blindspot")
    data object Updates : Filter("Fortsetzungen")
    data class ByRegion(val region: Region) : Filter(region.label)
    data class ByCategory(val category: Category) : Filter(category.label)
}

enum class Screen { HOME, DETAIL, SETTINGS, SEARCH, SAVED }

/** UI state of the app; all work runs in [scope]. */
class AppState(private val store: Store, val service: NewsService, private val scope: CoroutineScope, private val clock: () -> Long = System::currentTimeMillis) {
    var settings by mutableStateOf(store.loadSettings()); private set
    var stories by mutableStateOf<List<Story>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var fetchedAt by mutableStateOf(0L); private set
    var failedSources by mutableStateOf<List<String>>(emptyList()); private set
    var error by mutableStateOf<String?>(null); private set
    var filter by mutableStateOf<Filter>(Filter.All)
    var screen by mutableStateOf(Screen.HOME); private set
    private val backStack = ArrayList<Screen>()
    var selected by mutableStateOf<Story?>(null); private set
    val details = mutableStateMapOf<String, NewsService.Detail>()
    val detailLoading = mutableStateMapOf<String, Boolean>()
    val read = mutableStateMapOf<String, Long>().apply { putAll(store.loadRead()) }
    val saved = mutableStateListOf<ArchivedStory>().apply { addAll(store.loadSaved()) }
    var query by mutableStateOf("")
    var results by mutableStateOf<List<ArchivedStory>>(emptyList()); private set
    private var archive: List<ArchivedStory> = store.loadArchive()
    private val archiver = Archive()
    private var articles: List<Article> = emptyList()
    /** Story to open as soon as the list is there (tap on a widget line). */
    private var pendingOpen: String? = null

    fun now(): Long = clock()

    /** Shows the cache at once, then fetches when it is older than 20 minutes. */
    fun start() {
        scope.launch {
            val cached = withContext(Dispatchers.IO) { store.loadArticles() }
            if (cached != null) {
                articles = cached.first
                fetchedAt = cached.second
                rebuild()
            }
            if (clock() - fetchedAt > 20 * 60_000L) refresh()
        }
    }

    fun refreshIfOld() {
        if (fetchedAt != 0L && clock() - fetchedAt > 30 * 60_000L) refresh()
    }

    fun refresh() {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            try {
                val r = service.fetch(settings, clock())
                articles = r.articles
                fetchedAt = r.fetchedAt
                failedSources = r.failedSources
                if (r.articles.isEmpty()) error = "Keine News geladen. Internetverbindung prüfen."
                rebuild()
            } catch (e: Exception) {
                error = "Laden fehlgeschlagen: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                loading = false
            }
        }
    }

    private suspend fun rebuild() {
        val s = settings
        val a = articles
        val now = clock()
        val arch = archive
        val built = withContext(Dispatchers.Default) { archiver.link(service.digest(a, s, now), arch, now) }
        stories = built
        archive = archiver.record(arch, built, details.filterValues { !it.onlyNew }.mapValues { it.value.summary }, now)
        withContext(Dispatchers.IO) {
            store.saveArchive(archive)
            store.saveWidget(built.filter(::visible).take(6).map { Store.WidgetItem(it.id, it.shortTitle, it.category.label) }, now)
        }
        onStoriesChanged()
        pendingOpen?.let { id -> built.firstOrNull { it.id == id }?.let { pendingOpen = null; open(it) } }
    }

    private fun visible(it: Story) = it.category !in settings.hiddenCategories && (!settings.hideSingleSource || it.sourceCount > 1)

    /** Stories after the settings filters (hidden topics, single-source) and the selected chip. */
    fun visibleStories(): List<Story> {
        val base = stories.filter(::visible)
        return when (val f = filter) {
            Filter.All -> base
            Filter.Blindspot -> base.filter { it.blindspot != null }
            Filter.Updates -> base.filter { it.earlier.isNotEmpty() }
            is Filter.ByRegion -> base.filter { it.region == f.region }
            is Filter.ByCategory -> base.filter { it.category == f.category }
        }.take(MAX_STORIES)
    }

    fun availableFilters(): List<Filter> {
        val vis = stories.filter(::visible)
        val cats = vis.groupingBy { it.category }.eachCount()
        return listOf(Filter.All, Filter.ByRegion(Region.CH), Filter.ByRegion(Region.WORLD)) +
            listOfNotNull(Filter.Blindspot.takeIf { vis.any { it.blindspot != null } }, Filter.Updates.takeIf { vis.take(MAX_STORIES).any { it.earlier.isNotEmpty() } }) +
            Category.entries.filter { (cats[it] ?: 0) > 0 }.map { Filter.ByCategory(it) }
    }

    // ---------- navigation ----------
    fun go(s: Screen) {
        if (s == screen) return
        if (s == Screen.HOME) backStack.clear() else backStack += screen
        screen = s
    }

    fun back(): Boolean {
        if (screen == Screen.HOME) return false
        screen = backStack.removeLastOrNull() ?: Screen.HOME
        return true
    }

    fun open(story: Story) {
        selected = story
        go(Screen.DETAIL)
        read[story.id] = clock()
        scope.launch(Dispatchers.IO) { store.saveRead(HashMap(read), clock()) }
        if (story.id !in details && detailLoading[story.id] != true) {
            detailLoading[story.id] = true
            scope.launch {
                try {
                    val d = service.detail(story)
                    details[story.id] = d
                    if (!d.onlyNew) {   // keep the full summary for search, history and bookmarks
                        archive = archive.map { if (it.id == story.id) it.copy(summary = d.summary) else it }
                        val i = saved.indexOfFirst { it.id == story.id }
                        if (i >= 0) saved[i] = saved[i].copy(summary = d.summary)
                        withContext(Dispatchers.IO) { store.saveArchive(archive); store.saveSaved(saved.toList()) }
                    }
                } catch (_: Exception) {
                } finally {
                    detailLoading[story.id] = false
                }
            }
        }
    }

    fun open(a: ArchivedStory) = open(stories.firstOrNull { it.id == a.id } ?: Archive.toStory(a))

    /** From the widget: opens the story now or as soon as the list is loaded. */
    fun openById(id: String) {
        val s = stories.firstOrNull { it.id == id }
        if (s != null) open(s) else pendingOpen = id
    }

    // ---------- bookmarks ----------
    fun isSaved(id: String) = saved.any { it.id == id }

    fun toggleSaved(s: Story) {
        val i = saved.indexOfFirst { it.id == s.id }
        if (i >= 0) saved.removeAt(i)
        else saved.add(0, archiver.toArchived(s, clock(), details[s.id]?.takeIf { !it.onlyNew }?.summary))
        val copy = saved.toList()
        scope.launch(Dispatchers.IO) { store.saveSaved(copy) }
    }

    // ---------- search ----------
    fun search(q: String) {
        query = q
        val today = stories
        val arch = archive
        val sv = saved.toList()
        scope.launch { results = withContext(Dispatchers.Default) { archiver.search(q, today, arch, sv, clock()) } }
    }

    fun updateSettings(s: Settings) {
        val rebuildNeeded = s.disabledSources != settings.disabledSources || s.maxAgeHours != settings.maxAgeHours
        settings = s
        scope.launch {
            withContext(Dispatchers.IO) { store.saveSettings(s) }
            if (rebuildNeeded) rebuild()
        }
        onSettingsChanged(s)
    }

    /** Hooks for the activity (daily notification, widget). */
    var onSettingsChanged: (Settings) -> Unit = {}
    var onStoriesChanged: () -> Unit = {}

    /** For previews and UI tests. */
    fun setStoriesForTest(list: List<Story>, at: Long) { stories = list; fetchedAt = at }
    fun setDetailForTest(id: String, d: NewsService.Detail) { details[id] = d }

    companion object { const val MAX_STORIES = 60 }
}
