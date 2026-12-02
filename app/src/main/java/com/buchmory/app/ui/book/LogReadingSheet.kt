@file:OptIn(ExperimentalMaterial3Api::class)

package com.buchmory.app.ui.book

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.buchmory.app.data.Book
import com.buchmory.app.ui.components.DatePickerModal
import com.buchmory.app.ui.components.formatted
import kotlinx.coroutines.delay
import java.time.LocalDate

/**
 * Bottom sheet for recording a reading session: a stopwatch to time the session,
 * the page reached and the date.
 */
@Composable
fun LogReadingSheet(
    book: Book,
    onDismiss: () -> Unit,
    onSave: (endPage: Int, seconds: Long, date: LocalDate) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var running by rememberSaveable { mutableStateOf(false) }
    var elapsed by rememberSaveable { mutableLongStateOf(0L) }
    var minutesText by rememberSaveable { mutableStateOf("") }
    var pageText by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running) {
            delay(1_000)
            elapsed++
            minutesText = (elapsed / 60).toString()
        }
    }

    val endPage = pageText.toIntOrNull()
    val pageError = when {
        pageText.isEmpty() -> null
        endPage == null -> "Enter a number"
        endPage < book.currentPage -> "You're already on page ${book.currentPage}"
        book.totalPages > 0 && endPage > book.totalPages -> "This book has ${book.totalPages} pages"
        else -> null
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Log reading", style = MaterialTheme.typography.titleLarge)

            // Stopwatch
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "%02d:%02d:%02d".format(elapsed / 3600, (elapsed % 3600) / 60, elapsed % 60),
                    style = MaterialTheme.typography.displaySmall,
                    fontFamily = FontFamily.Monospace,
                )
                Row {
                    IconButton(onClick = { running = false; elapsed = 0; minutesText = "" }) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = "Reset timer")
                    }
                    FilledIconButton(onClick = { running = !running }) {
                        Icon(
                            if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (running) "Pause timer" else "Start timer",
                        )
                    }
                }
            }

            OutlinedTextField(
                value = pageText,
                onValueChange = { pageText = it.filter(Char::isDigit).take(6) },
                label = { Text("Page reached") },
                supportingText = {
                    Text(
                        pageError ?: buildString {
                            append("Currently on page ${book.currentPage}")
                            if (book.totalPages > 0) append(" of ${book.totalPages}")
                        },
                    )
                },
                isError = pageError != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = minutesText,
                onValueChange = { minutesText = it.filter(Char::isDigit).take(4) },
                label = { Text("Minutes read (optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            AssistChip(
                onClick = { pickingDate = true },
                label = { Text(if (date == LocalDate.now()) "Today" else date.formatted()) },
                leadingIcon = { Icon(Icons.Outlined.Event, contentDescription = null) },
            )
            Button(
                onClick = {
                    val minutes = minutesText.toLongOrNull() ?: 0L
                    // Keep the exact stopwatch time unless the minutes were edited by hand.
                    val seconds = if (elapsed > 0 && minutes == elapsed / 60) elapsed else minutes * 60
                    onSave(endPage!!, seconds, date)
                },
                enabled = endPage != null && pageError == null,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
        }
    }

    if (pickingDate) {
        DatePickerModal(initial = date, onDismiss = { pickingDate = false }, onPick = { date = it })
    }
}
