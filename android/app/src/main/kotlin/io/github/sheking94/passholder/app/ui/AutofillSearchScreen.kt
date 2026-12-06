package io.github.sheking94.passholder.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.sheking94.passholder.app.UiTexts
import io.github.sheking94.passholder.app.autofill.CopyAction
import io.github.sheking94.passholder.app.autofill.SearchRow
import io.github.sheking94.passholder.app.autofill.copyActions
import io.github.sheking94.passholder.app.autofill.searchMatches
import io.github.sheking94.passholder.app.entries.EntryType
import io.github.sheking94.passholder.app.entries.entrySummary

/**
 * The screen behind "Szukaj w PassHolder": the phrase narrows [rows] ([searchMatches]), a tapped row shows "Wpisz" (off without
 * [SearchRow.fill]) and the values to copy. Only the phrase and the open row are kept here; [status] says what was copied.
 */
@Composable
fun AutofillSearchScreen(
    rows: List<SearchRow>,
    status: String?,
    onFill: (SearchRow) -> Unit,
    onCopy: (CopyAction) -> Unit,
    onCancel: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = rows.filter { query.isBlank() || searchMatches(it.entry.content, query) }

    Column(Modifier.fillMaxSize().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(UiTexts.SEARCH_TITLE, style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            query,
            { query = it },
            placeholder = { Text("Szukaj…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(Modifier.weight(1f)) {
            if (shown.isEmpty()) item { Text("Nic nie pasuje.", Modifier.padding(vertical = 16.dp)) }
            items(shown, key = { it.entry.id }) { row ->
                val id = row.entry.id
                SearchEntryRow(
                    row = row,
                    open = expanded == id,
                    onToggle = { expanded = if (expanded == id) null else id },
                    onFill = onFill,
                    onCopy = onCopy,
                )
                HorizontalDivider()
            }
        }
        if (status != null) {
            Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        TextButton(onClick = onCancel) { Text("Anuluj") }
    }
}

/** An entry: icon, name and summary; when [open], "Wpisz" and its copy buttons below. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchEntryRow(
    row: SearchRow,
    open: Boolean,
    onToggle: () -> Unit,
    onFill: (SearchRow) -> Unit,
    onCopy: (CopyAction) -> Unit,
) {
    val content = row.entry.content
    Column(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(EntryType.of(content.fields).icon, style = MaterialTheme.typography.titleLarge)
            Column(Modifier.weight(1f)) {
                Text(content.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(entrySummary(content), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (open) {
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onFill(row) }, enabled = row.fill != null) { Text("Wpisz") }
                copyActions(row.entry).forEach { action ->
                    TextButton(onClick = { onCopy(action) }) { Text(action.label) }
                }
            }
        }
    }
}
