package com.buchmory.app.ui.words

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buchmory.app.data.WordNerd
import com.buchmory.app.ui.AppViewModelProvider

/** Add or edit a word met while reading; new words are looked up automatically. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordEditScreen(
    onClose: () -> Unit,
    viewModel: WordEditViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val books by viewModel.books.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val wordNerdInstalled = remember { WordNerd.isInstalled(context) }
    val snackbar = remember { SnackbarHostState() }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            if (e.send) {
                val result = WordNerd.send(context, e.word, e.bookTitle, e.bookAuthor)
                val problem = WordNerd.message(result)
                if (problem != null) {
                    snackbar.showSnackbar("Saved. $problem.")
                } else {
                    viewModel.markSent(e.word.id)
                }
            }
            onClose()
        }
    }
    LaunchedEffect(Unit) { viewModel.closed.collect { onClose() } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isNew) "Add word" else "Edit word") },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Cancel") }
                },
                actions = {
                    if (!state.isNew) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete word")
                        }
                    }
                    TextButton(onClick = { viewModel.save(sendToWordNerd = false) }, enabled = state.canSave) {
                        Text("Save")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (state.loading) return@Scaffold
        val form = state.form
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = form.word,
                onValueChange = viewModel::setWord,
                label = { Text("Word") },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                ),
                trailingIcon = {
                    if (state.lookup == LookupStatus.Loading) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    } else if (form.word.isNotBlank()) {
                        IconButton(onClick = { viewModel.lookUp() }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Look up again")
                        }
                    }
                },
                supportingText = { LookupHint(state.lookup, state.isNew) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                modifier = Modifier.fillMaxWidth(),
            )

            if (state.senses.size > 1) {
                Text("Meanings", style = MaterialTheme.typography.titleSmall)
                OutlinedCard(Modifier.fillMaxWidth()) {
                    state.senses.forEachIndexed { i, sense ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.chooseSense(i) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = state.selectedSense == i, onClick = { viewModel.chooseSense(i) })
                            Text(
                                buildString {
                                    if (sense.partOfSpeech.isNotBlank()) append(sense.partOfSpeech).append(" · ")
                                    append(sense.definition)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(end = 12.dp, top = 8.dp, bottom = 8.dp),
                            )
                        }
                    }
                }
            }

            Field(state, WordField.PRONUNCIATION, "Pronunciation", viewModel, hint = "e.g. sib-uh-RIT-ik")
            Field(state, WordField.PART_OF_SPEECH, "Part of speech", viewModel, hint = "noun, verb, adjective…")
            Field(state, WordField.DEFINITION, "Definition", viewModel, lines = 2)
            Field(
                state, WordField.EXAMPLE, "Example sentence", viewModel, lines = 2,
                hint = "Tip: the sentence where you found it",
            )
            Field(state, WordField.ORIGIN, "Origin", viewModel, lines = 2)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BookPicker(
                    books = books.map { it.id to it.title },
                    selected = form.bookId,
                    onSelect = viewModel::setBook,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = form.page,
                    onValueChange = viewModel::setPage,
                    label = { Text("Page") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(96.dp),
                )
            }

            Spacer(Modifier.height(4.dp))
            if (wordNerdInstalled) {
                Button(
                    onClick = { viewModel.save(sendToWordNerd = true) },
                    enabled = state.canSave,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Spellcheck, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.sentAt != null) "Save and update in Word Nerd" else "Save and add to Word Nerd")
                }
                OutlinedButton(
                    onClick = { viewModel.save(sendToWordNerd = false) },
                    enabled = state.canSave,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save") }
                if (state.sentAt != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.CheckCircle, contentDescription = null, Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Already sent to Word Nerd",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Button(
                    onClick = { viewModel.save(sendToWordNerd = false) },
                    enabled = state.canSave,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save") }
                Text(
                    "Install Word Nerd to add your words to its dictionary.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this word?") },
            text = { Text("It's removed from Buchmory. A copy already added to Word Nerd stays there.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; viewModel.delete() }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun LookupHint(status: LookupStatus, isNew: Boolean) {
    Text(
        when (status) {
            LookupStatus.Loading -> "Looking it up…"
            LookupStatus.Found -> "Filled in from Free Dictionary and Wiktionary. Edit anything you like."
            LookupStatus.NotFound -> "No dictionary entry found. Fill in what you know."
            LookupStatus.Failed -> "Couldn't reach the dictionary. Check your connection and tap ↻."
            LookupStatus.Idle -> if (isNew) "Type a word and the details fill in by themselves" else "Tap ↻ to look it up again"
        },
    )
}

@Composable
private fun Field(
    state: WordEditUiState,
    field: WordField,
    label: String,
    viewModel: WordEditViewModel,
    hint: String? = null,
    lines: Int = 1,
) {
    OutlinedTextField(
        value = state.form[field],
        onValueChange = { viewModel.setField(field, it) },
        label = { Text(label) },
        supportingText = if (hint != null) { { Text(hint) } } else null,
        singleLine = lines == 1,
        minLines = lines,
        keyboardOptions = KeyboardOptions(
            capitalization = if (lines > 1) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun BookPicker(
    books: List<Pair<Long, String>>,
    selected: Long?,
    onSelect: (Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    val title = books.firstOrNull { it.first == selected }?.second ?: "No book"
    Box(modifier) {
        OutlinedTextField(
            value = title,
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text("Found in") },
            singleLine = true,
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) },
            trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, contentDescription = null) },
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.matchParentSize().clickable { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("No book") }, onClick = { onSelect(null); open = false })
            books.forEach { (id, name) ->
                DropdownMenuItem(
                    text = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = { onSelect(id); open = false },
                )
            }
        }
    }
}
