@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.buchmory.app.ui.edit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buchmory.app.data.BookFormat
import com.buchmory.app.data.ProgressUnit
import com.buchmory.app.data.ReadingStatus
import com.buchmory.app.ui.AppViewModelProvider
import com.buchmory.app.ui.components.BookCover
import com.buchmory.app.ui.components.DatePickerModal
import com.buchmory.app.ui.components.RatingBar
import com.buchmory.app.ui.components.formatted
import java.time.LocalDate

private enum class DateField { START, FINISH, TARGET }

@Composable
fun EditBookScreen(
    onClose: () -> Unit,
    onSaved: (id: Long, isNew: Boolean) -> Unit,
    viewModel: EditBookViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val form = viewModel.form
    var pickingDate by rememberSaveable { mutableStateOf<DateField?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::pickCover)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (viewModel.isNew) "Add book" else "Edit book") },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                },
                actions = {
                    TextButton(onClick = { viewModel.save(onSaved) }, enabled = form.isValid) {
                        Text("Save")
                    }
                },
            )
        },
    ) { padding ->
        if (viewModel.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        Column(
            Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center) {
                    BookCover(form.title.ifBlank { "?" }, form.coverPath, width = 96.dp)
                    if (viewModel.coverDownloading) CircularProgressIndicator(Modifier.size(32.dp))
                }
                Spacer(Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (form.coverPath == null) "Add cover" else "Change cover")
                    }
                    if (form.coverPath != null) {
                        TextButton(onClick = viewModel::removeCover) { Text("Remove cover") }
                    }
                }
            }

            OutlinedTextField(
                value = form.title,
                onValueChange = { v -> viewModel.update { it.copy(title = v) } },
                label = { Text("Title *") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = form.author,
                onValueChange = { v -> viewModel.update { it.copy(author = v) } },
                label = { Text("Author") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = form.publisher,
                onValueChange = { v -> viewModel.update { it.copy(publisher = v) } },
                label = { Text("Publisher") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            val pageError = form.pageError
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = form.totalPages,
                    onValueChange = { v -> viewModel.update { it.copy(totalPages = v.filter(Char::isDigit).take(6)) } },
                    label = { Text("Total pages") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = form.currentPage,
                    onValueChange = { v -> viewModel.update { it.copy(currentPage = v.filter(Char::isDigit).take(6)) } },
                    label = { Text(if (form.progressUnit == ProgressUnit.PERCENT) "Progress %" else "Current page") },
                    isError = pageError != null,
                    supportingText = if (pageError != null) { { Text(pageError) } } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = form.isbn,
                onValueChange = { v -> viewModel.update { it.copy(isbn = v.filter { c -> c.isDigit() || c == 'X' || c == 'x' }.take(13)) } },
                label = { Text("ISBN") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = form.tags,
                onValueChange = { v -> viewModel.update { it.copy(tags = v) } },
                label = { Text("Tags") },
                supportingText = { Text("Separate with commas, e.g. History, Biography") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Format", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BookFormat.entries.forEach { format ->
                    val selected = form.format == format
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.update { it.copy(format = format) } },
                        label = { Text(format.label) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                        } else null,
                    )
                }
            }

            Text("Track progress by", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ProgressUnit.entries.forEachIndexed { index, unit ->
                    SegmentedButton(
                        selected = form.progressUnit == unit,
                        onClick = { viewModel.setProgressUnit(unit) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = ProgressUnit.entries.size),
                    ) { Text(unit.label) }
                }
            }

            Text("Status", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadingStatus.entries.forEach { status ->
                    val selected = form.status == status
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setStatus(status) },
                        label = { Text(status.label) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                        } else null,
                    )
                }
            }

            Text("Dates", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateChip("Started", form.startDate, onClick = { pickingDate = DateField.START }) {
                    viewModel.update { it.copy(startDate = null) }
                }
                DateChip("Finished", form.finishDate, onClick = { pickingDate = DateField.FINISH }) {
                    viewModel.update { it.copy(finishDate = null) }
                }
                DateChip("Target", form.targetDate, onClick = { pickingDate = DateField.TARGET }) {
                    viewModel.update { it.copy(targetDate = null) }
                }
            }

            Text("Rating", style = MaterialTheme.typography.titleSmall)
            RatingBar(form.rating, starSize = 28.dp, onRate = { r -> viewModel.update { it.copy(rating = r) } })

            OutlinedTextField(
                value = form.description,
                onValueChange = { v -> viewModel.update { it.copy(description = v) } },
                label = { Text("Description") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
            )
            OutlinedTextField(
                value = form.review,
                onValueChange = { v -> viewModel.update { it.copy(review = v) } },
                label = { Text("Review") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
            )
        }
    }

    pickingDate?.let { field ->
        DatePickerModal(
            initial = when (field) {
                DateField.START -> form.startDate
                DateField.FINISH -> form.finishDate
                DateField.TARGET -> form.targetDate
            },
            onDismiss = { pickingDate = null },
            onPick = { date ->
                viewModel.update {
                    when (field) {
                        DateField.START -> it.copy(startDate = date)
                        DateField.FINISH -> it.copy(finishDate = date)
                        DateField.TARGET -> it.copy(targetDate = date)
                    }
                }
            },
        )
    }
}

@Composable
private fun DateChip(label: String, date: LocalDate?, onClick: () -> Unit, onClear: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AssistChip(
            onClick = onClick,
            label = { Text(if (date == null) "$label: not set" else "$label: ${date.formatted()}") },
            leadingIcon = { Icon(Icons.Outlined.Event, contentDescription = null, Modifier.size(18.dp)) },
        )
        if (date != null) {
            IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Clear $label date", Modifier.size(16.dp))
            }
        }
    }
}
