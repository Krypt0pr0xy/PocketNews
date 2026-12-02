package app.pocketnews.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pocketnews.AppState
import app.pocketnews.tr
import app.pocketnews.Screen
import app.pocketnews.data.DailyReport
import app.pocketnews.data.Markets
import app.pocketnews.data.Quote
import app.pocketnews.data.ReportItem

private val Up = Color(0xFF2EA66F)
private val Down = Color(0xFFE5534B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(a: AppState) {
    val r = a.report()
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Tagesbericht"), maxLines = 1, softWrap = false) },
                navigationIcon = { IconButton(onClick = { a.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Zurück")) } },
                actions = {
                    IconButton(onClick = { shareText(context, tr("Tagesbericht"), r.text(today(), a.settings.home)) }) { Icon(Icons.Filled.Share, contentDescription = tr("Bericht teilen")) }
                },
            )
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(today(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    tr("Stand {0} · aus {1} Meldungen", time(a.fetchedAt), a.stories.size), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SearchBox { a.go(Screen.SEARCH) }
                if (r.isEmpty) Text(tr("Noch keine News geladen."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                ReportSection(a, tr("In Kürze"), r.inBrief, numbered = true)
                ReportSection(a, tr("{0} – am wichtigsten fürs Land", tr(a.settings.home.label)), r.swiss)
                ReportSection(a, tr("Welt – weltweit am meisten beachtet"), r.world)
                if (r.quotes.isNotEmpty()) Markets(a, r)
                r.blindspot?.let { ReportSection(a, tr("Blindspot des Tages"), listOf(it)) }
                if (r.updates.isNotEmpty()) ReportSection(a, tr("Geht weiter"), r.updates)
                Text(
                    tr("Automatisch erstellt aus den Meldungen von heute. „Welt“ zählt Redaktionen in mehreren Ländern (inkl. englischer Medien), „{0}“ Redaktionen im Land. Kurse: Yahoo Finance, ohne Gewähr.", tr(a.settings.home.label)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
                )
            }
        }
    }
}

@Composable
fun SearchBox(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClickLabel = tr("Suchen"), onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(10.dp))
        Text(tr("News der letzten 7 Tage durchsuchen"), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Heading(t: String) {
    Text(t, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ReportSection(a: AppState, title: String, items: List<ReportItem>, numbered: Boolean = false) {
    if (items.isEmpty()) return
    Heading(title)
    for ((i, it) in items.withIndex()) {
        Row(Modifier.fillMaxWidth().clickableRow { a.open(it.story) }.padding(vertical = 4.dp)) {
            Text(
                if (numbered) "${i + 1}" else "•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
                modifier = Modifier.widthIn(min = 22.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(it.story.shortTitle, fontWeight = FontWeight.SemiBold)
                if (it.line.isNotEmpty()) Text(it.line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val meta = buildList {
                    add(tr(it.story.category.label))
                    add(sourcesLabel(it.story.sourceCount))
                    if (it.story.worldwide.isNotEmpty()) add(tr("auch in {0} englischen Medien", it.story.worldwide.size))
                }.joinToString(" · ")
                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Markets(a: AppState, r: DailyReport) {
    Heading(tr("Börse"))
    if (r.marketSummary.isNotEmpty()) Text(r.marketSummary, style = MaterialTheme.typography.bodyLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (q in r.quotes) QuoteChip(q)
    }
    r.marketStory?.let { m ->
        Row(Modifier.fillMaxWidth().clickableRow { a.open(m.story) }.padding(vertical = 4.dp)) {
            Text(tr("Dazu:") + " ", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(m.story.shortTitle, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun QuoteChip(q: Quote) {
    val c = if (q.changePct >= 0) Up else Down
    Column(
        Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(tr(q.name), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        Text(Markets.price(q), fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        Text(Markets.pct(q.changePct), color = c, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

/** Shares plain text with any app. */
fun shareText(context: android.content.Context, subject: String, text: String) {
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
        .putExtra(android.content.Intent.EXTRA_SUBJECT, subject).putExtra(android.content.Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(android.content.Intent.createChooser(send, tr("Teilen")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
