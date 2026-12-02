package app.pocketnews.data

/** Political leaning of a source, rough classification (left = -2 … right = +2). */
enum class Leaning(val value: Int, val label: String) {
    LEFT(-2, "Links"), CENTER_LEFT(-1, "Mitte-links"), CENTER(0, "Mitte"), CENTER_RIGHT(1, "Mitte-rechts"), RIGHT(2, "Rechts");

    companion object {
        fun of(v: Double): Leaning = when {
            v <= -1.5 -> LEFT
            v <= -0.5 -> CENTER_LEFT
            v < 0.5 -> CENTER
            v < 1.5 -> CENTER_RIGHT
            else -> RIGHT
        }
    }
}

/** HOME = about the user's country (or, for a feed hint, about the source's own country); WORLD = abroad. */
enum class Region { HOME, WORLD;
    companion object {
        /** Archive files of 1.0/1.1 stored "CH" for home. */
        fun parse(s: String) = if (s == "CH" || s == "HOME") HOME else WORLD
    }
}

/** Countries with sources and an own home ranking. [label] is the German UI key (translated with tr). */
enum class Country(val label: String, val code: String, val langs: List<String>) {
    CH("Schweiz", "CH", listOf("de", "fr", "it")), DE("Deutschland", "DE", listOf("de")), AT("Österreich", "AT", listOf("de")),
    FR("Frankreich", "FR", listOf("fr")), IT("Italien", "IT", listOf("it")), UK("Grossbritannien", "GB", listOf("en")),
    US("USA", "US", listOf("en")), INT("International", "", listOf("en"));

    companion object {
        val selectable = listOf(CH, DE, AT, FR, IT, UK, US)
        fun fromCode(c: String?): Country? = selectable.firstOrNull { it.code.equals(c, true) || it.name.equals(c, true) }
    }
}

enum class Category(val label: String) {
    POLITICS("Politik"), ECONOMY("Wirtschaft"), SCIENCE("Wissenschaft"), TECH("Technik"), HEALTH("Gesundheit"),
    CLIMATE("Klima & Umwelt"), SOCIETY("Gesellschaft"), CRIME("Justiz & Kriminalität"), CULTURE("Kultur"), SPORT("Sport"),
    PANORAMA("Panorama")
}

data class Feed(val url: String, val hint: Category? = null, val region: Region? = null)

data class Source(
    val id: String,
    val name: String,
    val country: Country,
    val leaning: Leaning,
    val feeds: List<Feed>,
    val lang: String = "de",
    /** English world feeds used in the background for the worldwide ranking. */
    val signal: Boolean = false,
    /** Editorial group: sources sharing their articles (Tamedia papers) count once in the ranking. */
    val group: String = id,
)

/** One article from a feed. */
data class Article(
    val sourceId: String,
    val title: String,
    val teaser: String,
    val url: String,
    val published: Long,          // epoch millis, 0 = unknown
    val imageUrl: String? = null,
    val feedCategory: String? = null,   // category text from the feed (e.g. "Wirtschaft")
    val hint: Category? = null,          // category of the feed section
    val regionHint: Region? = null,
)

/** Only sources of one side report a story: the other side's "blind spot". */
enum class Blindspot(val label: String, val explain: String) {
    RIGHT("Blindspot rechts", "Nur linke und mittige Medien berichten darüber."),
    LEFT("Blindspot links", "Nur rechte und mittige Medien berichten darüber."),
}

/** A news story: one or more articles from different sources about the same event. */
data class Story(
    val id: String,
    val shortTitle: String,
    val headline: String,
    val articles: List<Article>,
    val category: Category,
    val region: Region,
    val leaning: Leaning?,           // average leaning of the covering sources (null = unknown)
    val leaningSpread: Pair<Int, Int>?, // min/max leaning value of covering sources
    val score: Double,
    val swissScore: Double = score,
    val globalScore: Double = score,
    /** English-language outlets (BBC, NYT, …) that report the same story: sign of worldwide relevance. */
    val worldwide: List<String> = emptyList(),
    val newest: Long,
    val teaserSummary: List<String>,  // quick summary from the feed teasers
    val imageUrl: String?,
    val terms: Map<String, Double> = emptyMap(),   // strongest centroid terms, for linking stories across days
    val blindspot: Blindspot? = null,
    /** Earlier days of the same story (oldest first), set by [app.pocketnews.data.Archive]. */
    val earlier: List<ArchivedStory> = emptyList(),
) {
    val sourceCount get() = articles.map { it.sourceId }.distinct().size
}

/** A story as kept in the 7-day archive (history, search, bookmarks). */
data class ArchivedStory(
    val id: String,
    val day: String,                // yyyy-MM-dd, first seen
    val firstSeen: Long,
    val shortTitle: String,
    val category: Category,
    val region: Region,
    val summary: List<String>,
    val articles: List<Article>,
    val terms: Map<String, Double>,
)
