@file:OptIn(ExperimentalMaterial3Api::class)

package com.buchmory.app.ui.book

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import com.buchmory.app.data.ProgressUnit
import com.buchmory.app.data.position
import com.buchmory.app.data.total
import androidx.compose.material.icons.outlined.Event
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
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
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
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
import com.buchmory.app.ui.components.PagePhoto
import com.buchmory.app.ui.components.BookCover
import com.buchmory.app.ui.components.RatingBar
import com.buchmory.app.ui.components.formatDuration
import com.buchmory.app.ui.components.formatted

@Composable
fun BookDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onLogReading: (bookId: Long) -> Unit,
    onEditSession: (bookId: Long, sessionId: Long) -> Unit,
    onAddWord: (bookId: Long) -> Unit,
    onOpenWord: (wordId: Long) -> Unit,
    viewModel: BookDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val book by viewModel.book.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val memos by viewModel.memos.collectAsStateWithLifecycle()
    val words by viewModel.words.collectAsStateWithLifecycle()

    var newestFirst by rememberSaveable { mutableStateOf(false) }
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
            if (b.tags.isNotEmpty()) {
                item { TagChips(b.tags) }
            }
            item { InfoCards(b, onClick = { onEdit(b.id) }) }
            item { ProgressCard(b, sessions, onLog = { onLogReading(b.id) }) }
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
            item {
                SectionTitle("Words (${words.size})") {
                    IconButton(onClick = { onAddWord(b.id) }) {
                        Icon(Icons.Filled.Add, contentDescription = "Add word")
                    }
                }
            }
            if (words.isEmpty()) {
                item { Hint("Keep interesting words you meet in this book. Their meaning fills in by itself.") }
            }
            items(words, key = { "word-${it.id}" }) { word ->
                ListItem(
                    headlineContent = {
                        Text(word.word, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                    },
                    supportingContent = if (word.definition.isNotBlank()) {
                        { Text(word.definition, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    } else null,
                    trailingContent = word.page?.let { p -> { Text("p. $p", style = MaterialTheme.typography.labelMedium) } },
                    modifier = Modifier.clickable { onOpenWord(word.id) },
                )
            }
            item {
                SectionTitle("Reading history") {
                    TextButton(onClick = { newestFirst = !newestFirst }) {
                        Icon(
                            if (newestFirst) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (newestFirst) "Newest" else "Oldest")
                    }
                }
                OutlinedButton(
                    onClick = { onLogReading(b.id) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add reading session")
                }
            }
            if (sessions.isEmpty()) {
                item { Hint("Your reading sessions will appear here, day by day.") }
            }
            val days = historyDays(b, sessions, newestFirst)
            items(days, key = { "day-${it.date}" }) { day ->
                HistoryDayCard(
                    book = b,
                    day = day,
                    onEdit = { onEditSession(b.id, it.id) },
                    onDelete = { viewModel.deleteSession(it) },
                )
            }
        }

        editingMemoId?.let { id ->
            val existing = memos.firstOrNull { it.id == id }
            MemoDialog(
                initial = existing,
                defaultPage = b.currentPage,
                onDismiss = { editingMemoId = null },
                onSave = { text, page, isQuote, photo ->
                    viewModel.saveMemo(
                        (existing ?: Memo(bookId = b.id, text = text))
                            .copy(text = text, page = page, isQuote = isQuote, photoPath = photo),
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
                    if (book.total > 0) "${(book.progress() * 100).toInt()}%" else book.position(book.currentPage),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    when {
                        book.progressUnit == ProgressUnit.PERCENT -> "read"
                        book.totalPages > 0 -> "${book.currentPage} / ${book.totalPages} pages"
                        else -> "Add the page count to see your progress"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            if (book.total > 0) {
                LinearProgressIndicator(progress = { book.progress() }, modifier = Modifier.fillMaxWidth())
            }
            val estimate = remember(sessions, book) {
                com.buchmory.app.data.ReadingStats.finishEstimate(sessions, book.currentPage, book.total, book.startDate)
            }
            if (estimate != null && book.status == ReadingStatus.READING) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Event, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    val pace = estimate.perDay.let { if (it >= 10) "%.0f".format(it) else "%.1f".format(it) }
                    val unit = if (book.progressUnit == ProgressUnit.PERCENT) "%" else " pages"
                    Text(
                        "Finish in ${estimate.inWords()} · ${estimate.dateText(java.time.LocalDate.now())} · $pace$unit/day",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            val totalSeconds = sessions.sumOf { it.durationSeconds }
            val timedAmount = sessions.filter { it.durationSeconds > 0 }.sumOf { it.pagesRead }
            if (totalSeconds > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        buildString {
                            append("${formatDuration(totalSeconds)} read")
                            if (totalSeconds >= 60 && timedAmount > 0) {
                                val perHour = timedAmount * 3600 / totalSeconds
                                append(if (book.progressUnit == ProgressUnit.PERCENT) " · $perHour%/hour" else " · $perHour pages/hour")
                                if (book.total > 0 && book.currentPage < book.total) {
                                    val remaining = (book.total - book.currentPage).toLong() * totalSeconds / timedAmount
                                    append(" · ~${formatDuration(remaining)} left")
                                }
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Button(onClick = onLog, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save reading session")
            }
        }
    }
}

/** Format / progress unit / length, like a book's spec sheet. Tapping opens the editor. */
@Composable
private fun InfoCards(book: Book, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        InfoCard(Icons.AutoMirrored.Outlined.MenuBook, "Format", book.format.label, onClick, Modifier.weight(1f))
        InfoCard(Icons.Outlined.Bookmark, "Progress", book.progressUnit.label, onClick, Modifier.weight(1f))
        InfoCard(
            Icons.Outlined.Description,
            "Length",
            if (book.totalPages > 0) "${book.totalPages} p." else "—",
            onClick,
            Modifier.weight(1f),
        )
    }
}

@Composable
private fun InfoCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    OutlinedCard(onClick = onClick, modifier = modifier) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                memo.photoPath?.let { PagePhoto(it, Modifier.padding(bottom = 8.dp)) }
                if (memo.text.isNotBlank()) Text(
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

/** One day of the reading history. */
private data class HistoryDay(
    val date: LocalDate,
    val dayNumber: Int,
    val startedHere: Boolean,
    val sessions: List<ReadingSession>,
)

private fun historyDays(book: Book, sessions: List<ReadingSession>, newestFirst: Boolean): List<HistoryDay> {
    if (sessions.isEmpty()) return emptyList()
    val first = listOfNotNull(book.startDate, sessions.minOf { it.date }).min()
    val days = sessions.groupBy { it.date }.map { (date, list) ->
        HistoryDay(
            date = date,
            dayNumber = ChronoUnit.DAYS.between(first, date).toInt() + 1,
            startedHere = date == book.startDate,
            sessions = list.sortedBy { it.createdAt },
        )
    }.sortedBy { it.date }
    return if (newestFirst) days.reversed().map { it.copy(sessions = it.sessions.reversed()) } else days
}

private val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

@Composable
private fun HistoryDayCard(
    book: Book,
    day: HistoryDay,
    onEdit: (ReadingSession) -> Unit,
    onDelete: (ReadingSession) -> Unit,
) {
    ElevatedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 12.dp)) {
                Text("Day ${day.dayNumber}", style = MaterialTheme.typography.titleMedium)
                HorizontalDivider(Modifier.weight(1f).padding(horizontal = 12.dp))
                Text(
                    day.date.formatted(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val entries = buildList<ReadingSession?> {
                if (day.startedHere) add(null) // "Started reading" marker
                addAll(day.sessions)
            }
            entries.forEachIndexed { index, session ->
                TimelineEntry(
                    book = book,
                    session = session,
                    isLast = index == entries.lastIndex,
                    onEdit = { session?.let(onEdit) },
                    onDelete = { session?.let(onDelete) },
                )
            }
        }
    }
}

@Composable
private fun TimelineEntry(
    book: Book,
    session: ReadingSession?,
    isLast: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        // Timeline rail: a dot with a line down to the next entry.
        Box(Modifier.width(32.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            if (!isLast) {
                Box(
                    Modifier
                        .padding(top = 28.dp)
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(lineColor),
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.padding(top = 10.dp).size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (session == null) Icons.AutoMirrored.Outlined.MenuBook else Icons.Filled.Bookmark,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            if (session == null) {
                Text(
                    "Started reading",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
                )
            } else {
                Text(
                    Instant.ofEpochMilli(session.createdAt).atZone(ZoneId.systemDefault()).toLocalTime().format(timeFormat),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        book.position(session.endPage),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "  (+${session.pagesRead})",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (session.durationSeconds > 0) {
                        Text(
                            "  · ${formatDuration(session.durationSeconds)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (session != null) {
            var menu by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Session options")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = { menu = false; onEdit() },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
    }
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

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun TagChips(tags: List<String>) {
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tags.forEach { tag ->
            androidx.compose.material3.SuggestionChip(
                onClick = {},
                label = { Text(tag) },
            )
        }
    }
}
