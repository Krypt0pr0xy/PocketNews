package app.pocketnews.ui

import androidx.compose.foundation.clickable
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
import app.pocketnews.Filter
import app.pocketnews.Screen
import app.pocketnews.data.Story
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(a: AppState) {
    val list = a.visibleStories()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PocketNews", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                actions = {
                    IconButton(onClick = { a.go(Screen.SEARCH) }) { Icon(Icons.Filled.Search, contentDescription = "Suchen") }
                    IconButton(onClick = { a.go(Screen.SAVED) }) { Icon(Icons.Filled.Bookmarks, contentDescription = "Merkliste") }
                    IconButton(onClick = { a.go(Screen.SETTINGS) }) { Icon(Icons.Filled.Settings, contentDescription = "Einstellungen") }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (a.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(
                today() + if (a.fetchedAt != 0L) " · Stand ${time(a.fetchedAt)}" else "",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (f in a.availableFilters()) FilterChip(selected = a.filter == f, onClick = { a.filter = f }, label = { Text(f.label, maxLines = 1, softWrap = false) })
            }
            PullToRefreshBox(isRefreshing = a.loading, onRefresh = { a.refresh() }, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    a.error?.let { item { Notice(it) } }
                    if (a.failedSources.isNotEmpty()) item { Notice("Nicht erreichbar: " + a.failedSources.joinToString()) }
                    if (list.isEmpty() && !a.loading && a.error == null) item { Notice(if (a.stories.isEmpty()) "Noch keine News. Zum Laden nach unten ziehen." else "Keine Meldungen in diesem Filter.") }
                    itemsIndexed(list, key = { _, s -> s.id }) { i, s -> StoryCard(i + 1, s, read = s.id in a.read, now = a.now(), images = a.settings.showImages) { a.open(s) } }
                    if (a.filter == Filter.Blindspot) item { Notice("Meldungen, über die nur Medien einer Seite (plus Mitte) berichten.") }
                    if (list.isNotEmpty()) item {
                        Text(
                            "Stand ${time(a.fetchedAt)} · ${a.stories.sumOf { it.articles.size }} Artikel aus ${a.settings.enabledSources.size} Quellen gebündelt",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Notice(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(12.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoryCard(rank: Int?, s: Story, read: Boolean, now: Long, images: Boolean, onClick: () -> Unit) {
    // thumbnails only where the title keeps enough room (long German compounds must not break)
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenWidthDp / it.fontScale >= 380 }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).alpha(if (read) 0.55f else 1f),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.padding(12.dp)) {
            if (rank != null) Text(
                "$rank", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.widthIn(min = 28.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(s.shortTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.size(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Tag(s.category.label, categoryColor(s.category))
                    Tag(s.region.label, regionColor(s.region))
                    s.leaning?.let { Tag(it.label, leaningColor(it)) }
                    s.blindspot?.let { Tag(it.label, BlindspotColor) }
                    if (s.earlier.isNotEmpty()) Tag("Fortsetzung", MaterialTheme.colorScheme.primary)
                    Box(Modifier.align(Alignment.CenterVertically)) {
                        Text(
                            "${s.sourceCount} ${if (s.sourceCount == 1) "Quelle" else "Quellen"} · ${ago(s.newest, now)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
            if (images && wide && s.imageUrl != null) RemoteImage(
                s.imageUrl, null, Modifier.padding(start = 10.dp).size(64.dp), RoundedCornerShape(8.dp), maxPx = 200,
            )
        }
    }
}

private val DAY = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)
private val HM = DateTimeFormatter.ofPattern("HH:mm", Locale.GERMAN)
fun today(): String = DAY.format(Instant.now().atZone(ZoneId.systemDefault()))
fun time(t: Long): String = if (t == 0L) "–" else HM.format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()))

fun ago(t: Long, now: Long): String {
    val ref = if (now == 0L) System.currentTimeMillis() else now
    val m = ((ref - t) / 60_000).coerceAtLeast(0)
    return when {
        m < 60 -> "vor $m min"
        m < 24 * 60 -> "vor ${m / 60} h"
        else -> "vor ${m / (24 * 60)} T"
    }
}

/** For screens that need the click semantics of a whole row. */
fun Modifier.clickableRow(onClick: () -> Unit) = this.clickable(onClick = onClick)
