package app.pocketnews.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.defaultMinSize
import app.pocketnews.Fmt
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pocketnews.AppState
import app.pocketnews.I18n
import app.pocketnews.tr
import app.pocketnews.Filter
import app.pocketnews.Screen
import app.pocketnews.data.Story

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(a: AppState) {
    val list = a.visibleStories()
    Scaffold(
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                title = { Text("PocketNews", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                actions = {
                    IconButton(onClick = { a.go(Screen.SEARCH) }) { Icon(Icons.Filled.Search, contentDescription = tr("Suchen")) }
                    IconButton(onClick = { a.go(Screen.SAVED) }) { Icon(Icons.Filled.Bookmarks, contentDescription = tr("Merkliste")) }
                    IconButton(onClick = { a.go(Screen.SETTINGS) }) { Icon(Icons.Filled.Settings, contentDescription = tr("Einstellungen")) }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (a.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(
                today() + if (a.fetchedAt != 0L) " · " + tr("Stand {0}", time(a.fetchedAt)) else "",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (f in a.availableFilters()) FilterChip(selected = a.filter == f, onClick = { a.filter = f }, label = { Text(f.label(a.settings.home), maxLines = 1, softWrap = false) })
            }
            PullToRefreshBox(isRefreshing = a.loading, onRefresh = { a.refresh() }, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(if (LocalSpec.current.layout == ListLayout.LIST) 0.dp else 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (a.stories.isNotEmpty() && a.filter == Filter.All) item { ReportBanner(a) }
                    a.error?.let { item { Notice(it) } }
                    if (a.failedSources.isNotEmpty()) item { Notice(tr("Nicht erreichbar: {0}", a.failedSources.joinToString())) }
                    if (list.isEmpty() && !a.loading && a.error == null) item { Notice(if (a.stories.isEmpty()) tr("Noch keine News. Zum Laden nach unten ziehen.") else tr("Keine Meldungen in diesem Filter.")) }
                    itemsIndexed(list, key = { _, s -> s.id }) { i, s -> StoryCard(i + 1, s, read = s.id in a.read, now = a.now(), images = a.settings.showImages, home = a.settings.home, alerts = a.settings.alertWords) { a.open(s) } }
                    if (a.filter == Filter.Blindspot) item { Notice(tr("Meldungen, über die nur Medien einer Seite (plus Mitte) berichten.")) }
                    if (list.isNotEmpty()) item {
                        Text(
                            tr("Stand {0} · {1} Artikel aus {2} Quellen gebündelt", time(a.fetchedAt), a.stories.sumOf { it.articles.size }, a.settings.enabledSources.size),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Entry to the daily report: market line and the top headline. */
@Composable
private fun ReportBanner(a: AppState) {
    val r = a.report()
    Card(
        onClick = { a.go(Screen.REPORT) },
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).padding(bottom = if (LocalSpec.current.layout == ListLayout.LIST) 8.dp else 0.dp),
        shape = MaterialTheme.shapes.medium,
        border = app.pocketnews.ui.cardBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tr("Tagesbericht"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(
                if (r.quotes.isNotEmpty()) tr("Das Wichtigste aus {0} und der Welt plus Börse", tr(a.settings.home.label)) else tr("Das Wichtigste aus {0} und der Welt", tr(a.settings.home.label)),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (r.marketSummary.isNotEmpty()) Text(r.marketSummary.substringBefore(". ").trimEnd('.') + ".", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Notice(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(12.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoryCard(rank: Int?, s: Story, read: Boolean, now: Long, images: Boolean, home: app.pocketnews.data.Country, alerts: List<String> = emptyList(), onClick: () -> Unit) {
    // thumbnails only where the title keeps enough room (long German compounds must not break)
    val wide = app.pocketnews.ui.screenWidthDp() / androidx.compose.ui.platform.LocalDensity.current.fontScale >= 380
    val sp = LocalSpec.current
    val cs = MaterialTheme.colorScheme
    val body: @Composable () -> Unit = {
        Row(Modifier.padding(if (sp.layout == ListLayout.LIST) PaddingValues(vertical = 14.dp, horizontal = 4.dp) else PaddingValues(12.dp))) {
            if (rank != null) Rank(rank, sp)
            Column(Modifier.weight(1f)) {
                Text(
                    s.shortTitle,
                    style = MaterialTheme.typography.titleMedium.copy(hyphens = androidx.compose.ui.text.style.Hyphens.Auto, fontSize = sp.titleSize.sp, lineHeight = (sp.titleSize * 1.3f).sp),
                    fontWeight = sp.titleWeight,
                )
                Spacer(Modifier.size(if (sp.layout == ListLayout.LIST) 8.dp else 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(if (sp.tags == TagLook.TEXT) 10.dp else 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Tag(tr(s.category.label), categoryColor(s.category))
                    Tag(regionLabel(s.region, home), regionColor(s.region))
                    s.leaning?.let { Tag(tr(it.label), leaningColor(it)) }
                    for (k in app.pocketnews.data.Alerts.matching(s, alerts)) Tag("🔔 $k", cs.secondary)
                    s.blindspot?.let { Tag(tr(it.label), BlindspotColor) }
                    if (s.earlier.isNotEmpty()) Tag(tr("Fortsetzung"), cs.primary)
                    Box(Modifier.align(Alignment.CenterVertically)) {
                        Text(
                            sourcesLabel(s.sourceCount) + " · " + ago(s.newest, now),
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
            if (images && wide && s.imageUrl != null) RemoteImage(
                s.imageUrl, null, Modifier.padding(start = 10.dp).size(if (sp.layout == ListLayout.LIST) 76.dp else 64.dp), MaterialTheme.shapes.small, maxPx = 200,
            )
        }
    }
    val mod = Modifier.fillMaxWidth().widthIn(max = 720.dp).alpha(if (read) 0.55f else 1f)
    when (sp.layout) {
        ListLayout.LIST -> Column(mod.clickable(onClick = onClick)) {
            body()
            androidx.compose.material3.HorizontalDivider(color = cs.outlineVariant)
        }
        ListLayout.STRIPE -> Card(
            onClick = onClick, modifier = mod, shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
        ) {
            val stripe = categoryColor(s.category)
            Box(Modifier.drawBehind { drawRect(stripe, size = androidx.compose.ui.geometry.Size(5.dp.toPx(), size.height)) }.padding(start = 5.dp)) { body() }
        }
        ListLayout.CARD -> Card(
            onClick = onClick, modifier = mod, shape = MaterialTheme.shapes.medium, border = cardBorder(),
            colors = CardDefaults.cardColors(
                containerColor = if (sp.tintCards) lerp(cs.surfaceContainer, categoryColor(s.category), 0.07f) else cs.surfaceContainer,
            ),
        ) { body() }
    }
}

@Composable
private fun Rank(rank: Int, sp: StyleSpec) {
    val cs = MaterialTheme.colorScheme
    when (sp.rank) {
        RankLook.PLAIN -> Text("$rank", style = MaterialTheme.typography.titleMedium, color = cs.primary, fontWeight = FontWeight.Bold, modifier = Modifier.widthIn(min = 28.dp))
        RankLook.PADDED -> Text(Fmt.two(rank), style = MaterialTheme.typography.titleMedium, color = cs.primary, modifier = Modifier.widthIn(min = 32.dp))
        RankLook.BIG -> Text(
            "$rank", style = MaterialTheme.typography.headlineMedium, color = cs.outline, fontWeight = FontWeight.Normal,
            modifier = Modifier.widthIn(min = 38.dp),
        )
        RankLook.BADGE -> Box(
            Modifier.padding(end = 10.dp).defaultMinSize(28.dp, 28.dp).background(cs.primary, androidx.compose.foundation.shape.CircleShape).padding(horizontal = 5.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) { Text("$rank", color = cs.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
    }
}

/** "Mittwoch, 2. Dezember" / "Wednesday 2 December" / "Mercredi 2 décembre" / "Mercoledì 2 dicembre" */
fun today(): String = app.pocketnews.Dates.dayName(app.pocketnews.Dates.localEpochDay(app.pocketnews.nowMillis()), I18n.lang)
fun dayLabel(day: String): String = app.pocketnews.Dates.parseIsoDay(day)?.let { app.pocketnews.Dates.dayName(it, I18n.lang) } ?: day
fun sourcesLabel(n: Int): String = if (n == 1) tr("1 Quelle") else tr("{0} Quellen", n)
fun time(t: Long): String = if (t == 0L) "–" else app.pocketnews.Dates.hm(t)

fun ago(t: Long, now: Long): String {
    val ref = if (now == 0L) app.pocketnews.nowMillis() else now
    val m = ((ref - t) / 60_000).coerceAtLeast(0)
    return when {
        m < 60 -> tr("vor {0} min", m)
        m < 24 * 60 -> tr("vor {0} h", m / 60)
        else -> tr("vor {0} T", m / (24 * 60))
    }
}

/** For screens that need the click semantics of a whole row. */
fun Modifier.clickableRow(onClick: () -> Unit) = this.clickable(onClick = onClick)
