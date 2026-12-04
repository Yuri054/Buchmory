@file:OptIn(ExperimentalMaterial3Api::class)

package com.buchmory.app.ui.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SwipeVertical
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buchmory.app.data.Book
import com.buchmory.app.data.ProgressUnit
import com.buchmory.app.data.amount
import com.buchmory.app.data.position
import com.buchmory.app.data.total
import com.buchmory.app.ui.AppViewModelProvider
import com.buchmory.app.ui.components.BookCover
import com.buchmory.app.ui.components.DatePickerModal
import com.buchmory.app.ui.components.WheelPicker
import com.buchmory.app.ui.components.formatted
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** "Save reading session": what you read, when, and optionally how long it took. */
@Composable
fun LogSessionScreen(
    onClose: () -> Unit,
    viewModel: LogSessionViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val book = viewModel.book
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    // Bumped to rebuild the wheel at a new position (e.g. after "I've read it all").
    var wheelKey by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (viewModel.isEdit) "Edit reading session" else "Save reading session") },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                },
                actions = {
                    TextButton(onClick = { viewModel.save(onClose) }, enabled = viewModel.canSave) { Text("Save") }
                },
            )
        },
    ) { padding ->
        if (book == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BookHeader(book, viewModel.startPage)

            // When
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { pickingDate = true },
                    label = { Text(if (viewModel.date == LocalDate.now()) "Today" else viewModel.date.formatted()) },
                    leadingIcon = { Icon(Icons.Outlined.Event, contentDescription = null, Modifier.size(AssistChipDefaults.IconSize)) },
                )
                AssistChip(
                    onClick = { pickingTime = true },
                    label = { Text(viewModel.time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))) },
                    leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null, Modifier.size(AssistChipDefaults.IconSize)) },
                )
            }

            // How much
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("How much did you read?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.keyboardMode = !viewModel.keyboardMode; wheelKey++ }) {
                            Icon(
                                if (viewModel.keyboardMode) Icons.Outlined.SwipeVertical else Icons.Outlined.Keyboard,
                                contentDescription = if (viewModel.keyboardMode) "Use scroll wheel" else "Use keyboard",
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (viewModel.pagesRead > 0) "+${book.amount(viewModel.pagesRead)} this session"
                            else "Choose where you stopped",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        // Up here, away from the save button below the wheel, so it isn't hit by accident.
                        if (book.total > 0) {
                            TextButton(onClick = { viewModel.readItAll(); wheelKey++ }) {
                                Icon(Icons.Outlined.DoneAll, contentDescription = null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Read it all")
                            }
                        }
                    }
                    Spacer(Modifier.size(12.dp))

                    if (viewModel.isEdit) {
                        OutlinedTextField(
                            value = viewModel.startPage.toString(),
                            onValueChange = { v -> v.filter(Char::isDigit).take(6).toIntOrNull()?.let { viewModel.startPage = it } },
                            label = { Text(if (book.progressUnit == ProgressUnit.PERCENT) "Started at %" else "Started on page") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        )
                    }

                    if (viewModel.keyboardMode) {
                        OutlinedTextField(
                            value = viewModel.endPage.toString(),
                            onValueChange = { v -> viewModel.endPage = v.filter(Char::isDigit).take(6).toIntOrNull() ?: 0 },
                            label = { Text(if (book.progressUnit == ProgressUnit.PERCENT) "Reached %" else "Reached page") },
                            isError = viewModel.error != null,
                            supportingText = { Text(viewModel.error ?: percentText(book, viewModel.endPage)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        val range = viewModel.range
                        key(wheelKey, range) {
                            WheelPicker(
                                count = range.last - range.first + 1,
                                initialIndex = (viewModel.endPage - range.first).coerceAtLeast(0),
                                onSelected = { viewModel.endPage = range.first + it },
                                label = { i ->
                                    val value = range.first + i
                                    val pct = percentText(book, value)
                                    if (pct.isEmpty()) book.position(value) else "${book.position(value)}  ($pct)"
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        viewModel.error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    // Save right under the wheel, where the thumb already is after choosing a page.
                    FilledTonalButton(
                        onClick = { viewModel.save(onClose) },
                        enabled = viewModel.canSave,
                        modifier = Modifier.align(Alignment.End).padding(top = 8.dp),
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save")
                    }
                }
            }

            // Optional time
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Timer, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Add reading time", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Optional · used for reading speed and stats",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = viewModel.includeTime, onCheckedChange = { viewModel.includeTime = it })
                    }
                    if (viewModel.includeTime) {
                        Row(
                            Modifier.padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedTextField(
                                value = viewModel.hours,
                                onValueChange = { viewModel.hours = it.filter(Char::isDigit).take(2) },
                                label = { Text("Hours") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = viewModel.minutes,
                                onValueChange = { viewModel.minutes = it.filter(Char::isDigit).take(3) },
                                label = { Text("Minutes") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { viewModel.save(onClose) },
                enabled = viewModel.canSave,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save")
            }
        }
    }

    if (pickingDate) {
        DatePickerModal(viewModel.date, onDismiss = { pickingDate = false }, onPick = { viewModel.date = it })
    }
    if (pickingTime) {
        val context = LocalContext.current
        val state = rememberTimePickerState(
            initialHour = viewModel.time.hour,
            initialMinute = viewModel.time.minute,
            is24Hour = android.text.format.DateFormat.is24HourFormat(context),
        )
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.time = java.time.LocalTime.of(state.hour, state.minute)
                    pickingTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text("Cancel") } },
            text = { TimePicker(state = state) },
        )
    }
}

private fun percentText(book: Book, value: Int): String =
    if (book.progressUnit == ProgressUnit.PERCENT || book.total <= 0) ""
    else "%.1f%%".format(value * 100f / book.total)

@Composable
private fun BookHeader(book: Book, startPage: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BookCover(book.title, book.coverPath, width = 48.dp)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(book.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                buildString {
                    append("From ${book.position(startPage)}")
                    if (book.total > 0 && book.progressUnit != ProgressUnit.PERCENT) append(" of ${book.total}")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
