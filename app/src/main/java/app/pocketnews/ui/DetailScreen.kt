package app.pocketnews.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pocketnews.AppState
import app.pocketnews.tr
import app.pocketnews.data.Leaning
import app.pocketnews.net.Http
import app.pocketnews.data.Sources
import app.pocketnews.data.Story

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(a: AppState) {
    val s = a.selected ?: return
    val detail = a.details[s.id]
    val loadingDetail = a.detailLoading[s.id] == true
    val uri = LocalUriHandler.current
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr(s.category.label), maxLines = 1, softWrap = false) },
                navigationIcon = { IconButton(onClick = { a.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Zurück")) } },
                actions = {
                    val isSaved = a.isSaved(s.id)
                    IconButton(onClick = { a.toggleSaved(s) }) {
                        Icon(if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, contentDescription = if (isSaved) tr("Aus Merkliste entfernen") else tr("Merken"))
                    }
                    IconButton(onClick = { share(context, s, detail?.takeIf { !it.onlyNew }?.summary ?: s.teaserSummary) }) {
                        Icon(Icons.Filled.Share, contentDescription = tr("Teilen"))
                    }
                },
            )
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (a.settings.showImages && s.imageUrl != null) RemoteImage(
                    s.imageUrl, null, Modifier.fillMaxWidth().aspectRatio(16f / 9f), RoundedCornerShape(12.dp), maxPx = 900,
                )
                Text(s.shortTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (s.headline != s.shortTitle) Text(s.headline, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Tag(tr(s.category.label), categoryColor(s.category))
                    Tag(regionLabel(s.region, a.settings.home), regionColor(s.region))
                    s.leaning?.let { Tag(tr(it.label), leaningColor(it)) }
                    s.blindspot?.let { Tag(tr(it.label), BlindspotColor) }
                    if (s.earlier.isNotEmpty()) Tag(tr("Fortsetzung"), MaterialTheme.colorScheme.primary)
                }

                Section(if (detail?.onlyNew == true) tr("Neu seit {0}", dayLabel(s.earlier.last().day)) else tr("Zusammenfassung"))
                val sentences = detail?.summary ?: s.teaserSummary
                for (line in sentences) Row {
                    Text("•", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp))
                    Text(line, style = MaterialTheme.typography.bodyLarge)
                }
                if (loadingDetail) Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(tr("Artikel werden gelesen …"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
                }
                if (detail != null && detail.facts.isNotEmpty()) {
                    Section(tr("Zahlen"))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (f in detail.facts) FactChip(f.text, f.sources)
                    }
                }
                if (detail != null && detail.keywords.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (k in detail.keywords) Tag(k, MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (s.earlier.isNotEmpty()) {
                    Section(tr("Bisher"))
                    for (e in s.earlier.asReversed()) Column(Modifier.fillMaxWidth().clickableRow { a.open(e) }.padding(vertical = 4.dp)) {
                        Text(dayLabel(e.day), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        Text(e.shortTitle, fontWeight = FontWeight.SemiBold)
                        e.summary.firstOrNull()?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }

                Section(tr("Wer berichtet"))
                s.blindspot?.let { Text(tr(it.explain), style = MaterialTheme.typography.bodyMedium, color = BlindspotColor) }
                Spectrum(s)

                Section(tr("Quellen ({0})", s.articles.size))
                for (art in s.articles) {
                    val src = Sources.get(art.sourceId)
                    Column(
                        Modifier.fillMaxWidth().clickableRow { if (Http.isWebUrl(art.url)) runCatching { uri.openUri(art.url) } }.padding(vertical = 6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(Sources.name(art.sourceId), fontWeight = FontWeight.SemiBold)
                                src?.let { Tag(tr(it.leaning.label), leaningColor(it.leaning), Modifier.align(Alignment.CenterVertically)) }
                            }
                            Text(ago(art.published, a.now()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = tr("Artikel öffnen"), modifier = Modifier.padding(start = 6.dp).size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(art.title, style = MaterialTheme.typography.bodyMedium)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                val note = buildString {
                    append(tr("Automatisch zusammengefasst aus {0}", sourcesLabel(s.sourceCount)))
                    if (detail != null) append(" " + tr("({0} von {1} Artikeln vollständig lesbar)", detail.textsFound, detail.textsTried))
                    append(". " + tr("Die Sätze stammen aus den Originalartikeln. Links/Rechts: ungefähre Einordnung der Medien, nicht des einzelnen Artikels."))
                }
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 24.dp))
            }
        }
    }
}

@Composable
private fun FactChip(text: String, sources: Int) {
    Column(
        Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(text, fontWeight = FontWeight.SemiBold)
        Text(
            sourcesLabel(sources),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}


/** Shares title, summary and the first link as text (any app: messenger, mail, notes). */
fun share(context: android.content.Context, s: Story, summary: List<String>) {
    val text = buildString {
        append(s.shortTitle).append("\n\n")
        summary.forEach { append("• ").append(it).append('\n') }
        s.articles.firstOrNull()?.let { append('\n').append(it.url).append('\n') }
        append("— " + tr("via PocketNews"))
    }
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
        .putExtra(android.content.Intent.EXTRA_SUBJECT, s.shortTitle).putExtra(android.content.Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(android.content.Intent.createChooser(send, tr("Teilen")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
}

/** Left-right bar with one dot per covering source. */
@Composable
private fun Spectrum(s: Story) {
    val sources = s.articles.map { it.sourceId }.distinct().mapNotNull { Sources.get(it) }
    val counts = Leaning.entries.associateWith { l -> sources.count { it.leaning == l } }
    Column(Modifier.fillMaxWidth().semantics {
        contentDescription = tr("Spektrum") + ": " + Leaning.entries.filter { (counts[it] ?: 0) > 0 }.joinToString { "${tr(it.label)} ${counts[it]}" }
    }) {
        BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min = 24.dp)) {
            val w = maxWidth
            Row(Modifier.fillMaxWidth().height(8.dp).align(Alignment.Center)) {
                for (l in Leaning.entries) Box(Modifier.weight(1f).fillMaxSize().background(leaningColor(l).copy(alpha = 0.35f)))
            }
            for (l in Leaning.entries) {
                val n = counts[l] ?: 0
                if (n == 0) continue
                val center = w * ((l.ordinal + 0.5f) / Leaning.entries.size)
                Box(
                    Modifier.offset(x = center - 11.dp).align(Alignment.CenterStart).sizeIn(minWidth = 22.dp, minHeight = 22.dp)
                        .background(leaningColor(l), CircleShape).border(2.dp, MaterialTheme.colorScheme.background, CircleShape).padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("$n", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.background, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(tr("Links"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(tr("Mitte"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(tr("Rechts"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val missing = when {
            sources.size < 2 -> null
            sources.none { it.leaning.value < 0 } -> tr("Keine linke Quelle berichtet darüber.")
            sources.none { it.leaning.value > 0 } -> tr("Keine rechte Quelle berichtet darüber.")
            else -> null
        }
        missing?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
        Text(
            sources.joinToString(" · ") { it.name },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp),
        )
    }
}
