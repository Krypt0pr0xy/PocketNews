package app.pocketnews.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.pocketnews.AppState
import app.pocketnews.tr
import app.pocketnews.data.Archive
import app.pocketnews.data.ArchivedStory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListScaffold(a: AppState, title: String, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                title = { Text(title, maxLines = 1, softWrap = false) },
                navigationIcon = { IconButton(onClick = { a.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Zurück")) } },
            )
        },
        content = content,
    )
}

@Composable
private fun ArchivedList(a: AppState, items: List<ArchivedStory>, header: @Composable () -> Unit, empty: String) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item { header() }
        if (items.isEmpty()) item { Text(empty, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(12.dp)) }
        items(items, key = { it.id }) { e ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(dayLabel(e.day), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
                StoryCard(null, Archive.toStory(e), read = false, now = a.now(), images = a.settings.showImages, home = a.settings.home) { a.open(e) }
            }
        }
    }
}

@Composable
fun SearchScreen(a: AppState) {
    val focus = remember { FocusRequester() }
    ListScaffold(a, tr("Suchen")) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            ArchivedList(a, a.results, header = {
                OutlinedTextField(
                    value = a.query, onValueChange = { a.search(it) },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    placeholder = { Text(tr("Stichwort, Person, Ort, Quelle …")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    trailingIcon = { if (a.query.isNotEmpty()) IconButton(onClick = { a.search("") }) { Icon(Icons.Filled.Close, contentDescription = tr("Leeren")) } },
                )
            }, empty = if (a.query.isBlank()) tr("Durchsucht die Meldungen der letzten 7 Tage und die Merkliste.") else tr("Nichts gefunden."))
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

@Composable
fun SavedScreen(a: AppState) {
    ListScaffold(a, tr("Merkliste")) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            ArchivedList(a, a.saved.toList(), header = {}, empty = tr("Noch nichts gemerkt. In einer Meldung oben auf das Lesezeichen tippen."))
        }
    }
}
