package app.pocketnews.ui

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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pocketnews.AppState
import app.pocketnews.BuildConfig
import app.pocketnews.data.Category
import app.pocketnews.data.SourceRegion
import app.pocketnews.data.Sources

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(a: AppState) {
    val st = a.settings
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Einstellungen", maxLines = 1, softWrap = false) },
                navigationIcon = { IconButton(onClick = { a.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") } },
            )
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Header("Zeitraum")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (h in listOf(12, 24, 36, 48)) FilterChip(
                        selected = st.maxAgeHours == h, onClick = { a.updateSettings(st.copy(maxAgeHours = h)) },
                        label = { Text("$h Stunden", maxLines = 1, softWrap = false) },
                    )
                }
                Toggle("Nur Meldungen mit mehreren Quellen", "Einzelmeldungen ausblenden", st.hideSingleSource) {
                    a.updateSettings(st.copy(hideSingleSource = it))
                }

                Toggle("Bilder anzeigen", "Vorschaubilder der Artikel laden (braucht mehr Daten)", st.showImages) {
                    a.updateSettings(st.copy(showImages = it))
                }

                Header("Tägliche Benachrichtigung")
                Toggle("Morgens die Top-News melden", "Lädt die News im Hintergrund und zeigt die wichtigsten Titel", st.dailyNotification) {
                    a.updateSettings(st.copy(dailyNotification = it))
                }
                if (st.dailyNotification) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (h in listOf(6, 7, 8, 12, 18)) FilterChip(
                        selected = st.notifyHour == h, onClick = { a.updateSettings(st.copy(notifyHour = h)) },
                        label = { Text("%02d:00".format(h), maxLines = 1, softWrap = false) },
                    )
                }

                Header("Themen")
                Text("Ausgeschaltete Themen werden in der Liste nicht angezeigt.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in Category.entries) {
                        val on = c !in st.hiddenCategories
                        FilterChip(
                            selected = on,
                            onClick = { a.updateSettings(st.copy(hiddenCategories = if (on) st.hiddenCategories + c else st.hiddenCategories - c)) },
                            label = { Text(c.label, maxLines = 1, softWrap = false) },
                        )
                    }
                }

                Header("Quellen")
                Text(
                    "Links/Rechts ist eine ungefähre Einordnung der Blattlinie. Englische Quellen werden nicht mit deutschen Meldungen gebündelt.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                for (r in SourceRegion.entries) {
                    Text(r.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                    for (src in Sources.all.filter { it.region == r }) {
                        val on = st.enabled(src)
                        Row(
                            Modifier.fillMaxWidth().toggleable(on, role = Role.Switch) {
                                a.updateSettings(st.copy(disabledSources = if (it) st.disabledSources - src.id else st.disabledSources + src.id))
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FlowRow(
                                Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(src.name)
                                Tag(src.leaning.label, leaningColor(src.leaning), Modifier.align(Alignment.CenterVertically))
                            }
                            Switch(checked = on, onCheckedChange = null, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
                Header("Über")
                Text(
                    "PocketNews ${BuildConfig.VERSION_NAME}. Liest die öffentlichen RSS-Feeds der Medien, bündelt gleiche Meldungen " +
                        "verschiedener Quellen und fasst sie direkt auf dem Gerät zusammen (ohne KI-Dienst, ohne Konto, ohne Tracking).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 24.dp),
                )
            }
        }
    }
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
