package app.pocketnews.data

import app.pocketnews.algo.Summarizer
import app.pocketnews.tr
import app.pocketnews.algo.Classifier

/** One line of the daily report: story with a single explaining sentence. */
data class ReportItem(val story: Story, val line: String)

/** The daily report ("Tagesbericht"): the most important of the day in a few lines. */
data class DailyReport(
    val inBrief: List<ReportItem>,
    val swiss: List<ReportItem>,
    val world: List<ReportItem>,
    val blindspot: ReportItem?,
    val updates: List<ReportItem>,
    val quotes: List<Quote>,
    val marketSummary: String,
    val marketStory: ReportItem?,
) {
    val isEmpty get() = inBrief.isEmpty()

    /** Plain text for sharing. */
    fun text(date: String, home: Country = Country.CH): String = buildString {
        append(tr("Tagesbericht")).append(' ').append(date).append("\n\n").append(tr("In Kürze")).append('\n')
        inBrief.forEach { append("• ").append(it.story.shortTitle).append(": ").append(it.line).append('\n') }
        if (swiss.isNotEmpty()) { append('\n').append(tr(home.label)).append('\n'); swiss.forEach { append("• ").append(it.story.shortTitle).append('\n') } }
        if (world.isNotEmpty()) { append('\n').append(tr("Welt")).append('\n'); world.forEach { append("• ").append(it.story.shortTitle).append('\n') } }
        if (marketSummary.isNotEmpty()) append('\n').append(tr("Börse")).append('\n').append(marketSummary).append('\n')
        append("\n— ").append(tr("via PocketNews"))
    }

    companion object {
        private val MARKET = Regex("(?i)(börse|boerse|aktie|smi\\b|dax\\b|marktbericht|wall street|dow jones|nasdaq|leitzins|anleger|kurs|bourse|cac 40|actions|borsa|ftse|piazza affari|stocks|shares|markets?\\b)")

        fun line(s: Story): String {
            val first = s.teaserSummary.firstOrNull { Classifier.fold(it) != Classifier.fold(s.shortTitle) } ?: return ""
            return Summarizer.truncateWords(first, 28)
        }

        /** A report is about what matters: politics, economy, science … weigh more than culture, sport or panorama. */
        fun weight(c: Category) = when (c) {
            Category.POLITICS, Category.ECONOMY -> 1.2
            Category.SCIENCE, Category.HEALTH, Category.CLIMATE, Category.TECH -> 1.0
            Category.SOCIETY, Category.CRIME -> 0.85
            Category.CULTURE, Category.SPORT -> 0.5
            Category.PANORAMA -> 0.45
        }

        fun build(stories: List<Story>, quotes: List<Quote>, home: Country = Country.CH): DailyReport {
            fun item(s: Story) = ReportItem(s, line(s))
            val brief = stories.sortedByDescending { it.score * weight(it.category) }.take(3)
            val used = brief.map { it.id }.toSet()
            val swiss = stories.filter { it.region == Region.HOME && it.id !in used }.sortedByDescending { it.swissScore * weight(it.category) }.take(5)
            val world = stories.filter { it.region == Region.WORLD && it.id !in used }.sortedByDescending { it.globalScore * weight(it.category) }.take(5)
            val blind = stories.take(40).firstOrNull { it.blindspot != null }
            val updates = stories.take(40).filter { it.earlier.isNotEmpty() }.take(3)
            val market = stories.take(80).firstOrNull { s -> s.category == Category.ECONOMY && s.articles.any { MARKET.containsMatchIn(it.title) } }
            return DailyReport(
                brief.map(::item), swiss.map(::item), world.map(::item), blind?.let(::item), updates.map(::item),
                quotes, Markets.summary(quotes, home), market?.let(::item),
            )
        }
    }
}
