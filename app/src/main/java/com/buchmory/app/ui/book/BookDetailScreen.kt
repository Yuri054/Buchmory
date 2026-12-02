@file:OptIn(ExperimentalMaterial3Api::class)

package com.buchmory.app.ui.book

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buchmory.app.data.Book
import com.buchmory.app.data.Memo
import com.buchmory.app.data.ReadingSession
import com.buchmory.app.data.ReadingStatus
import com.buchmory.app.data.progress
import com.buchmory.app.ui.AppViewModelProvider
import com.buchmory.app.ui.components.BookCover
import com.buchmory.app.ui.components.RatingBar
import com.buchmory.app.ui.components.formatDuration
import com.buchmory.app.ui.components.formatted

@Composable
fun BookDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: BookDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val book by viewModel.book.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val memos by viewModel.memos.collectAsStateWithLifecycle()

    var showLogSheet by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var editingMemoId by rememberSaveable { mutableStateOf<Long?>(null) } // 0 = new memo

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    book?.let { b ->
                        IconButton(onClick = { onEdit(b.id) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit book")
                        }
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete book")
                        }
                    }
                },
            )
        },
    ) { padding ->
        val b = book
        if (b == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item { Header(b, onStatus = viewModel::setStatus, onRate = viewModel::setRating) }
            item { ProgressCard(b, sessions, onLog = { showLogSheet = true }) }
            item { DatesRow(b) }
            if (b.description.isNotBlank()) {
                item {
                    SectionTitle("About this book")
                    ExpandableText(b.description)
                }
            }
            if (b.review.isNotBlank()) {
                item {
                    SectionTitle("Review")
                    Text(
                        b.review,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
            item {
                SectionTitle("Memos & quotes (${memos.size})") {
                    IconButton(onClick = { editingMemoId = 0L }) {
                        Icon(Icons.Filled.Add, contentDescription = "Add memo")
                    }
                }
            }
            if (memos.isEmpty()) {
                item { Hint("Save your thoughts and favourite passages here.") }
            }
            items(memos, key = { "memo-${it.id}" }) { memo ->
                MemoCard(memo, onEdit = { editingMemoId = memo.id }, onDelete = { viewModel.deleteMemo(memo) })
            }
            item { SectionTitle("Reading history (${sessions.size})") }
            if (sessions.isEmpty()) {
                item { Hint("Log a reading session to start your history.") }
            }
            items(sessions, key = { "session-${it.id}" }) { session ->
                SessionRow(session, onDelete = { viewModel.deleteSession(session) })
            }
        }

        if (showLogSheet) {
            LogReadingSheet(
                book = b,
                onDismiss = { showLogSheet = false },
                onSave = { page, seconds, date ->
                    viewModel.logReading(page, seconds, date)
                    showLogSheet = false
                },
            )
        }
        editingMemoId?.let { id ->
            val existing = memos.firstOrNull { it.id == id }
            MemoDialog(
                initial = existing,
                defaultPage = b.currentPage,
                onDismiss = { editingMemoId = null },
                onSave = { text, page, isQuote ->
                    viewModel.saveMemo(
                        (existing ?: Memo(bookId = b.id, text = text))
                            .copy(text = text, page = page, isQuote = isQuote),
                    )
                    editingMemoId = null
                },
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this book?") },
            text = { Text("Its reading history and memos will be deleted too.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteBook(onDeleted = onBack)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Header(book: Book, onStatus: (ReadingStatus) -> Unit, onRate: (Int) -> Unit) {
    Row(Modifier.padding(16.dp)) {
        BookCover(book.title, book.coverPath, width = 110.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(book.title, style = MaterialTheme.typography.headlineSmall)
            if (book.author.isNotBlank()) {
                Text(
                    book.author,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (book.publisher.isNotBlank()) {
                Text(
                    book.publisher,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (book.isbn.isNotBlank()) {
                Text(
                    "ISBN ${book.isbn}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                AssistChip(
                    onClick = { menuOpen = true },
                    label = { Text(book.status.label) },
                    trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = "Change status") },
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    ReadingStatus.entries.forEach { status ->
                        DropdownMenuItem(
                            text = { Text(status.label) },
                            onClick = { menuOpen = false; onStatus(status) },
                        )
                    }
                }
            }
            RatingBar(book.rating, onRate = onRate, starSize = 22.dp)
        }
    }
}

@Composable
private fun ProgressCard(book: Book, sessions: List<ReadingSession>, onLog: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    if (book.totalPages > 0) "${(book.progress() * 100).toInt()}%" else "p. ${book.currentPage}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    if (book.totalPages > 0) "${book.currentPage} / ${book.totalPages} pages"
                    else "Add the page count to see your progress",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            if (book.totalPages > 0) {
                LinearProgressIndicator(progress = { book.progress() }, modifier = Modifier.fillMaxWidth())
            }
            val totalSeconds = sessions.sumOf { it.durationSeconds }
            val totalPages = sessions.sumOf { it.pagesRead }
            if (sessions.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        buildString {
                            append("${formatDuration(totalSeconds)} read")
                            if (totalSeconds >= 60 && totalPages > 0) {
                                val pagesPerHour = totalPages * 3600 / totalSeconds
                                append(" · $pagesPerHour pages/hour")
                            }
                            if (book.totalPages > 0 && totalSeconds > 0 && totalPages > 0 &&
                                book.currentPage < book.totalPages
                            ) {
                                val remaining = (book.totalPages - book.currentPage).toLong() * totalSeconds / totalPages
                                append(" · ~${formatDuration(remaining)} left")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Button(onClick = onLog, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Log reading")
            }
        }
    }
}

@Composable
private fun DatesRow(book: Book) {
    if (book.startDate == null && book.finishDate == null && book.targetDate == null) return
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        book.startDate?.let { DateTile("Started", it.formatted(), Modifier.weight(1f)) }
        book.finishDate?.let { DateTile("Finished", it.formatted(), Modifier.weight(1f)) }
        if (book.finishDate == null) {
            book.targetDate?.let { DateTile("Target", it.formatted(), Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun DateTile(label: String, value: String, modifier: Modifier) {
    OutlinedCard(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun SectionTitle(text: String, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 20.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun MemoCard(memo: Memo, onEdit: () -> Unit, onDelete: () -> Unit) {
    OutlinedCard(
        onClick = onEdit,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp)) {
            Icon(
                if (memo.isQuote) Icons.Filled.FormatQuote else Icons.Outlined.EditNote,
                contentDescription = if (memo.isQuote) "Quote" else "Memo",
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    memo.text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = if (memo.isQuote) FontStyle.Italic else FontStyle.Normal,
                )
                memo.page?.let {
                    Text(
                        "p. $it",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete memo")
            }
        }
    }
}

@Composable
private fun SessionRow(session: ReadingSession, onDelete: () -> Unit) {
    ListItem(
        headlineContent = { Text(session.date.formatted()) },
        supportingContent = {
            Text(
                buildString {
                    append("p. ${session.startPage} → ${session.endPage} (${session.pagesRead} pages)")
                    if (session.durationSeconds > 0) append(" · ${formatDuration(session.durationSeconds)}")
                },
            )
        },
        trailingContent = {
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete session")
            }
        },
    )
    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun ExpandableText(text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = if (expanded) Int.MAX_VALUE else 5,
            overflow = TextOverflow.Ellipsis,
        )
        if (text.length > 250 || text.count { it == '\n' } > 4) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Show less" else "Show more")
            }
        }
    }
}
