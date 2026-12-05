package app.pocketnews.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.InputChip
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.size
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pocketnews.AppState
import app.pocketnews.tr
import app.pocketnews.data.Category
import app.pocketnews.data.Country
import app.pocketnews.data.Settings
import app.pocketnews.data.ThemeMode
import app.pocketnews.data.Sources

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(a: AppState) {
    val st = a.settings
    Scaffold(
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                title = { Text(tr("Einstellungen"), maxLines = 1, softWrap = false) },
                navigationIcon = { IconButton(onClick = { a.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Zurück")) } },
            )
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Header(tr("Design"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (t in app.pocketnews.data.ThemeStyle.entries) FilterChip(
                        selected = st.style == t, onClick = { a.updateSettings(st.copy(style = t)) },
                        label = { Text(tr(t.label), maxLines = 1, softWrap = false) },
                    )
                }

                Header(tr("Darstellung"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (t in ThemeMode.entries) FilterChip(
                        selected = st.theme == t, onClick = { a.updateSettings(st.copy(theme = t)) },
                        label = { Text(tr(t.label), maxLines = 1, softWrap = false) },
                    )
                }

                Header(tr("Sprache der App"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (l in listOf("system") + Settings.LANGS) FilterChip(
                        selected = st.uiLang == l, onClick = { a.updateSettings(st.copy(uiLang = l)) },
                        label = { Text(langName(l), maxLines = 1, softWrap = false) },
                    )
                }

                Header(tr("Land"))
                Text(tr("Bestimmt die Quellen, die Rangliste „Inland“ und die Börse."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (c in Country.selectable) FilterChip(
                        selected = st.home == c,
                        // a new country starts with its default sources
                        onClick = { a.updateSettings(st.copy(country = c, newsLangs = null, sourceOverrides = emptyMap())) },
                        label = { Text(tr(c.label), maxLines = 1, softWrap = false) },
                    )
                }

                Header(tr("Sprachen der News"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (l in Settings.LANGS) {
                        val on = l in st.langs
                        FilterChip(
                            selected = on,
                            onClick = {
                                val next = if (on) st.langs - l else st.langs + l
                                if (next.isNotEmpty()) a.updateSettings(st.copy(newsLangs = next, sourceOverrides = emptyMap()))
                            },
                            label = { Text(langName(l), maxLines = 1, softWrap = false) },
                        )
                    }
                }

                Header(tr("Zeitraum"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (h in listOf(12, 24, 36, 48)) FilterChip(
                        selected = st.maxAgeHours == h, onClick = { a.updateSettings(st.copy(maxAgeHours = h)) },
                        label = { Text(tr("{0} Stunden", h), maxLines = 1, softWrap = false) },
                    )
                }
                Toggle(tr("Nur Meldungen mit mehreren Quellen"), tr("Einzelmeldungen ausblenden"), st.hideSingleSource) {
                    a.updateSettings(st.copy(hideSingleSource = it))
                }

                Toggle(tr("Bilder anzeigen"), tr("Vorschaubilder der Artikel laden (braucht mehr Daten)"), st.showImages) {
                    a.updateSettings(st.copy(showImages = it))
                }

                Header(tr("Tagesbericht & Börse"))
                Toggle(tr("Börse im Tagesbericht"), tr("Indizes, Währungen, Gold, Öl, Bitcoin (Yahoo Finance)"), st.showMarkets) {
                    a.updateSettings(st.copy(showMarkets = it))
                }
                if (st.showMarkets) {
                    var text by remember(st.watchlist) { mutableStateOf(st.watchlist) }
                    OutlinedTextField(
                        value = text, onValueChange = { text = it },
                        label = { Text(tr("Eigene Aktien (Kürzel)")) },
                        placeholder = { Text(tr("z. B. NESN.SW, UBSG.SW, AAPL")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().onFocusChanged { f -> if (!f.isFocused && text != st.watchlist) a.updateSettings(st.copy(watchlist = text)) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { a.updateSettings(st.copy(watchlist = text)) }),
                    )
                }
                Toggle(tr("Weltweite Beachtung messen"), tr("Lädt englische Medien im Hintergrund, um „Welt“ besser zu sortieren"), st.globalSignal) {
                    a.updateSettings(st.copy(globalSignal = it))
                }

                Header(tr("Benachrichtigungen"))
                Toggle(tr("Morgens den Tagesbericht melden"), tr("Lädt die News im Hintergrund und zeigt die wichtigsten Titel"), st.dailyNotification) {
                    a.updateSettings(st.copy(dailyNotification = it))
                }

                Text(tr("Stichwort-Alarm"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                Text(
                    tr("Meldet neue News zu deinen Begriffen. Ein Wortteil genügt: „natur“ findet auch „Naturschutzgebiet“."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                var word by remember { mutableStateOf("") }
                fun addWord() {
                    val next = app.pocketnews.data.Alerts.clean(st.alertWords + word)
                    if (next != st.alertWords) a.updateSettings(st.copy(alertWords = next))
                    word = ""
                }
                OutlinedTextField(
                    value = word, onValueChange = { word = it },
                    label = { Text(tr("Begriff hinzufügen")) },
                    placeholder = { Text(tr("z. B. Naturschutz")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addWord() }),
                    trailingIcon = {
                        if (word.isNotBlank()) IconButton(onClick = { addWord() }) { Icon(Icons.Filled.Add, contentDescription = tr("Begriff hinzufügen")) }
                    },
                )
                if (st.alertWords.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (w in st.alertWords) InputChip(
                        selected = true,
                        onClick = { a.updateSettings(st.copy(alertWords = st.alertWords - w)) },
                        label = { Text("🔔 $w", maxLines = 1, softWrap = false) },
                        trailingIcon = { Icon(Icons.Filled.Close, contentDescription = tr("{0} entfernen", w), modifier = Modifier.size(16.dp)) },
                    )
                }

                if (st.backgroundCheck) {
                    Text(tr("Täglich prüfen um"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (h in listOf(6, 7, 8, 12, 18)) FilterChip(
                            selected = st.notifyHour == h, onClick = { a.updateSettings(st.copy(notifyHour = h)) },
                            label = { Text(app.pocketnews.Fmt.two(h) + ":00", maxLines = 1, softWrap = false) },
                        )
                    }
                    Text(
                        tr("Die App lädt die News dann automatisch im Hintergrund (Internet nötig, Android kann es um einige Minuten verschieben)."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Header(tr("Themen"))
                Text(tr("Ausgeschaltete Themen werden in der Liste nicht angezeigt."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in Category.entries) {
                        val on = c !in st.hiddenCategories
                        FilterChip(
                            selected = on,
                            onClick = { a.updateSettings(st.copy(hiddenCategories = if (on) st.hiddenCategories + c else st.hiddenCategories - c)) },
                            label = { Text(tr(c.label), maxLines = 1, softWrap = false) },
                        )
                    }
                }

                Header(tr("Quellen"))
                Text(
                    tr("Links/Rechts ist eine ungefähre Einordnung der Blattlinie. Meldungen in verschiedenen Sprachen werden nur über gemeinsame Namen gebündelt."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // own country first, then the others; per country by language
                val countries = listOf(st.home) + (Country.entries - st.home)
                for (c in countries) {
                    val list = Sources.all.filter { it.country == c && (!it.signal || c == Country.INT) } +
                        (if (c == Country.INT) Sources.all.filter { it.signal && it.country != Country.INT } else emptyList())
                    if (list.isEmpty()) continue
                    Text(tr(c.label) + if (c == Country.INT) " (" + tr("englisch") + ")" else "", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                    for (src in list) {
                        val on = st.enabled(src)
                        Row(
                            Modifier.fillMaxWidth().toggleable(on, role = Role.Switch) { a.updateSettings(st.withSource(src, it)) }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FlowRow(
                                Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(src.name)
                                Tag(src.lang.uppercase(), MaterialTheme.colorScheme.onSurfaceVariant, Modifier.align(Alignment.CenterVertically))
                                Tag(tr(src.leaning.label), leaningColor(src.leaning), Modifier.align(Alignment.CenterVertically))
                            }
                            Switch(checked = on, onCheckedChange = null, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
                Header(tr("Über"))
                app.pocketnews.PlatformUi.settingsUpdate?.invoke()
                Text(
                    "PocketNews ${app.pocketnews.APP_VERSION}. " + tr("Liest die öffentlichen RSS-Feeds der Medien, bündelt gleiche Meldungen verschiedener Quellen und fasst sie direkt auf dem Gerät zusammen (ohne KI-Dienst, ohne Konto, ohne Tracking)."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 24.dp),
                )
            }
        }
    }
}

/** Language names in their own language, so everyone finds theirs. */
fun langName(l: String): String = when (l) {
    "system" -> tr("Wie Gerät"); "de" -> "Deutsch"; "en" -> "English"; "fr" -> "Français"; "it" -> "Italiano"; else -> l
}

@Composable
private fun Header(t: String) {
    Text(t, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun Toggle(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = value, onCheckedChange = null, modifier = Modifier.padding(start = 8.dp))
    }
}
